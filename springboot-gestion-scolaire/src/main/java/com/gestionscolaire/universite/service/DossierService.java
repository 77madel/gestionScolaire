package com.gestionscolaire.universite.service;

import com.gestionscolaire.util.Telephone;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.EleveService;
import com.gestionscolaire.service.UtilisateurService;
import com.gestionscolaire.universite.model.ArchiveDossier;
import com.gestionscolaire.universite.model.Candidature;
import com.gestionscolaire.universite.model.ChampIdentite;
import com.gestionscolaire.universite.model.Coordonnees;
import com.gestionscolaire.universite.model.Depart;
import com.gestionscolaire.universite.model.Droit;
import com.gestionscolaire.universite.model.Fusion;
import com.gestionscolaire.universite.model.Garant;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.ModificationIdentite;
import com.gestionscolaire.universite.model.PieceEtudiant;
import com.gestionscolaire.universite.model.Situation;
import com.gestionscolaire.universite.model.StatutFusion;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.repository.ArchiveDossierRepository;
import com.gestionscolaire.universite.repository.CandidatureRepository;
import com.gestionscolaire.universite.repository.CoordonneesRepository;
import com.gestionscolaire.universite.repository.DepartRepository;
import com.gestionscolaire.universite.repository.DossierRepository;
import com.gestionscolaire.universite.repository.FusionRepository;
import com.gestionscolaire.universite.repository.GarantRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.ModificationIdentiteRepository;
import com.gestionscolaire.universite.repository.PieceEtudiantRepository;
import com.gestionscolaire.universite.web.DossierDtos.CompteDossierDto;
import com.gestionscolaire.universite.web.DossierDtos.ContactsSaisieDto;
import com.gestionscolaire.universite.web.DossierDtos.DepartDossierDto;
import com.gestionscolaire.universite.web.DossierDtos.DocumentDossierDto;
import com.gestionscolaire.universite.web.DossierDtos.DossierDto;
import com.gestionscolaire.universite.web.DossierDtos.DossierResumeDto;
import com.gestionscolaire.universite.web.DossierDtos.GarantDossierDto;
import com.gestionscolaire.universite.web.DossierDtos.IdentiteDto;
import com.gestionscolaire.universite.web.DossierDtos.IdentiteSaisieDto;
import com.gestionscolaire.universite.web.DossierDtos.InscriptionDossierDto;
import com.gestionscolaire.universite.web.DossierDtos.ModificationDto;
import com.gestionscolaire.universite.web.DossierDtos.PageDossiersDto;
import com.gestionscolaire.universite.web.DossierDtos.ParcoursDto;
import com.gestionscolaire.universite.web.DossierDtos.ReglageDossierDto;
import com.gestionscolaire.universite.web.FinanceDtos.MonCompteDto;
import com.gestionscolaire.universite.web.JuryDtos.MonResultatDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/** Dossier de l'étudiant : tout ce que l'université sait de lui, et l'historique de son identité (EF-DOS-01, EF-DOS-02). */
@Service
@RequiredArgsConstructor
@Transactional
public class DossierService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final int PAR_PAGE = 20;

    private final DossierRepository dossierRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final CandidatureRepository candidatureRepository;
    private final CoordonneesRepository coordonneesRepository;
    private final GarantRepository garantRepository;
    private final DepartRepository departRepository;
    private final ArchiveDossierRepository archiveRepository;
    private final FusionRepository fusionRepository;
    private final ModificationIdentiteRepository modificationRepository;
    private final PieceEtudiantRepository pieceRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final UtilisateurService utilisateurService;
    private final EleveService eleveService;
    private final StructureService structureService;
    private final AnneeUniversitaireService anneeService;
    private final SituationService situationService;
    private final JuryService juryService;
    private final PaiementService paiementService;
    private final DiplomeService diplomeService;
    private final Contacts contacts;
    private final Nationalites nationalites;
    private final DossierEtudiant dossiers;
    private final ContexteUniversite contexte;

    // --- Lecture ---

    @Transactional(readOnly = true)
    public PageDossiersDto chercher(String texte, String etat, int page) {
        Perimetre perimetre = contexte.perimetre();
        String cherche = texte == null ? "" : texte.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        String numero = cherche.replaceAll("[\\s.\\-()]", "").replaceFirst("^(\\+|00)223", "");
        // Une liste vide n'est pas permise dans IN : un identifiant qui n'existe pas en tient lieu.
        List<UUID> formations = perimetre.limite() && !perimetre.formations().isEmpty() ? List.copyOf(perimetre.formations()) : List.of(new UUID(0, 0));
        Page<Eleve> trouves = dossierRepository.chercher(TenantContext.get(), !perimetre.limite(), formations, cherche, numero.matches("\\+?\\d{4,}") ? numero : "",
                etat == null || etat.isBlank() ? "TOUS" : etat, PageRequest.of(Math.max(page, 0), PAR_PAGE, Sort.by("nom", "prenom", "matricule")));
        return new PageDossiersDto(resumer(trouves.getContent()), trouves.getTotalElements(), trouves.getTotalPages());
    }

    private List<DossierResumeDto> resumer(List<Eleve> eleves) {
        List<UUID> ids = eleves.stream().map(Eleve::getId).toList();
        Map<UUID, Situation> situations = situationService.situations(eleves);
        Map<UUID, InscriptionUniversitaire> dernieres = inscriptionRepository.findByEleveIdIn(ids).stream().filter(i -> i.getStatut() != StatutInscription.ANNULEE)
                .collect(Collectors.toMap(InscriptionUniversitaire::getEleveId, i -> i, (a, b) -> a.getDateInscription().isAfter(b.getDateInscription()) ? a : b));
        List<UUID> archives = archiveRepository.findAllById(ids).stream().map(ArchiveDossier::getEleveId).toList();
        Map<UUID, String> formations = formations();
        Map<UUID, String> annees = new HashMap<>();
        return eleves.stream().map(e -> {
            InscriptionUniversitaire i = dernieres.get(e.getId());
            return new DossierResumeDto(e.getId(), e.getMatricule(), e.getNom(), e.getPrenom(), e.getDateNaissance(), situations.get(e.getId()), archives.contains(e.getId()),
                    i == null ? null : formations.get(i.getFormationId()), i == null ? null : i.getNiveau(), i == null ? null : annees.computeIfAbsent(i.getAnneeId(), a -> anneeService.annee(a).getLibelle()));
        }).toList();
    }

    @Transactional(readOnly = true)
    public DossierDto lire(UUID id) {
        Eleve e = dossiers.lire(id);
        Map<UUID, String> formations = formations();
        List<InscriptionDossierDto> inscriptions = inscriptionRepository.findByEleveId(id).stream().sorted(Comparator.comparing(InscriptionUniversitaire::getDateInscription).reversed())
                .map(i -> new InscriptionDossierDto(i.getId(), anneeService.annee(i.getAnneeId()).getLibelle(), formations.get(i.getFormationId()), i.getNiveau(), i.getStatut(), i.getDateInscription())).toList();
        List<Candidature> candidatures = candidatureRepository.findByEleveIdInOrderByNumeroAsc(List.of(id));
        List<ParcoursDto> parcours = candidatures.stream().filter(c -> c.getDiplome() != null)
                .map(c -> new ParcoursDto(c.getNumero(), c.getDiplome(), c.getDiplomeNumero(), c.getDiplomeSerie(), c.getDiplomeAnnee(), c.getDiplomeMention())).toList();
        List<DepartDossierDto> departs = !contexte.peut(Droit.DEPARTS_VOIR) ? null : departRepository.findByEleveId(id).stream()
                .sorted(Comparator.comparing(Depart::getDateEffet).reversed())
                .map(d -> new DepartDossierDto(d.getType(), d.getMotif(), d.getDateEffet(), d.getRetourPrevu(), d.getDateRetour(), d.getDecision())).toList();
        List<String> anciens = fusionRepository.findByGardeIdAndStatut(id, StatutFusion.FAITE).stream().map(Fusion::getDoubleMatricule).toList();
        Utilisateur compte = e.getUtilisateur();
        return new DossierDto(id, e.getMatricule(), situationService.situation(e), archiveRepository.findById(id).map(ArchiveDossier::getArchiveLe).orElse(null), AdmissionService.vide(e.getPhoto()) != null,
                identite(e), compte == null ? null : new CompteDossierDto(compte.getLogin(), compte.getEmail(), Boolean.TRUE.equals(compte.getStatutActif()), !compte.isMotDePasseAChanger()),
                garants(id, candidatures), parcours, inscriptions, departs, anciens, dossiers.reglage().isPieceIdentite());
    }

    private IdentiteDto identite(Eleve e) {
        Contacts.Personne p = contacts.etudiants(List.of(e)).get(0);
        return new IdentiteDto(e.getNom(), e.getPrenom(), e.getDateNaissance(), e.getLieuNaissance(), e.getSexe(), nationalites.de(List.of(e.getId())).get(e.getId()), e.getAdresse(), p.telephone(), p.email());
    }

    /** Garants qui ont un compte ; à défaut, celui que l'étudiant a déclaré. */
    private List<GarantDossierDto> garants(UUID eleveId, List<Candidature> candidatures) {
        List<Garant> comptes = garantRepository.findByEleveIdIn(List.of(eleveId));
        if (!comptes.isEmpty()) {
            Map<UUID, Utilisateur> utilisateurs = utilisateurRepository.findAllById(comptes.stream().map(Garant::getUtilisateurId).toList()).stream().collect(Collectors.toMap(Utilisateur::getId, u -> u));
            return comptes.stream().filter(g -> utilisateurs.containsKey(g.getUtilisateurId())).map(g -> {
                Utilisateur u = utilisateurs.get(g.getUtilisateurId());
                return new GarantDossierDto(u.getPrenom() + " " + u.getNom(), g.getLien(), u.getTelephone(), u.getEmail(), true);
            }).toList();
        }
        return coordonneesRepository.findById(eleveId).filter(c -> c.getGarantNom() != null).map(c -> List.of(new GarantDossierDto(c.getGarantNom(), c.getGarantLien(), c.getGarantTelephone(), null, false)))
                .orElseGet(() -> candidatures.stream().filter(c -> c.getGarantNom() != null).reduce((ancienne, recente) -> recente)
                        .map(c -> List.of(new GarantDossierDto(c.getGarantNom(), c.getGarantLien(), c.getGarantTelephone(), null, false))).orElse(List.of()));
    }

    @Transactional(readOnly = true)
    public List<MonResultatDto> resultats(UUID id) {
        return juryService.resultatsPublies(dossiers.lire(id).getId());
    }

    @Transactional(readOnly = true)
    public List<MonCompteDto> paiements(UUID id) {
        return paiementService.comptes(dossiers.lire(id).getId());
    }

    @Transactional(readOnly = true)
    public List<DocumentDossierDto> documents(UUID id) {
        return diplomeService.documentsDe(dossiers.lire(id).getId()).stream().map(d -> new DocumentDossierDto(d.type(), d.numero(), d.diplome(), d.annee(), d.emisLe(), d.remisLe())).toList();
    }

    // --- Identité ---

    @Transactional(readOnly = true)
    public List<ModificationDto> historique(UUID id) {
        dossiers.lire(id);
        return modificationRepository.findByEleveIdOrderByModifieLeDesc(id).stream()
                .map(m -> new ModificationDto(m.getModifieLe(), m.getChamp(), m.getAncienne(), m.getNouvelle(), m.getMotif(), m.getPieceId(), m.getPieceLibelle(), contexte.nomComplet(m.getAuteurId()))).toList();
    }

    public DossierDto corriger(UUID id, IdentiteSaisieDto dto) {
        Eleve e = dossiers.modifiable(id);
        IdentiteDto avant = identite(e);
        PieceEtudiant piece = dto.pieceId() == null ? null : pieceRepository.findById(dto.pieceId()).filter(p -> p.getEleveId().equals(id))
                .orElseThrow(() -> new RegleGestionException("Cette pièce n'est pas dans le dossier de l'étudiant."));
        if (piece == null && dossiers.reglage().isPieceIdentite()) {
            throw new RegleGestionException("Choisissez la pièce qui prouve ce changement. Si elle n'est pas au dossier, ajoutez-la d'abord dans « Pièces ».");
        }
        e.setNom(dto.nom().trim());
        e.setPrenom(dto.prenom().trim());
        e.setDateNaissance(dto.dateNaissance());
        e.setLieuNaissance(AdmissionService.vide(dto.lieuNaissance()));
        e.setSexe(dto.sexe());
        eleveService.update(id, e);
        if (e.getUtilisateur() != null) {
            e.getUtilisateur().setNom(e.getNom());
            e.getUtilisateur().setPrenom(e.getPrenom());
            utilisateurRepository.save(e.getUtilisateur());
        }
        if (conserver(e, avant, dto.motif().trim(), piece) == 0) {
            throw new RegleGestionException("Rien n'a changé.");
        }
        return lire(id);
    }

    public DossierDto changerContacts(UUID id, ContactsSaisieDto dto) {
        Eleve e = dossiers.modifiable(id);
        IdentiteDto avant = identite(e);
        String telephone = Telephone.normaliser(dto.telephone());
        String email = AdmissionService.vide(dto.email());
        Coordonnees c = coordonneesRepository.findById(id).orElse(null);
        if (c != null || !Objects.equals(telephone, avant.telephone()) || !Objects.equals(email, avant.email())) {
            if (c == null) {
                c = new Coordonnees();
                c.setEleveId(id);
            }
            c.setTelephone(telephone);
            c.setEmail(email);
            c.setMiseAJourLe(LocalDateTime.now());
            coordonneesRepository.save(c);
        }
        e.setAdresse(AdmissionService.vide(dto.adresse()));
        eleveService.update(id, e);
        if (!Objects.equals(AdmissionService.vide(dto.nationalite()), avant.nationalite())) {
            nationalites.enregistrer(id, dto.nationalite());
        }
        conserver(e, avant, null, null);
        return lire(id);
    }

    /** Garde une ligne par donnée changée ; rend leur nombre. */
    private int conserver(Eleve e, IdentiteDto avant, String motif, PieceEtudiant piece) {
        coordonneesRepository.flush();
        Map<ChampIdentite, String> anciennes = valeurs(avant);
        Map<ChampIdentite, String> nouvelles = valeurs(identite(e));
        List<ModificationIdentite> changees = new ArrayList<>();
        for (ChampIdentite champ : ChampIdentite.values()) {
            if (!Objects.equals(anciennes.get(champ), nouvelles.get(champ))) {
                changees.add(ModificationIdentite.builder().eleveId(e.getId()).champ(champ).ancienne(anciennes.get(champ)).nouvelle(nouvelles.get(champ)).motif(motif)
                        .pieceId(piece == null ? null : piece.getId()).pieceLibelle(piece == null ? null : piece.getLibelle()).auteurId(contexte.utilisateurId()).modifieLe(LocalDateTime.now()).build());
            }
        }
        modificationRepository.saveAll(changees);
        if (!changees.isEmpty()) {
            contexte.tracer("MODIFICATION_IDENTITE", "Eleve", e.getId(), decrire(changees, false), decrire(changees, true));
        }
        return changees.size();
    }

    private static Map<ChampIdentite, String> valeurs(IdentiteDto i) {
        Map<ChampIdentite, String> v = new HashMap<>();
        v.put(ChampIdentite.NOM, i.nom());
        v.put(ChampIdentite.PRENOM, i.prenom());
        v.put(ChampIdentite.DATE_NAISSANCE, i.dateNaissance().format(DATE));
        v.put(ChampIdentite.LIEU_NAISSANCE, AdmissionService.vide(i.lieuNaissance()));
        v.put(ChampIdentite.SEXE, i.sexe().name());
        v.put(ChampIdentite.NATIONALITE, i.nationalite());
        v.put(ChampIdentite.ADRESSE, AdmissionService.vide(i.adresse()));
        v.put(ChampIdentite.TELEPHONE, i.telephone());
        v.put(ChampIdentite.EMAIL, i.email());
        return v;
    }

    private static String decrire(List<ModificationIdentite> changees, boolean apres) {
        return changees.stream().map(m -> m.getChamp() + " : " + Objects.requireNonNullElse(apres ? m.getNouvelle() : m.getAncienne(), "vide")).collect(Collectors.joining(" ; "));
    }

    /** Ouvre le compte de l'étudiant, ou renvoie le lien d'activation s'il n'a pas encore choisi son mot de passe. */
    public DossierDto ouvrirCompte(UUID id, String email) {
        Eleve e = dossiers.modifiable(id);
        situationService.exigerPresent(e);
        Utilisateur compte = e.getUtilisateur();
        String adresse = email.trim();
        utilisateurRepository.findByEmail(adresse).filter(u -> compte == null || !u.getId().equals(compte.getId())).ifPresent(u -> {
            throw new RegleGestionException("Cette adresse e-mail est déjà utilisée par un autre compte.");
        });
        // L'archivage efface l'adresse du compte : l'étudiant revenu en donne une et choisit un nouveau mot de passe.
        boolean ferme = compte != null && compte.getEmail() == null;
        if (compte != null && !ferme && !compte.isMotDePasseAChanger()) {
            throw new RegleGestionException("Cet étudiant a déjà ouvert son compte. S'il a oublié son mot de passe, il utilise « Mot de passe oublié ».");
        }
        eleveService.update(id, e, adresse);
        if (ferme) {
            utilisateurService.activerCompte(compte.getId());
        }
        if (compte != null) {
            utilisateurService.envoyerIdentifiants(compte);
        }
        contexte.tracer("OUVERTURE_COMPTE_ETUDIANT", "Eleve", id, null, e.getMatricule() + " ; " + adresse);
        return lire(id);
    }

    // --- Règles ---

    @Transactional(readOnly = true)
    public ReglageDossierDto reglage() {
        return DossierEtudiant.presenter(dossiers.reglage());
    }

    public ReglageDossierDto regler(ReglageDossierDto dto) {
        return dossiers.regler(dto);
    }

    private Map<UUID, String> formations() {
        return structureService.formations().stream().collect(Collectors.toMap(f -> f.id(), f -> f.intitule()));
    }
}
