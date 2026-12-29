package com.gestionscolaire.service;

import com.gestionscolaire.dto.DoublonDtos.RechercheDto;
import com.gestionscolaire.dto.DoublonDtos.RessemblanceDto;
import com.gestionscolaire.dto.PreinscriptionDtos.*;
import com.gestionscolaire.dto.TuteurDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.fichier.SignatureFichier;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.Niveau;
import com.gestionscolaire.model.PieceJustificative;
import com.gestionscolaire.model.Preinscription;
import com.gestionscolaire.model.PreinscriptionPiece;
import com.gestionscolaire.model.ReglageInscription;
import com.gestionscolaire.model.enums.*;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.EleveTuteurRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.NiveauRepository;
import com.gestionscolaire.repository.PieceJustificativeRepository;
import com.gestionscolaire.repository.PreinscriptionPieceRepository;
import com.gestionscolaire.repository.PreinscriptionRepository;
import com.gestionscolaire.security.CodeAcces;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.storage.StorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** Préinscription déposée depuis un téléphone, puis vérifiée par le secrétariat : rien n'entre dans les dossiers avant (INS-09). */
@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class PreinscriptionService {

    private static final Map<String, String> EXTENSIONS = Map.of("application/pdf", ".pdf", "image/jpeg", ".jpg", "image/png", ".png");
    private static final long TAILLE_MAX = 5L * 1024 * 1024;
    /** Une rentrée remplit vite cette page ; au-delà, c'est un robot. */
    private static final int DEPOTS_PAR_HEURE = 200;
    private static final int MOIS_GARDES = 6;
    private static final int AGE_MAX = 40;
    private static final int PAR_PAGE = 20;

    private final PreinscriptionRepository repository;
    private final PreinscriptionPieceRepository pieceRepository;
    private final NiveauRepository niveauRepository;
    private final ClasseRepository classeRepository;
    private final InscriptionRepository inscriptionRepository;
    private final EleveTuteurRepository lienRepository;
    private final PieceJustificativeRepository pieceJustificativeRepository;
    private final ReglageInscriptionService reglageService;
    private final AdressePublique adresse;
    private final EleveService eleveService;
    private final TuteurService tuteurService;
    private final InscriptionService inscriptionService;
    private final DossierInscriptionService dossierService;
    private final DoublonEleveService doublonService;
    private final StorageService storageService;
    private final SecurityService securityService;
    private final AuteurCourant auteur;

    // --- Page publique ---

    /** Au nom de l'école de l'adresse. */
    public static <T> T dans(AdressePublique adresse, String ecole, Supplier<T> action) {
        return adresse.dans(ecole, ReglageInscriptionService::estEcole, action);
    }

    @Transactional(readOnly = true)
    public AccueilDto accueil() {
        ReglageInscription reglage = reglageService.courant();
        if (!reglage.isPreinscriptionOuverte()) {
            return new AccueilDto(adresse.nom(), false, null, List.of(), List.of());
        }
        return new AccueilDto(adresse.nom(), true, reglage.getPreinscriptionMessage(), niveauRepository.findByEtablissementId(TenantContext.get()).stream()
                .sorted(Comparator.comparing(Niveau::getOrdre)).map(n -> new NiveauPublicDto(n.getId(), n.getLibelle())).toList(), List.copyOf(reglage.piecesDemandees().keySet()));
    }

    public AccesDto deposer(DemandeDto dto) {
        if (!reglageService.courant().isPreinscriptionOuverte()) {
            throw new RegleGestionException("Les préinscriptions en ligne sont fermées : adressez-vous au secrétariat.");
        }
        verifier(dto);
        LocalDate jour = LocalDate.now();
        Niveau niveau = niveauRepository.findById(dto.niveauId()).filter(n -> n.getEtablissementId().equals(TenantContext.get()))
                .orElseThrow(() -> new ResourceNotFoundException("Niveau", dto.niveauId()));
        if (repository.countByEtablissementIdAndDeposeeLeAfter(TenantContext.get(), LocalDateTime.now().minusHours(1)) >= DEPOTS_PAR_HEURE) {
            throw new RegleGestionException("Trop de demandes viennent d'être déposées : réessayez dans une heure.");
        }
        repository.verrouiller(TenantContext.get());
        String debut = "P" + jour.getYear() + "-";
        String code = CodeAcces.tirerCode();
        Preinscription p = fiche(dto, niveau);
        p.setNumero(debut + String.format("%05d", repository.dernierNumero(TenantContext.get(), debut) + 1));
        p.setCodeEmpreinte(CodeAcces.empreinte(code));
        p = repository.save(p);
        return new AccesDto(p.getNumero(), code);
    }

    static void verifier(DemandeDto dto) {
        LocalDate jour = LocalDate.now();
        if (dto.dateNaissance().isAfter(jour) || dto.dateNaissance().isBefore(jour.minusYears(AGE_MAX))) {
            throw new RegleGestionException("Vérifiez la date de naissance.");
        }
        if (dto.tuteurTelephone().replaceAll("\\D", "").length() < 8) {
            throw new RegleGestionException("Le numéro de téléphone doit avoir au moins huit chiffres.");
        }
    }

    static Preinscription fiche(DemandeDto dto, Niveau niveau) {
        return Preinscription.builder().nom(dto.nom().trim()).prenom(dto.prenom().trim())
                .dateNaissance(dto.naissanceApproximative() ? dto.dateNaissance().withDayOfYear(1) : dto.dateNaissance()).naissanceApproximative(dto.naissanceApproximative())
                .lieuNaissance(vide(dto.lieuNaissance())).sexe(dto.sexe()).nationalite(vide(dto.nationalite())).nomPere(vide(dto.nomPere())).nomMere(vide(dto.nomMere()))
                .adresse(vide(dto.adresse())).commune(vide(dto.commune())).niveau(niveau).etablissementOrigine(vide(dto.etablissementOrigine())).tuteurNom(dto.tuteurNom().trim())
                .tuteurPrenom(dto.tuteurPrenom().trim()).tuteurLien(dto.tuteurLien().trim()).tuteurTelephone(dto.tuteurTelephone().trim()).tuteurWhatsapp(vide(dto.tuteurWhatsapp()))
                .tuteurEmail(vide(dto.tuteurEmail())).tuteurLangue(dto.tuteurLangue().trim()).accordPhoto(dto.accordPhoto()).statut(StatutPreinscription.DEPOSEE)
                .deposeeLe(LocalDateTime.now()).build();
    }

    @Transactional(readOnly = true)
    public SuiviDto suivre(String numero, String code) {
        Preinscription p = authentifier(numero, code);
        return new SuiviDto(p.getNumero(), p.getNom(), p.getPrenom(), p.getNiveau().getLibelle(), p.getStatut(), p.getMotif(), p.getDeposeeLe(),
                pieceRepository.findByPreinscriptionIdOrderByType(p.getId()).stream().map(PreinscriptionPiece::getType).toList());
    }

    /** Une pièce envoyée de nouveau remplace la précédente. */
    public SuiviDto joindre(String numero, String code, TypePieceJustificative type, MultipartFile fichier) {
        Preinscription p = authentifier(numero, code);
        if (p.getStatut() != StatutPreinscription.DEPOSEE) {
            throw new RegleGestionException("Votre demande est déjà traitée : apportez la pièce au secrétariat.");
        }
        PreinscriptionPiece piece = pieceRepository.findByPreinscriptionIdAndType(p.getId(), type)
                .orElseGet(() -> PreinscriptionPiece.builder().preinscriptionId(p.getId()).type(type).build());
        String ancien = piece.getCheminFichier();
        piece.setCheminFichier(ranger(fichier));
        String nom = fichier.getOriginalFilename() == null || fichier.getOriginalFilename().isBlank() ? "document" : fichier.getOriginalFilename().replaceAll("[\\p{Cntrl}\"\\\\/]", "_");
        piece.setNomFichier(nom.length() > 200 ? nom.substring(nom.length() - 200) : nom);
        pieceRepository.saveAndFlush(piece);
        if (ancien != null) {
            effacer(ancien);
        }
        return suivre(numero, code);
    }

    private String ranger(MultipartFile fichier) {
        if (fichier == null || fichier.isEmpty()) {
            throw new RegleGestionException("Aucun fichier reçu.");
        }
        if (fichier.getSize() > TAILLE_MAX) {
            throw new RegleGestionException("Le fichier dépasse la taille maximale autorisée (5 Mo).");
        }
        String type = fichier.getContentType() == null ? "" : fichier.getContentType().toLowerCase();
        if (!EXTENSIONS.containsKey(type)) {
            throw new RegleGestionException("Format non accepté : PDF, JPEG ou PNG uniquement.");
        }
        SignatureFichier.verifier(fichier, type);
        try {
            return storageService.sauvegarder("preinscriptions", UUID.randomUUID() + EXTENSIONS.get(type), fichier.getBytes());
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible de lire le fichier envoyé", e);
        }
    }

    private Preinscription authentifier(String numero, String code) {
        return repository.findByEtablissementIdAndNumero(TenantContext.get(), numero.trim().toUpperCase()).filter(p -> CodeAcces.correspond(code, p.getCodeEmpreinte()))
                .orElseThrow(() -> new ResourceNotFoundException("Aucune demande ne correspond à ce numéro et à ce code."));
    }

    // --- Secrétariat ---

    @Transactional(readOnly = true)
    public Page<PreinscriptionDto> lister(StatutPreinscription statut, int page) {
        Page<Preinscription> trouvees = repository.findByEtablissementIdAndStatutOrderByDeposeeLe(TenantContext.get(), statut, PageRequest.of(Math.max(page, 0), PAR_PAGE));
        return trouvees.map(this::presenter);
    }

    private PreinscriptionDto presenter(Preinscription p) {
        return new PreinscriptionDto(p.getId(), p.getNumero(), p.getNom(), p.getPrenom(), p.getDateNaissance(), p.isNaissanceApproximative(), p.getLieuNaissance(), p.getSexe(), p.getNationalite(),
                p.getNomPere(), p.getNomMere(), p.getAdresse(), p.getCommune(), p.getNiveau().getId(), p.getNiveau().getLibelle(), p.getEtablissementOrigine(), p.getTuteurNom(),
                p.getTuteurPrenom(), p.getTuteurLien(), p.getTuteurTelephone(), p.getTuteurWhatsapp(), p.getTuteurEmail(), p.getTuteurLangue(), p.isAccordPhoto(), p.getStatut(), p.getMotif(),
                p.getDeposeeLe(), p.getInscriptionId(), pieceRepository.findByPreinscriptionIdOrderByType(p.getId()).stream().map(x -> new PieceDto(x.getId(), x.getType(), x.getNomFichier())).toList(),
                p.getStatut() != StatutPreinscription.DEPOSEE ? List.of() : doublons(p));
    }

    /** Vérifiée par le secrétariat : le dossier est créé et part à la validation de la direction. */
    public UUID accepter(UUID id, AcceptationDto dto) {
        Preinscription p = aTraiter(id);
        Inscription inscription = inscrire(p, dto.classeId(), dto.eleveId(), CanalSaisie.EN_LIGNE);
        for (PreinscriptionPiece piece : pieceRepository.findByPreinscriptionIdOrderByType(id)) {
            pieceJustificativeRepository.save(PieceJustificative.builder().inscription(inscription).type(piece.getType()).nomFichierOriginal(piece.getNomFichier())
                    .cheminFichier(piece.getCheminFichier()).build());
        }
        p.setInscriptionId(inscription.getId());
        traiter(p, StatutPreinscription.ACCEPTEE, null);
        dossierService.annoncerAttente();
        return inscription.getId();
    }

    /** Crée l'élève et son responsable, ou reprend un élève déjà enregistré, puis l'inscrit. */
    Inscription inscrire(Preinscription p, UUID classeId, UUID eleveId, CanalSaisie canal) {
        Classe classe = classeRepository.findById(classeId).orElseThrow(() -> new ResourceNotFoundException("Classe", classeId));
        securityService.verifierMemeEtablissement(classe.getEtablissementId());
        Eleve eleve = eleveId != null ? eleveService.findById(eleveId) : creerEleve(p);
        boolean connu = eleveId != null && !inscriptionRepository.findByEleveIdOrderByAnneeScolaireIdDesc(eleve.getId()).isEmpty();
        TuteurDto responsable = new TuteurDto(null, eleve.getId(), p.getTuteurNom(), p.getTuteurPrenom(), p.getTuteurLien(), p.getTuteurTelephone(), p.getTuteurEmail(), p.getAdresse(),
                lienRepository.findByEleveIdAndTuteurPrincipalTrue(eleve.getId()).isEmpty(), null, null, null, null, p.getTuteurWhatsapp(), null, p.getTuteurLangue(), true, true, null, null);
        if (eleveId == null || lienRepository.findByEleveIdOrderByTuteurPrincipalDescId(eleve.getId()).isEmpty()) {
            tuteurService.rattacher(responsable);
        }
        return inscriptionService.inscrire(eleve, classe, connu ? TypeInscription.REINSCRIPTION : TypeInscription.NOUVELLE, new InscriptionService.Provenance(
                p.getEtablissementOrigine() != null ? OrigineInscription.TRANSFERT : OrigineInscription.FAMILLE, p.getEtablissementOrigine(), canal));
    }

    List<RessemblanceDto> doublons(Preinscription p) {
        return doublonService.chercher(new RechercheDto(null, p.getNom(), p.getPrenom(), p.getDateNaissance(), p.isNaissanceApproximative(), p.getNomPere(), p.getNomMere(),
                List.of(p.getTuteurTelephone())));
    }

    private Eleve creerEleve(Preinscription p) {
        return eleveService.create(Eleve.builder().nom(p.getNom()).prenom(p.getPrenom()).dateNaissance(p.getDateNaissance()).naissanceApproximative(p.isNaissanceApproximative())
                .lieuNaissance(p.getLieuNaissance()).sexe(p.getSexe()).nationalite(p.getNationalite()).nomPere(p.getNomPere()).nomMere(p.getNomMere()).adresse(p.getAdresse())
                .commune(p.getCommune()).accordDonnees(true).accordPhoto(p.isAccordPhoto()).accordDate(p.getDeposeeLe().toLocalDate()).accordPar(p.getTuteurPrenom() + " " + p.getTuteurNom())
                .statutScolarite(StatutScolarite.EN_ATTENTE_DECISION).statutDossier(StatutDossier.EN_ATTENTE).dateInscriptionInitiale(LocalDate.now()).build());
    }

    public void refuser(UUID id, String motif) {
        traiter(aTraiter(id), StatutPreinscription.REFUSEE, motif.trim());
    }

    private void traiter(Preinscription p, StatutPreinscription statut, String motif) {
        p.setStatut(statut);
        p.setMotif(motif);
        p.setTraiteeLe(LocalDateTime.now());
        p.setTraiteeParId(auteur.id());
        repository.save(p);
        auteur.tracer("PREINSCRIPTION_" + statut, "Preinscription", p.getId(), null, p.getNumero() + " " + p.getPrenom() + " " + p.getNom() + (motif == null ? "" : " : " + motif));
    }

    private Preinscription aTraiter(UUID id) {
        Preinscription p = preinscription(id);
        if (p.getStatut() != StatutPreinscription.DEPOSEE) {
            throw new RegleGestionException("Cette demande est déjà traitée.");
        }
        return p;
    }

    private Preinscription preinscription(UUID id) {
        Preinscription p = repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Préinscription", id));
        securityService.verifierMemeEtablissement(p.getEtablissementId());
        return p;
    }

    @Transactional(readOnly = true)
    public PreinscriptionPiece piece(UUID id) {
        PreinscriptionPiece piece = pieceRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Pièce", id));
        securityService.verifierMemeEtablissement(piece.getEtablissementId());
        return piece;
    }

    /** Une demande refusée ou laissée sans suite s'efface après six mois, avec ses fichiers. */
    public void effacerAnciennes() {
        for (Preinscription p : repository.findByEtablissementIdAndStatutNotAndDeposeeLeBefore(TenantContext.get(), StatutPreinscription.ACCEPTEE, LocalDateTime.now().minusMonths(MOIS_GARDES))) {
            List<String> fichiers = pieceRepository.findByPreinscriptionIdOrderByType(p.getId()).stream().map(PreinscriptionPiece::getCheminFichier).toList();
            repository.delete(p);
            repository.flush();
            fichiers.forEach(this::effacer);
        }
    }

    private void effacer(String chemin) {
        try {
            Files.deleteIfExists(storageService.resoudre(chemin));
        } catch (IOException e) {
            log.warn("Fichier non effacé : {}", chemin, e);
        }
    }

    private static String vide(String texte) {
        return texte == null || texte.isBlank() ? null : texte.trim();
    }
}
