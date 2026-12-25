package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.fichier.SignatureFichier;
import com.gestionscolaire.gateway.EmailGateway;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.storage.StorageService;
import com.gestionscolaire.universite.model.Campagne;
import com.gestionscolaire.universite.model.CampagnePiece;
import com.gestionscolaire.universite.model.Candidature;
import com.gestionscolaire.universite.model.CandidaturePiece;
import com.gestionscolaire.universite.model.EtatPiece;
import com.gestionscolaire.universite.model.Formation;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.StatutCandidature;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.repository.CampagnePieceRepository;
import com.gestionscolaire.universite.repository.CampagneRepository;
import com.gestionscolaire.universite.repository.CandidaturePieceRepository;
import com.gestionscolaire.universite.repository.CandidatureRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.web.ScolariteDto.CampagneDto;
import com.gestionscolaire.universite.web.ScolariteDto.CampagneSaisieDto;
import com.gestionscolaire.universite.web.ScolariteDto.CandidatureDto;
import com.gestionscolaire.universite.web.ScolariteDto.CandidatureResumeDto;
import com.gestionscolaire.universite.web.ScolariteDto.CandidatureSaisieDto;
import com.gestionscolaire.universite.web.ScolariteDto.ControlePieceDto;
import com.gestionscolaire.universite.web.ScolariteDto.DecisionDto;
import com.gestionscolaire.universite.web.ScolariteDto.DoublonDto;
import com.gestionscolaire.universite.web.ScolariteDto.PieceDemandeeDto;
import com.gestionscolaire.universite.web.ScolariteDto.PieceDeposeeDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Campagnes, candidatures saisies au guichet, pièces et décisions (EF-ADM-01 à 07 et 10). */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class AdmissionService {

    private static final Map<String, String> EXTENSIONS =
            Map.of("application/pdf", ".pdf", "image/jpeg", ".jpg", "image/png", ".png");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final long TAILLE_MAX = 5 * 1024 * 1024; // 5 Mo
    static final int AGE_MINIMAL = 14;
    private static final int MOIS_ADMISSION_AVANT_RENTREE = 9;

    private final CampagneRepository campagneRepository;
    private final CampagnePieceRepository pieceRepository;
    private final CandidatureRepository candidatureRepository;
    private final CandidaturePieceRepository depotRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final EleveRepository eleveRepository;
    private final EtablissementRepository etablissementRepository;
    private final AnneeUniversitaireService anneeService;
    private final StructureService structureService;
    private final StorageService storageService;
    private final SecurityService securityService;
    private final EmailGateway emailGateway;
    private final ContexteUniversite contexte;

    // --- Campagnes ---

    @Transactional(readOnly = true)
    public List<CampagneDto> campagnes(UUID anneeId) {
        anneeService.annee(anneeId);
        return campagneRepository.findByAnneeIdOrderByDebutDesc(anneeId).stream().map(this::toDto).toList();
    }

    public CampagneDto creerCampagne(CampagneSaisieDto dto) {
        AnneeScolaire annee = anneeService.nonCloturee(dto.anneeId());
        Formation formation = structureService.formationActive(dto.formationId());
        StructureService.verifierNiveau(formation, dto.niveau());
        if (campagneRepository.existsByAnneeIdAndFormationIdAndNiveau(dto.anneeId(), dto.formationId(), dto.niveau())) {
            throw new RegleGestionException("Une campagne existe déjà pour cette formation et cette année d'entrée.");
        }
        verifierDates(dto, annee);
        Campagne campagne = campagneRepository.save(Campagne.builder().anneeId(dto.anneeId()).formationId(dto.formationId())
                .niveau(dto.niveau()).debut(dto.debut()).fin(dto.fin()).capacite(dto.capacite())
                .enLigne(dto.enLigne()).build());
        enregistrerPieces(campagne, dto.pieces());
        contexte.tracer("CREATION_CAMPAGNE", "Campagne", campagne.getId(), null, decrire(campagne));
        return toDto(campagne);
    }

    /** Dates, capacité et pièces ; la formation et le niveau d'entrée ne changent plus. */
    public CampagneDto modifierCampagne(UUID id, CampagneSaisieDto dto) {
        Campagne campagne = campagne(id);
        verifierDates(dto, anneeService.nonCloturee(campagne.getAnneeId()));
        long admis = candidatureRepository.countByCampagneIdAndStatut(id, StatutCandidature.ADMISE);
        if (dto.capacite() < admis) {
            throw new RegleGestionException(admis + " candidats sont déjà admis : la capacité ne peut pas être inférieure.");
        }
        String avant = decrire(campagne);
        campagne.setDebut(dto.debut());
        campagne.setFin(dto.fin());
        campagne.setCapacite(dto.capacite());
        campagne.setEnLigne(dto.enLigne());
        enregistrerPieces(campagne, dto.pieces());
        contexte.tracer("MODIFICATION_CAMPAGNE", "Campagne", id, avant, decrire(campagne));
        return toDto(campagne);
    }

    public void supprimerCampagne(UUID id) {
        Campagne campagne = campagne(id);
        if (candidatureRepository.existsByCampagneId(id)) {
            throw new RegleGestionException("Cette campagne a déjà des candidatures : avancez sa date de fin pour la fermer.");
        }
        pieceRepository.deleteAll(pieceRepository.findByCampagneIdOrderByIntitule(id));
        pieceRepository.flush();
        campagneRepository.delete(campagne);
        contexte.tracer("SUPPRESSION_CAMPAGNE", "Campagne", id, decrire(campagne), null);
    }

    private static void verifierDates(CampagneSaisieDto dto, AnneeScolaire annee) {
        if (dto.fin().isBefore(dto.debut())) {
            throw new RegleGestionException("La fin de la campagne précède son début.");
        }
        LocalDate auPlusTot = annee.getDateDebut().minusMonths(MOIS_ADMISSION_AVANT_RENTREE);
        if (dto.debut().isBefore(auPlusTot) || dto.fin().isAfter(annee.getDateFin())) {
            throw new RegleGestionException("La campagne de l'année " + annee.getLibelle() + " se place entre le " + auPlusTot.format(DATE)
                    + " et le " + annee.getDateFin().format(DATE) + ".");
        }
    }

    private void enregistrerPieces(Campagne campagne, List<PieceDemandeeDto> demandees) {
        Map<UUID, CampagnePiece> existantes = pieceRepository.findByCampagneIdOrderByIntitule(campagne.getId()).stream()
                .collect(Collectors.toMap(CampagnePiece::getId, Function.identity()));
        if (demandees.stream().map(p -> p.intitule().trim().toLowerCase()).distinct().count() < demandees.size()) {
            throw new RegleGestionException("La même pièce est demandée deux fois.");
        }
        Set<UUID> gardees = demandees.stream().map(PieceDemandeeDto::id).filter(existantes::containsKey).collect(Collectors.toSet());
        for (CampagnePiece piece : existantes.values()) {
            if (!gardees.contains(piece.getId())) {
                if (depotRepository.existsByPieceId(piece.getId())) {
                    throw new RegleGestionException("« " + piece.getIntitule()
                            + " » a déjà été déposée par un candidat : rendez-la facultative au lieu de la retirer.");
                }
                pieceRepository.delete(piece);
            }
        }
        pieceRepository.flush();
        for (PieceDemandeeDto dto : demandees) {
            CampagnePiece piece = dto.id() != null && existantes.containsKey(dto.id()) ? existantes.get(dto.id())
                    : CampagnePiece.builder().campagneId(campagne.getId()).build();
            piece.setIntitule(dto.intitule().trim());
            piece.setObligatoire(dto.obligatoire());
            pieceRepository.save(piece);
        }
    }

    // --- Candidatures ---

    @Transactional(readOnly = true)
    public List<CandidatureResumeDto> candidatures(UUID campagneId) {
        campagne(campagneId);
        List<Candidature> candidatures = candidatureRepository.findByCampagneIdOrderByNumero(campagneId);
        return candidatures.stream()
                .sorted(Comparator.comparing(Candidature::getDiplomeMoyenne, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(Candidature::getNumero))
                .map(c -> new CandidatureResumeDto(c.getId(), c.getNumero(), c.getNom(), c.getPrenom(), c.getTelephone(),
                        c.getDiplomeMoyenne(), c.getDiplomeMention(), c.getStatut(), estInscrit(c), c.isEnLigne())).toList();
    }

    @Transactional(readOnly = true)
    public CandidatureDto detail(UUID id) {
        return toDto(candidature(id));
    }

    /** Dossiers et étudiants qui ressemblent à cette saisie (EF-ADM-05) ; exclue : le dossier lui-même. */
    @Transactional(readOnly = true)
    public List<DoublonDto> doublons(UUID campagneId, UUID exclue, CandidatureSaisieDto dto) {
        Candidature saisie = new Candidature();
        appliquer(saisie, dto);
        saisie.setId(exclue);
        return doublons(campagne(campagneId), saisie);
    }

    /** confirme : l'agent a vu les doublons possibles et maintient la création. */
    public CandidatureDto creer(UUID campagneId, CandidatureSaisieDto dto, boolean confirme) {
        return toDto(creer(campagneId, dto, confirme, Candidature.builder().creeeParId(contexte.utilisateurId())));
    }

    /** Brouillon issu d'un classeur ; un doublon possible est rejeté, faute de pouvoir demander confirmation. */
    void importer(UUID campagneId, CandidatureSaisieDto dto, UUID importId) {
        creer(campagneId, dto, false, Candidature.builder().creeeParId(contexte.utilisateurId()).importId(importId));
    }

    /** Brouillon ouvert par le candidat : les ressemblances sont signalées à l'agent, jamais à un inconnu. */
    Candidature creerEnLigne(UUID campagneId, CandidatureSaisieDto dto, String codeEmpreinte) {
        return creer(campagneId, dto, true, Candidature.builder().enLigne(true).codeEmpreinte(codeEmpreinte));
    }

    private Candidature creer(UUID campagneId, CandidatureSaisieDto dto, boolean confirme, Candidature.CandidatureBuilder origine) {
        Campagne campagne = campagne(campagneId);
        exigerPeriode(campagne);
        Candidature candidature = origine.campagneId(campagneId).statut(StatutCandidature.BROUILLON)
                .creeeLe(LocalDateTime.now()).build();
        appliquer(candidature, dto);
        exigerSansDoublon(campagne, candidature, confirme);
        candidature.setNumero(contexte.numeroSuivant("C", candidatureRepository::dernierNumero));
        candidature = candidatureRepository.save(candidature);
        contexte.tracer("CREATION_CANDIDATURE", "Candidature", candidature.getId(), null, decrire(candidature));
        return candidature;
    }

    public CandidatureDto modifier(UUID id, CandidatureSaisieDto dto) {
        Candidature candidature = modifiable(id);
        String avant = decrire(candidature);
        appliquer(candidature, dto);
        if (candidature.getStatut() == StatutCandidature.SOUMISE) {
            exigerComplet(candidature);
        }
        contexte.tracer("MODIFICATION_CANDIDATURE", "Candidature", id, avant, decrire(candidature));
        return toDto(candidatureRepository.save(candidature));
    }

    public void supprimer(UUID id) {
        Candidature candidature = candidature(id);
        if (candidature.getStatut() != StatutCandidature.BROUILLON) {
            throw new RegleGestionException("Seul un brouillon peut être supprimé : un dossier envoyé reçoit une décision.");
        }
        depotRepository.deleteAll(depotRepository.findByCandidatureId(id));
        depotRepository.flush();
        candidatureRepository.delete(candidature);
        contexte.tracer("SUPPRESSION_CANDIDATURE", "Candidature", id, decrire(candidature), null);
    }

    public CandidatureDto soumettre(UUID id, boolean confirme) {
        Candidature candidature = candidature(id);
        if (candidature.getStatut() != StatutCandidature.BROUILLON) {
            throw new RegleGestionException("Ce dossier a déjà été envoyé.");
        }
        Campagne campagne = campagne(candidature.getCampagneId());
        exigerPeriode(campagne);
        exigerComplet(candidature);
        exigerSansDoublon(campagne, candidature, confirme);
        candidature.setStatut(StatutCandidature.SOUMISE);
        contexte.tracer("SOUMISSION_CANDIDATURE", "Candidature", id, null, decrire(candidature));
        return toDto(candidatureRepository.save(candidature));
    }

    // --- Pièces ---

    /** Dépose ou remplace une pièce ; elle repasse alors « à contrôler ». */
    public CandidatureDto deposerPiece(UUID id, UUID pieceId, MultipartFile fichier) {
        Candidature candidature = modifiable(id);
        CampagnePiece piece = piece(candidature, pieceId);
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
        CandidaturePiece depot = depotRepository.findByCandidatureIdAndPieceId(id, pieceId)
                .orElseGet(() -> CandidaturePiece.builder().candidatureId(id).pieceId(pieceId).build());
        if (depot.getFichier() != null) {
            supprimerApresValidation(depot.getFichier());
        }
        try {
            depot.setFichier(storageService.sauvegarder("universite-candidatures", UUID.randomUUID() + EXTENSIONS.get(type),
                    fichier.getBytes()));
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible de lire le fichier envoyé", e);
        }
        depot.setNomFichier(nomAffichable(fichier.getOriginalFilename(), piece.getIntitule()));
        depot.setEtat(EtatPiece.DEPOSEE);
        depot.setMotif(null);
        depotRepository.save(depot);
        contexte.tracer("DEPOT_PIECE", "Candidature", id, null, piece.getIntitule());
        return toDto(candidature);
    }

    /** Le fichier remplacé disparaît seulement si le remplacement est bien enregistré. */
    private void supprimerApresValidation(String chemin) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    Files.deleteIfExists(storageService.resoudre(chemin));
                } catch (IOException e) {
                    log.warn("Pièce remplacée non effacée : {}", chemin, e);
                }
            }
        });
    }

    public CandidatureDto controlerPiece(UUID id, UUID pieceId, ControlePieceDto dto) {
        Candidature candidature = modifiable(id);
        CampagnePiece piece = piece(candidature, pieceId);
        CandidaturePiece depot = depot(id, pieceId);
        String motif = vide(dto.motif());
        if (!dto.conforme() && motif == null) {
            throw new RegleGestionException("Indiquez pourquoi la pièce est rejetée.");
        }
        depot.setEtat(dto.conforme() ? EtatPiece.CONFORME : EtatPiece.REJETEE);
        depot.setMotif(dto.conforme() ? null : motif);
        depotRepository.save(depot);
        contexte.tracer("CONTROLE_PIECE", "Candidature", id, null, piece.getIntitule() + " : " + depot.getEtat()
                + (dto.conforme() ? "" : " (" + motif + ")"));
        if (!dto.conforme() && candidature.isEnLigne() && candidature.getEmail() != null) {
            emailGateway.envoyer(candidature.getEmail(), "Votre candidature " + candidature.getNumero(), "Bonjour " + candidature.getPrenom()
                    + " " + candidature.getNom() + ",\n\nLa pièce « " + piece.getIntitule() + " » n'est pas acceptée. Motif : " + motif
                    + "\nReprenez votre dossier avec votre numéro et votre code d'accès pour la remplacer.");
        }
        return toDto(candidature);
    }

    public record Fichier(String nom, String chemin, byte[] contenu) {
    }

    @Transactional(readOnly = true)
    public Fichier fichier(UUID id, UUID pieceId) {
        candidature(id);
        CandidaturePiece depot = depot(id, pieceId);
        return new Fichier(depot.getNomFichier(), depot.getFichier(), storageService.lire(depot.getFichier()));
    }

    // --- Décision ---

    public CandidatureDto decider(UUID id, DecisionDto dto) {
        Candidature candidature = candidature(id);
        if (candidature.getStatut() == StatutCandidature.BROUILLON) {
            throw new RegleGestionException("Ce dossier n'a pas encore été envoyé.");
        }
        if (estInscrit(candidature)) {
            throw new RegleGestionException("Ce candidat est déjà inscrit : la décision ne change plus.");
        }
        UUID decideur = contexte.utilisateurId();
        if (decideur != null && decideur.equals(candidature.getCreeeParId())) {
            throw new RegleGestionException("Vous avez saisi ce dossier : la décision revient à une autre personne.");
        }
        Campagne campagne = campagneRepository.verrouiller(candidature.getCampagneId()).orElseThrow();
        anneeService.nonCloturee(campagne.getAnneeId());
        String motif = vide(dto.motif());
        String equivalence = vide(dto.equivalence());
        switch (dto.decision()) {
            case ADMISE -> verifierAdmission(candidature, campagne, equivalence);
            case REFUSEE, LISTE_ATTENTE -> {
                if (motif == null) {
                    throw new RegleGestionException("Indiquez le motif de la décision.");
                }
            }
            default -> throw new RegleGestionException("Choisissez admis, liste d'attente ou refusé.");
        }
        String avant = decrire(candidature);
        boolean admise = dto.decision() == StatutCandidature.ADMISE;
        candidature.setStatut(dto.decision());
        candidature.setMotifDecision(motif);
        candidature.setEquivalence(admise ? equivalence : null);
        candidature.setCreditsReconnus(admise ? dto.creditsReconnus() : null);
        candidature.setDecideeParId(decideur);
        candidature.setDecideeLe(LocalDateTime.now());
        candidature.setNotifieeLe(notifier(candidature, campagne) ? LocalDateTime.now() : null);
        contexte.tracer("DECISION_CANDIDATURE", "Candidature", id, avant, decrire(candidature)
                + (motif == null ? "" : " ; " + motif));
        return toDto(candidatureRepository.save(candidature));
    }

    private void verifierAdmission(Candidature candidature, Campagne campagne, String equivalence) {
        Map<UUID, CandidaturePiece> depots = depots(candidature.getId());
        List<String> nonConformes = pieceRepository.findByCampagneIdOrderByIntitule(campagne.getId()).stream()
                .filter(CampagnePiece::isObligatoire)
                .filter(p -> !depots.containsKey(p.getId()) || depots.get(p.getId()).getEtat() != EtatPiece.CONFORME)
                .map(CampagnePiece::getIntitule).toList();
        if (!nonConformes.isEmpty()) {
            throw new RegleGestionException("Pièces à contrôler avant l'admission : " + String.join(", ", nonConformes) + ".");
        }
        if (campagne.getNiveau() > 1 && equivalence == null) {
            throw new RegleGestionException("Une entrée en année " + campagne.getNiveau() + " exige une décision d'équivalence.");
        }
        if (candidature.getStatut() != StatutCandidature.ADMISE && candidatureRepository
                .countByCampagneIdAndStatut(campagne.getId(), StatutCandidature.ADMISE) >= campagne.getCapacite()) {
            throw new RegleGestionException("Les " + campagne.getCapacite()
                    + " places sont prises : placez le candidat en liste d'attente ou augmentez la capacité.");
        }
    }

    /** Prévient le candidat par e-mail s'il en a donné un ; false : il reste à prévenir autrement. */
    private boolean notifier(Candidature c, Campagne campagne) {
        if (c.getEmail() == null) {
            return false;
        }
        String universite = etablissementRepository.findById(TenantContext.get()).map(e -> e.getNom()).orElse("L'université");
        String formation = structureService.formation(campagne.getFormationId()).getIntitule();
        String decision = switch (c.getStatut()) {
            case ADMISE -> "Vous êtes admis(e). Présentez-vous au service de la scolarité pour votre inscription.";
            case LISTE_ATTENTE -> "Votre candidature est placée en liste d'attente. Motif : " + c.getMotifDecision();
            default -> "Votre candidature n'a pas été retenue. Motif : " + c.getMotifDecision();
        };
        return emailGateway.envoyer(c.getEmail(), "Votre candidature " + c.getNumero(), "Bonjour " + c.getPrenom() + " "
                + c.getNom() + ",\n\nFormation demandée : " + formation + ".\n" + decision + "\n\n" + universite);
    }

    // --- Accès partagé avec l'inscription ---

    Candidature candidature(UUID id) {
        Candidature candidature = candidatureRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Candidature", id));
        securityService.verifierMemeEtablissement(candidature.getEtablissementId());
        return candidature;
    }

    Campagne campagne(UUID id) {
        Campagne campagne = campagneRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Campagne", id));
        securityService.verifierMemeEtablissement(campagne.getEtablissementId());
        return campagne;
    }

    void rattacherEtudiant(Candidature candidature, UUID eleveId) {
        candidature.setEleveId(eleveId);
        candidatureRepository.save(candidature);
    }

    /** Étudiants déjà connus sous la même identité, hors celui auquel le dossier est rattaché. */
    List<Eleve> homonymes(Candidature c) {
        if (c.getEleveId() != null || c.getDateNaissance() == null) {
            return List.of();
        }
        return eleveRepository.findByEtablissementIdAndNomIgnoreCaseAndPrenomIgnoreCaseAndDateNaissance(
                TenantContext.get(), c.getNom(), c.getPrenom(), c.getDateNaissance());
    }

    // --- Règles et conversions ---

    private Candidature modifiable(UUID id) {
        Candidature candidature = candidature(id);
        if (candidature.getStatut() != StatutCandidature.BROUILLON && candidature.getStatut() != StatutCandidature.SOUMISE) {
            throw new RegleGestionException("Une décision est déjà prise : le dossier ne se modifie plus.");
        }
        return candidature;
    }

    void exigerPeriode(Campagne campagne) {
        anneeService.nonCloturee(campagne.getAnneeId());
        if (!estOuverte(campagne)) {
            throw new RegleGestionException("Aucune candidature n'est acceptée hors de la campagne (du "
                    + campagne.getDebut().format(DATE) + " au " + campagne.getFin().format(DATE) + ").");
        }
    }

    static boolean estOuverte(Campagne campagne) {
        LocalDate jour = LocalDate.now();
        return !jour.isBefore(campagne.getDebut()) && !jour.isAfter(campagne.getFin());
    }

    private void exigerComplet(Candidature candidature) {
        List<String> manques = manques(candidature);
        if (!manques.isEmpty()) {
            throw new RegleGestionException("Dossier incomplet. Il manque : " + String.join(", ", manques) + ".");
        }
    }

    private void exigerSansDoublon(Campagne campagne, Candidature candidature, boolean confirme) {
        List<DoublonDto> doublons = confirme ? List.of() : doublons(campagne, candidature);
        if (!doublons.isEmpty()) {
            throw new RegleGestionException("Doublon possible avec " + doublons.stream()
                    .map(d -> d.reference() + " " + d.prenom() + " " + d.nom()).collect(Collectors.joining(", ")) + ".");
        }
    }

    private List<DoublonDto> doublons(Campagne campagne, Candidature c) {
        List<DoublonDto> doublons = new ArrayList<>();
        String telephone = c.getTelephone() == null ? "" : c.getTelephone();
        String numero = c.getDiplomeNumero() == null ? "" : c.getDiplomeNumero();
        candidatureRepository.ressemblants(TenantContext.get(), campagne.getAnneeId(), c.getNom(), c.getPrenom(), telephone, numero)
                .stream().filter(autre -> !autre.getId().equals(c.getId()))
                // Même nom mais dates de naissance différentes : deux personnes, sauf même téléphone ou même diplôme.
                .filter(autre -> c.getDateNaissance() == null || autre.getDateNaissance() == null
                        || c.getDateNaissance().equals(autre.getDateNaissance())
                        || telephone.equals(autre.getTelephone())
                        || !numero.isEmpty() && numero.equalsIgnoreCase(autre.getDiplomeNumero()))
                .map(autre -> new DoublonDto("CANDIDATURE", autre.getNumero(), autre.getNom(), autre.getPrenom(),
                        autre.getDateNaissance(), autre.getTelephone())).forEach(doublons::add);
        homonymes(c).stream().map(e -> new DoublonDto("ETUDIANT", e.getMatricule(), e.getNom(), e.getPrenom(),
                e.getDateNaissance(), null)).forEach(doublons::add);
        return doublons;
    }

    private List<String> manques(Candidature c) {
        List<String> manques = new ArrayList<>();
        exiger(manques, c.getDateNaissance(), "date de naissance");
        exiger(manques, c.getLieuNaissance(), "lieu de naissance");
        exiger(manques, c.getSexe(), "sexe");
        exiger(manques, c.getNationalite(), "nationalité");
        exiger(manques, c.getTelephone(), "téléphone");
        exiger(manques, c.getDiplome(), "diplôme d'accès");
        exiger(manques, c.getDiplomeSerie(), "série ou spécialité du diplôme");
        exiger(manques, c.getDiplomeAnnee(), "année du diplôme");
        exiger(manques, c.getDiplomeMention(), "mention du diplôme");
        Map<UUID, CandidaturePiece> depots = c.getId() == null ? Map.of() : depots(c.getId());
        pieceRepository.findByCampagneIdOrderByIntitule(c.getCampagneId()).stream()
                .filter(p -> p.isObligatoire() && !depots.containsKey(p.getId()))
                .forEach(p -> manques.add("pièce « " + p.getIntitule() + " »"));
        return manques;
    }

    private static void exiger(List<String> manques, Object valeur, String libelle) {
        if (valeur == null) {
            manques.add(libelle);
        }
    }

    private void appliquer(Candidature c, CandidatureSaisieDto dto) {
        LocalDate jour = LocalDate.now();
        if (dto.dateNaissance() != null && (dto.dateNaissance().isAfter(jour.minusYears(AGE_MINIMAL))
                || dto.dateNaissance().isBefore(jour.minusYears(100)))) {
            throw new RegleGestionException("La date de naissance n'est pas plausible pour un candidat.");
        }
        if (dto.diplomeAnnee() != null && (dto.diplomeAnnee() > jour.getYear() || dto.diplomeAnnee() < 1950
                || dto.dateNaissance() != null && dto.diplomeAnnee() < dto.dateNaissance().getYear() + AGE_MINIMAL)) {
            throw new RegleGestionException("L'année du diplôme n'est pas plausible.");
        }
        if (vide(dto.garantNom()) != null && dto.garantLien() == null) {
            throw new RegleGestionException("Choisissez le lien avec le garant.");
        }
        c.setEleveId(etudiantExistant(vide(dto.matriculeExistant())));
        c.setNom(dto.nom().trim());
        c.setPrenom(dto.prenom().trim());
        c.setDateNaissance(dto.dateNaissance());
        c.setLieuNaissance(vide(dto.lieuNaissance()));
        c.setSexe(dto.sexe());
        c.setNationalite(vide(dto.nationalite()));
        c.setTelephone(Telephone.normaliser(dto.telephone()));
        c.setEmail(vide(dto.email()));
        c.setAdresse(vide(dto.adresse()));
        c.setGarantNom(vide(dto.garantNom()));
        c.setGarantLien(dto.garantLien());
        c.setGarantTelephone(Telephone.normaliser(dto.garantTelephone()));
        c.setDiplome(vide(dto.diplome()));
        c.setDiplomeNumero(vide(dto.diplomeNumero()));
        c.setDiplomeSerie(vide(dto.diplomeSerie()));
        c.setDiplomeAnnee(dto.diplomeAnnee());
        c.setDiplomeMention(vide(dto.diplomeMention()));
        c.setDiplomeMoyenne(dto.diplomeMoyenne());
    }

    private UUID etudiantExistant(String matricule) {
        return matricule == null ? null : eleveRepository.findByMatricule(matricule)
                .filter(e -> e.getEtablissementId().equals(TenantContext.get())).map(Eleve::getId)
                .orElseThrow(() -> new RegleGestionException("Aucun étudiant ne porte le matricule " + matricule + "."));
    }

    private boolean estInscrit(Candidature c) {
        return inscriptionRepository.existsByCandidatureIdAndStatutNot(c.getId(), StatutInscription.ANNULEE);
    }

    private CampagnePiece piece(Candidature candidature, UUID pieceId) {
        return pieceRepository.findById(pieceId).filter(p -> p.getCampagneId().equals(candidature.getCampagneId()))
                .orElseThrow(() -> new ResourceNotFoundException("Pièce", pieceId));
    }

    private CandidaturePiece depot(UUID candidatureId, UUID pieceId) {
        return depotRepository.findByCandidatureIdAndPieceId(candidatureId, pieceId)
                .orElseThrow(() -> new RegleGestionException("Cette pièce n'a pas encore été déposée."));
    }

    private Map<UUID, CandidaturePiece> depots(UUID candidatureId) {
        return depotRepository.findByCandidatureId(candidatureId).stream()
                .collect(Collectors.toMap(CandidaturePiece::getPieceId, Function.identity()));
    }

    private static String nomAffichable(String nomOriginal, String defaut) {
        String nom = nomOriginal == null || nomOriginal.isBlank() ? defaut : nomOriginal.replaceAll("[\\p{Cntrl}\"\\\\/]", "_");
        return nom.length() > 200 ? nom.substring(nom.length() - 200) : nom;
    }

    static String vide(String texte) {
        return texte == null || texte.isBlank() ? null : texte.trim();
    }

    private static String decrire(Campagne c) {
        return "année " + c.getNiveau() + ", du " + c.getDebut() + " au " + c.getFin() + ", " + c.getCapacite() + " places";
    }

    private static String decrire(Candidature c) {
        return c.getNumero() + " " + c.getPrenom() + " " + c.getNom() + " (" + c.getStatut() + ")";
    }

    private CampagneDto toDto(Campagne c) {
        Map<StatutCandidature, Long> nombres = new HashMap<>();
        for (StatutCandidature statut : StatutCandidature.values()) {
            nombres.put(statut, candidatureRepository.countByCampagneIdAndStatut(c.getId(), statut));
        }
        return new CampagneDto(c.getId(), c.getAnneeId(), c.getFormationId(),
                structureService.formation(c.getFormationId()).getIntitule(), c.getNiveau(), c.getDebut(), c.getFin(),
                c.getCapacite(), pieceRepository.findByCampagneIdOrderByIntitule(c.getId()).stream()
                        .map(p -> new PieceDemandeeDto(p.getId(), p.getIntitule(), p.isObligatoire())).toList(),
                c.isEnLigne(), estOuverte(c), nombres.get(StatutCandidature.BROUILLON), nombres.get(StatutCandidature.SOUMISE),
                nombres.get(StatutCandidature.ADMISE), nombres.get(StatutCandidature.LISTE_ATTENTE),
                nombres.get(StatutCandidature.REFUSEE));
    }

    private CandidatureDto toDto(Candidature c) {
        Map<UUID, CandidaturePiece> depots = depots(c.getId());
        List<PieceDeposeeDto> pieces = pieceRepository.findByCampagneIdOrderByIntitule(c.getCampagneId()).stream().map(p -> {
            CandidaturePiece depot = depots.get(p.getId());
            return depot == null ? new PieceDeposeeDto(p.getId(), p.getIntitule(), p.isObligatoire(), null, null, null)
                    : new PieceDeposeeDto(p.getId(), p.getIntitule(), p.isObligatoire(), depot.getNomFichier(),
                            depot.getEtat(), depot.getMotif());
        }).toList();
        String matricule = c.getEleveId() == null ? null
                : eleveRepository.findById(c.getEleveId()).map(Eleve::getMatricule).orElse(null);
        UUID inscriptionId = c.getEleveId() == null ? null : inscriptionRepository.findByEleveId(c.getEleveId()).stream()
                .filter(i -> c.getId().equals(i.getCandidatureId()) && i.getStatut() != StatutInscription.ANNULEE)
                .map(InscriptionUniversitaire::getId).findFirst().orElse(null);
        return new CandidatureDto(c.getId(), c.getNumero(), c.getStatut(), toDto(campagne(c.getCampagneId())),
                new CandidatureSaisieDto(c.getNom(), c.getPrenom(), c.getDateNaissance(), c.getLieuNaissance(), c.getSexe(),
                        c.getNationalite(), c.getTelephone(), c.getEmail(), c.getAdresse(), c.getGarantNom(), c.getGarantLien(),
                        c.getGarantTelephone(), c.getDiplome(), c.getDiplomeNumero(), c.getDiplomeSerie(), c.getDiplomeAnnee(),
                        c.getDiplomeMention(), c.getDiplomeMoyenne(), matricule),
                pieces, c.getStatut() == StatutCandidature.BROUILLON ? manques(c) : List.of(),
                contexte.nomComplet(c.getCreeeParId()), contexte.nomComplet(c.getDecideeParId()), c.getDecideeLe(),
                c.getMotifDecision(), c.getEquivalence(), c.getCreditsReconnus(), c.getNotifieeLe(), inscriptionId, c.isEnLigne(),
                c.isEnLigne() && c.getStatut() == StatutCandidature.SOUMISE ? doublons(campagne(c.getCampagneId()), c) : List.of());
    }
}
