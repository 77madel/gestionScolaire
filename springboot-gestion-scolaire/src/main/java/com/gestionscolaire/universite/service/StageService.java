package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.enums.StatutCompte;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.storage.StorageService;
import com.gestionscolaire.universite.model.Entreprise;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.Memoire;
import com.gestionscolaire.universite.model.Stage;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.StatutMemoire;
import com.gestionscolaire.universite.model.TypeMessage;
import com.gestionscolaire.universite.repository.EntrepriseRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.MemoireRepository;
import com.gestionscolaire.universite.repository.StageRepository;
import com.gestionscolaire.universite.web.StageDtos.EncadreurDto;
import com.gestionscolaire.universite.web.StageDtos.EntrepriseDto;
import com.gestionscolaire.universite.web.StageDtos.EntrepriseSaisieDto;
import com.gestionscolaire.universite.web.StageDtos.SignatureDto;
import com.gestionscolaire.universite.web.StageDtos.StageDto;
import com.gestionscolaire.universite.web.StageDtos.StageSaisieDto;
import com.gestionscolaire.universite.web.StageDtos.StagesDto;
import com.gestionscolaire.universite.web.UniversiteDto.FormationDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Entreprises d'accueil et conventions de stage, jusqu'à la signature des trois parties (EF-STG-01). */
@Service
@RequiredArgsConstructor
@Transactional
public class StageService {

    private static final String DOSSIER = "universite-conventions";
    static final String LIEN_ETUDIANT = "/espace-eleve/memoire";

    private final StageRepository stageRepository;
    private final EntrepriseRepository entrepriseRepository;
    private final MemoireRepository memoireRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final EleveRepository eleveRepository;
    private final EnseignantRepository enseignantRepository;
    private final ReglageStageService reglageService;
    private final AnneeUniversitaireService anneeService;
    private final StructureService structureService;
    private final SituationService situationService;
    private final JustificatifService justificatifService;
    private final PlanningService planningService;
    private final ReferentielPlanning referentiel;
    private final PieceDeposee pieceDeposee;
    private final StorageService storageService;
    private final AlertePresence alerte;
    private final Messagerie messagerie;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    @Transactional(readOnly = true)
    public StagesDto lister(UUID anneeId) {
        anneeService.annee(anneeId);
        return new StagesDto(presenter(contexte.perimetre().parInscription(stageRepository.parAnnee(anneeId), Stage::getInscriptionId)),
                entrepriseRepository.findByEtablissementIdOrderByNom(TenantContext.get()).stream().map(this::toDto).toList(), encadreurs(anneeId));
    }

    /** Enseignants en activité, avec les étudiants qu'ils encadrent déjà dans l'année. */
    List<EncadreurDto> encadreurs(UUID anneeId) {
        Map<UUID, Long> charges = memoireRepository.encadres(anneeId, StatutMemoire.REFUSE).stream().collect(Collectors.groupingBy(Memoire::getDirecteurId, Collectors.counting()));
        return enseignantRepository.findByEtablissementId(TenantContext.get()).stream().filter(e -> e.getStatut() == StatutCompte.ACTIF)
                .sorted(Comparator.comparing(ReferentielPlanning::nom)).map(e -> new EncadreurDto(e.getId(), ReferentielPlanning.nom(e), charges.getOrDefault(e.getId(), 0L))).toList();
    }

    // --- Entreprises ---

    public EntrepriseDto creerEntreprise(EntrepriseSaisieDto dto) {
        return enregistrer(Entreprise.builder().build(), dto);
    }

    public EntrepriseDto modifierEntreprise(UUID id, EntrepriseSaisieDto dto) {
        return enregistrer(entreprise(id), dto);
    }

    private EntrepriseDto enregistrer(Entreprise e, EntrepriseSaisieDto dto) {
        String nom = dto.nom().replaceAll("\\s+", " ").trim();
        if (!nom.equalsIgnoreCase(e.getNom()) && entrepriseRepository.existsByEtablissementIdAndNomIgnoreCase(TenantContext.get(), nom)) {
            throw new RegleGestionException("« " + nom + " » est déjà enregistrée.");
        }
        String avant = e.getId() == null ? null : decrire(e);
        e.setNom(nom);
        e.setSecteur(AdmissionService.vide(dto.secteur()));
        e.setAdresse(dto.adresse().trim());
        e.setRepresentant(dto.representant().trim());
        e.setTelephone(AdmissionService.vide(dto.telephone()));
        e.setEmail(AdmissionService.vide(dto.email()));
        entrepriseRepository.saveAndFlush(e);
        contexte.tracer(avant == null ? "CREATION_ENTREPRISE" : "MODIFICATION_ENTREPRISE", "Entreprise", e.getId(), avant, decrire(e));
        return toDto(e);
    }

    /** Archivée, elle ne reçoit plus de stagiaires ; ses stages restent. */
    public EntrepriseDto archiverEntreprise(UUID id, boolean archivee) {
        Entreprise e = entreprise(id);
        if (e.isArchivee() != archivee) {
            e.setArchivee(archivee);
            entrepriseRepository.saveAndFlush(e);
            contexte.tracer(archivee ? "ARCHIVAGE_ENTREPRISE" : "REACTIVATION_ENTREPRISE", "Entreprise", id, null, e.getNom());
        }
        return toDto(e);
    }

    // --- Stages ---

    public StageDto creer(StageSaisieDto dto) {
        AnneeScolaire annee = anneeService.nonCloturee(dto.anneeId());
        String matricule = dto.matricule().trim();
        Eleve eleve = eleveRepository.findByMatricule(matricule).filter(e -> e.getEtablissementId().equals(TenantContext.get()))
                .orElseThrow(() -> new RegleGestionException("Aucun étudiant ne porte le matricule " + matricule + "."));
        contexte.exigerVisible(eleve);
        situationService.exigerPresent(eleve);
        InscriptionUniversitaire inscription = inscriptionRepository.findByEleveId(eleve.getId()).stream()
                .filter(i -> i.getAnneeId().equals(annee.getId()) && i.getStatut() == StatutInscription.VALIDEE).findFirst()
                .orElseThrow(() -> new RegleGestionException(eleve.getPrenom() + " " + eleve.getNom() + " n'a pas d'inscription validée en " + annee.getLibelle() + "."));
        contexte.verrouiller("stages" + eleve.getId());
        Stage s = Stage.builder().inscriptionId(inscription.getId()).creeLe(LocalDateTime.now()).creeParId(contexte.utilisateurId()).build();
        remplir(s, dto, annee);
        s.setNumero(contexte.numeroSuivant("STG", stageRepository::dernierNumero));
        stageRepository.saveAndFlush(s);
        StageDto resultat = presenter(List.of(s)).get(0);
        contexte.tracer("CREATION_STAGE", "Stage", s.getId(), null, decrire(resultat));
        informer(eleve, "Convention de stage prête", "Votre convention " + s.getNumero() + " avec " + resultat.entreprise() + " attend les signatures. Téléchargez-la dans votre espace.");
        if (s.getEncadreurId() != null) {
            Enseignant encadreur = enseignantRepository.findById(s.getEncadreurId()).orElseThrow();
            if (encadreur.getUtilisateur() != null) {
                alerte.creer(encadreur.getUtilisateur(), TypeNotificationInterne.INFO, "Stage à encadrer", resultat.etudiant() + ", chez " + resultat.entreprise() + ", du "
                        + s.getDebut().format(ControlePlanning.DATE) + " au " + s.getFin().format(ControlePlanning.DATE) + ".", null);
            }
        }
        return resultat;
    }

    /** Une convention signée, même par une seule partie, ne change plus : elle s'annule, ou ses signatures se retirent d'abord. */
    public StageDto modifier(UUID id, StageSaisieDto dto) {
        Stage s = enCours(id);
        if (s.aUneSignature()) {
            throw new RegleGestionException("Une partie a déjà signé cette convention : retirez sa signature avant de changer le stage.");
        }
        InscriptionUniversitaire inscription = inscriptionRepository.findById(s.getInscriptionId()).orElseThrow();
        AnneeScolaire annee = anneeService.nonCloturee(inscription.getAnneeId());
        String avant = decrire(presenter(List.of(s)).get(0));
        contexte.verrouiller("stages" + inscription.getEleveId());
        remplir(s, dto, annee);
        stageRepository.saveAndFlush(s);
        StageDto resultat = presenter(List.of(s)).get(0);
        contexte.tracer("MODIFICATION_STAGE", "Stage", id, avant, decrire(resultat));
        return resultat;
    }

    private void remplir(Stage s, StageSaisieDto dto, AnneeScolaire annee) {
        Entreprise entreprise = entreprise(dto.entrepriseId());
        if (entreprise.isArchivee() && !entreprise.getId().equals(s.getEntrepriseId())) {
            throw new RegleGestionException("« " + entreprise.getNom() + " » est archivée : elle ne reçoit plus de stagiaires.");
        }
        if (!dto.fin().isAfter(dto.debut())) {
            throw new RegleGestionException("Le stage doit finir après son début.");
        }
        if (dto.debut().isBefore(annee.getDateDebut()) || dto.fin().isAfter(annee.getDateFin())) {
            throw new RegleGestionException("Le stage doit se passer pendant l'année " + annee.getLibelle() + ", du " + annee.getDateDebut().format(ControlePlanning.DATE) + " au "
                    + annee.getDateFin().format(ControlePlanning.DATE) + ".");
        }
        stageRepository.findByInscriptionIdInOrderByDebutDesc(List.of(s.getInscriptionId())).stream()
                .filter(x -> !x.getId().equals(s.getId()) && x.getAnnuleLe() == null && !x.getDebut().isAfter(dto.fin()) && !x.getFin().isBefore(dto.debut())).findFirst().ifPresent(x -> {
                    throw new RegleGestionException("Cet étudiant est déjà en stage du " + x.getDebut().format(ControlePlanning.DATE) + " au " + x.getFin().format(ControlePlanning.DATE)
                            + " (convention " + x.getNumero() + ").");
                });
        s.setEntrepriseId(entreprise.getId());
        s.setEncadreurId(dto.encadreurId() == null ? null : referentiel.enseignantActif(dto.encadreurId()).getId());
        s.setSujet(dto.sujet().trim());
        s.setDebut(dto.debut());
        s.setFin(dto.fin());
        s.setMaitre(dto.maitre().trim());
        s.setMaitreTelephone(AdmissionService.vide(dto.maitreTelephone()));
    }

    public StageDto signer(UUID id, SignatureDto dto) {
        Stage s = enCours(id);
        if (dto.date() != null && dto.date().isAfter(LocalDate.now())) {
            throw new RegleGestionException("La date de signature ne peut pas être dans le futur.");
        }
        boolean avant = s.estSignee();
        switch (dto.partie()) {
            case ETUDIANT -> s.setSigneEtudiant(dto.date());
            case ENTREPRISE -> s.setSigneEntreprise(dto.date());
            case UNIVERSITE -> s.setSigneUniversite(dto.date());
        }
        stageRepository.saveAndFlush(s);
        StageDto resultat = presenter(List.of(s)).get(0);
        contexte.tracer(dto.date() == null ? "RETRAIT_SIGNATURE_CONVENTION" : "SIGNATURE_CONVENTION", "Stage", id, null,
                s.getNumero() + ", " + dto.partie() + (dto.date() == null ? "" : " le " + dto.date()));
        if (!avant && s.estSignee()) {
            informer(etudiant(s), "Convention de stage signée", "Votre convention " + s.getNumero() + " avec " + resultat.entreprise() + " est signée par tous. Bon stage !");
        }
        return resultat;
    }

    /** Exemplaire signé et numérisé ; un nouvel envoi remplace le précédent dans la fiche. */
    public StageDto joindre(UUID id, MultipartFile fichier) {
        Stage s = enCours(id);
        String avant = s.getNomFichier();
        s.setFichier(pieceDeposee.ranger(DOSSIER, fichier));
        s.setNomFichier(PieceDeposee.nomAffichable(fichier.getOriginalFilename(), "convention"));
        stageRepository.saveAndFlush(s);
        contexte.tracer("DEPOT_CONVENTION", "Stage", id, avant, s.getNumero() + ", " + s.getNomFichier());
        return presenter(List.of(s)).get(0);
    }

    public StageDto annuler(UUID id, String motif) {
        Stage s = enCours(id);
        s.setAnnuleLe(LocalDateTime.now());
        s.setMotifAnnulation(motif.trim());
        stageRepository.saveAndFlush(s);
        contexte.tracer("ANNULATION_STAGE", "Stage", id, null, s.getNumero() + " ; " + motif.trim());
        informer(etudiant(s), "Stage annulé", "Votre convention " + s.getNumero() + " est annulée. Motif : " + motif.trim());
        return presenter(List.of(s)).get(0);
    }

    // --- Documents ---

    @Transactional(readOnly = true)
    public PlanningService.Document convention(UUID id) {
        return convention(stage(id));
    }

    @Transactional(readOnly = true)
    public AdmissionService.Fichier fichier(UUID id) {
        return fichier(stage(id));
    }

    @Transactional(readOnly = true)
    public PlanningService.Document maConvention(UUID id) {
        return convention(mien(id));
    }

    @Transactional(readOnly = true)
    public AdmissionService.Fichier monFichier(UUID id) {
        return fichier(mien(id));
    }

    List<StageDto> miens(Eleve eleve) {
        return presenter(stageRepository.findByInscriptionIdInOrderByDebutDesc(inscriptionRepository.findByEleveId(eleve.getId()).stream().map(InscriptionUniversitaire::getId).toList()));
    }

    private Stage mien(UUID id) {
        Stage s = stage(id);
        if (!etudiant(s).getId().equals(justificatifService.etudiantConnecte().getId())) {
            throw new ResourceNotFoundException("Stage", id);
        }
        return s;
    }

    private AdmissionService.Fichier fichier(Stage s) {
        if (s.getFichier() == null) {
            throw new ResourceNotFoundException("Convention signée", s.getId());
        }
        return new AdmissionService.Fichier(s.getNomFichier(), s.getFichier(), storageService.lire(s.getFichier()));
    }

    private PlanningService.Document convention(Stage s) {
        StageDto dto = presenter(List.of(s)).get(0);
        Entreprise entreprise = entrepriseRepository.findById(s.getEntrepriseId()).orElseThrow();
        String annee = anneeService.annee(inscriptionRepository.findById(s.getInscriptionId()).orElseThrow().getAnneeId()).getLibelle();
        String texte = ReglageStageService.remplir(reglageService.reglage().getConvention(), Map.ofEntries(Map.entry("universite", planningService.etablissement().getNom()),
                Map.entry("entreprise", entreprise.getNom()), Map.entry("adresse", entreprise.getAdresse()), Map.entry("representant", entreprise.getRepresentant()),
                Map.entry("etudiant", dto.etudiant()), Map.entry("matricule", dto.matricule()), Map.entry("formation", dto.formation()), Map.entry("annee", annee),
                Map.entry("sujet", s.getSujet().replaceAll("[.\\s]+$", "")), Map.entry("debut", s.getDebut().format(ControlePlanning.DATE)), Map.entry("fin", s.getFin().format(ControlePlanning.DATE)),
                Map.entry("maitre", s.getMaitre()), Map.entry("encadreur", dto.encadreur() == null ? "Un enseignant désigné plus tard" : dto.encadreur())));
        return DocumentStage.convention(planningService.etablissement(), dto, texte);
    }

    // --- Outils ---

    private Entreprise entreprise(UUID id) {
        Entreprise e = entrepriseRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Entreprise", id));
        securityService.verifierMemeEtablissement(e.getEtablissementId());
        return e;
    }

    private Stage stage(UUID id) {
        Stage s = stageRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Stage", id));
        securityService.verifierMemeEtablissement(s.getEtablissementId());
        return s;
    }

    private Stage enCours(UUID id) {
        Stage s = stageRepository.verrouiller(id).orElseThrow(() -> new ResourceNotFoundException("Stage", id));
        securityService.verifierMemeEtablissement(s.getEtablissementId());
        if (s.getAnnuleLe() != null) {
            throw new RegleGestionException("Ce stage est annulé.");
        }
        return s;
    }

    private Eleve etudiant(Stage s) {
        return eleveRepository.findById(inscriptionRepository.findById(s.getInscriptionId()).orElseThrow().getEleveId()).orElseThrow();
    }

    private void informer(Eleve eleve, String titre, String message) {
        messagerie.etudiant(eleve, new Messagerie.Avis(TypeMessage.STAGE, TypeNotificationInterne.INFO, titre, message, LIEN_ETUDIANT));
    }

    private EntrepriseDto toDto(Entreprise e) {
        return new EntrepriseDto(e.getId(), e.getNom(), e.getSecteur(), e.getAdresse(), e.getRepresentant(), e.getTelephone(), e.getEmail(), e.isArchivee(),
                stageRepository.countByEntrepriseIdAndAnnuleLeIsNull(e.getId()));
    }

    private List<StageDto> presenter(Collection<Stage> stages) {
        if (stages.isEmpty()) {
            return List.of();
        }
        Map<UUID, InscriptionUniversitaire> inscriptions = inscriptionRepository.findAllById(stages.stream().map(Stage::getInscriptionId).distinct().toList()).stream()
                .collect(Collectors.toMap(InscriptionUniversitaire::getId, Function.identity()));
        Map<UUID, Eleve> eleves = eleveRepository.findAllById(inscriptions.values().stream().map(InscriptionUniversitaire::getEleveId).distinct().toList()).stream()
                .collect(Collectors.toMap(Eleve::getId, Function.identity()));
        Map<UUID, String> entreprises = entrepriseRepository.findAllById(stages.stream().map(Stage::getEntrepriseId).distinct().toList()).stream()
                .collect(Collectors.toMap(Entreprise::getId, Entreprise::getNom));
        Map<UUID, String> encadreurs = enseignantRepository.findAllById(stages.stream().map(Stage::getEncadreurId).filter(Objects::nonNull).distinct().toList()).stream()
                .collect(Collectors.toMap(Enseignant::getId, ReferentielPlanning::nom));
        Map<UUID, String> formations = structureService.formations().stream().collect(Collectors.toMap(FormationDto::id, FormationDto::intitule));
        return stages.stream().map(s -> {
            InscriptionUniversitaire i = inscriptions.get(s.getInscriptionId());
            Eleve e = eleves.get(i.getEleveId());
            return new StageDto(s.getId(), s.getNumero(), e.getMatricule(), e.getPrenom() + " " + e.getNom(), formations.get(i.getFormationId()) + ", année " + i.getNiveau(),
                    s.getEntrepriseId(), entreprises.get(s.getEntrepriseId()), s.getEncadreurId(), encadreurs.get(s.getEncadreurId()), s.getSujet(), s.getDebut(), s.getFin(),
                    s.getMaitre(), s.getMaitreTelephone(), s.getSigneEtudiant(), s.getSigneEntreprise(), s.getSigneUniversite(), s.estSignee(), s.getNomFichier(), s.getAnnuleLe(),
                    s.getMotifAnnulation());
        }).toList();
    }

    private static String decrire(StageDto s) {
        return s.numero() + ", " + s.matricule() + ", " + s.entreprise() + ", du " + s.debut() + " au " + s.fin() + ", maître " + s.maitre()
                + (s.encadreur() == null ? "" : ", encadreur " + s.encadreur()) + " ; " + s.sujet();
    }

    private static String decrire(Entreprise e) {
        return e.getNom() + ", " + e.getAdresse() + ", " + e.getRepresentant() + (e.getTelephone() == null ? "" : ", " + e.getTelephone()) + (e.getEmail() == null ? "" : ", " + e.getEmail());
    }
}
