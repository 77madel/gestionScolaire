package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Salle;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.SalleRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.storage.StorageService;
import com.gestionscolaire.universite.model.Diffusion;
import com.gestionscolaire.universite.model.Ec;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.Memoire;
import com.gestionscolaire.universite.model.RendezVousMemoire;
import com.gestionscolaire.universite.model.ReglageStage;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.StatutMemoire;
import com.gestionscolaire.universite.model.TypeMessage;
import com.gestionscolaire.universite.model.Ue;
import com.gestionscolaire.universite.model.VersionMemoire;
import com.gestionscolaire.universite.repository.EcRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.MemoireRepository;
import com.gestionscolaire.universite.repository.RendezVousMemoireRepository;
import com.gestionscolaire.universite.repository.UeRepository;
import com.gestionscolaire.universite.repository.VersionMemoireRepository;
import com.gestionscolaire.universite.web.StageDtos.AvisMemoireSaisieDto;
import com.gestionscolaire.universite.web.StageDtos.ChoixMemoireDto;
import com.gestionscolaire.universite.web.StageDtos.ConditionDto;
import com.gestionscolaire.universite.web.StageDtos.CoursMemoireDto;
import com.gestionscolaire.universite.web.StageDtos.DecisionThemeDto;
import com.gestionscolaire.universite.web.StageDtos.MemoireDetailDto;
import com.gestionscolaire.universite.web.StageDtos.MemoireDto;
import com.gestionscolaire.universite.web.StageDtos.MonMemoireDto;
import com.gestionscolaire.universite.web.StageDtos.RendezVousSaisieDto;
import com.gestionscolaire.universite.web.StageDtos.SalleSoutenanceDto;
import com.gestionscolaire.universite.web.StageDtos.ThemeProcheDto;
import com.gestionscolaire.universite.web.StageDtos.ThemeSaisieDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Mémoires : thème, encadrement, versions du manuscrit, autorisation de soutenir et archivage (EF-STG-02 à 06, 09). */
@Service
@RequiredArgsConstructor
@Transactional
public class MemoireService {

    private static final String DOSSIER = "universite-memoires";
    static final String LIEN = "/universite/memoires";
    private static final Pattern COURS_DE_MEMOIRE = Pattern.compile("memoire|projet|stage|soutenance");

    private final MemoireRepository memoireRepository;
    private final RendezVousMemoireRepository rendezVousRepository;
    private final VersionMemoireRepository versionRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final EcRepository ecRepository;
    private final UeRepository ueRepository;
    private final EleveRepository eleveRepository;
    private final EnseignantRepository enseignantRepository;
    private final SalleRepository salleRepository;
    private final VueMemoire vue;
    private final StageService stageService;
    private final ReglageStageService reglageService;
    private final AnneeUniversitaireService anneeService;
    private final SituationService situationService;
    private final JustificatifService justificatifService;
    private final ReferentielPlanning referentiel;
    private final ReferentielNotes referentielNotes;
    private final PieceDeposee pieceDeposee;
    private final StorageService storageService;
    private final AlertePresence alerte;
    private final Messagerie messagerie;
    private final ContexteUniversite contexte;

    // --- Étudiant ---

    @Transactional(readOnly = true)
    public MonMemoireDto mien() {
        Eleve eleve = justificatifService.etudiantConnecte();
        Optional<InscriptionUniversitaire> ouverte = inscriptionOuverte(eleve);
        List<Memoire> miens = miens(eleve);
        Memoire m = ouverte.flatMap(i -> miens.stream().filter(x -> x.getInscriptionId().equals(i.getId())).findFirst()).orElse(miens.isEmpty() ? null : miens.get(0));
        boolean peutProposer = ouverte.isPresent() && miens.stream().filter(x -> x.getInscriptionId().equals(ouverte.get().getId())).allMatch(MemoireService::enAttente);
        return new MonMemoireDto(peutProposer, m == null ? null : vue.detail(m, false), stageService.miens(eleve),
                peutProposer ? stageService.encadreurs(ouverte.get().getAnneeId()) : List.of());
    }

    /** Dépose un thème, ou corrige celui qui attend une décision ou qui a été refusé (EF-STG-02). */
    public MonMemoireDto proposer(ThemeSaisieDto dto) {
        Eleve eleve = justificatifService.etudiantConnecte();
        situationService.exigerPresent(eleve);
        InscriptionUniversitaire i = inscriptionOuverte(eleve).orElseThrow(() -> new RegleGestionException("Il faut une inscription validée dans l'année ouverte pour proposer un thème."));
        contexte.verrouiller("memoire" + eleve.getId());
        Memoire m = miens(eleve).stream().filter(x -> x.getInscriptionId().equals(i.getId())).findFirst()
                .map(x -> memoireRepository.verrouiller(x.getId()).orElseThrow()).orElseGet(() -> Memoire.builder().inscriptionId(i.getId()).build());
        if (m.getId() != null && !enAttente(m)) {
            throw new RegleGestionException("Votre thème est validé : adressez-vous à votre directeur pour le faire évoluer.");
        }
        String avant = m.getId() == null ? null : m.getStatut() + " ; " + m.getTheme();
        m.setGenre(dto.genre());
        m.setTheme(dto.theme().replaceAll("\\s+", " ").trim());
        m.setResume(dto.resume().trim());
        m.setDirecteurSouhaiteId(dto.directeurSouhaiteId() == null ? null : referentiel.enseignantActif(dto.directeurSouhaiteId()).getId());
        m.setStatut(StatutMemoire.PROPOSE);
        m.setProposeLe(LocalDateTime.now());
        m.setDecisionMotif(null);
        memoireRepository.saveAndFlush(m);
        contexte.tracer("PROPOSITION_THEME", "Memoire", m.getId(), avant, eleve.getMatricule() + " ; " + m.getTheme());
        alerte.prevenir(Role.RESPONSABLE_PEDAGOGIQUE, "Thème de mémoire à valider", VueMemoire.nom(eleve) + " propose : « " + m.getTheme() + " ».", LIEN + "/" + m.getId());
        return mien();
    }

    /** Pendant l'encadrement, une version de travail ; après la soutenance, la version finale corrigée (EF-STG-05). */
    public MonMemoireDto deposer(MultipartFile fichier, String commentaire) {
        Memoire m = aMoi();
        if (m.getStatut() == StatutMemoire.AUTORISE) {
            throw new RegleGestionException("La soutenance est autorisée sur votre dernière version. Vous déposerez la version finale après la soutenance.");
        }
        boolean finale = m.getStatut() == StatutMemoire.SOUTENU;
        if (enAttente(m)) {
            throw new RegleGestionException("Votre thème doit d'abord être validé.");
        }
        if (m.getTransmisLe() != null) {
            throw new RegleGestionException("Votre mémoire est déjà à la bibliothèque.");
        }
        String precision = AdmissionService.vide(commentaire);
        if (precision != null && precision.length() > 500) {
            throw new RegleGestionException("Le commentaire dépasse 500 caractères.");
        }
        int numero = versionRepository.findByMemoireIdOrderByNumeroDesc(m.getId()).stream().mapToInt(VersionMemoire::getNumero).findFirst().orElse(0) + 1;
        VersionMemoire v = versionRepository.saveAndFlush(VersionMemoire.builder().memoireId(m.getId()).numero(numero).fichier(pieceDeposee.rangerManuscrit(DOSSIER, fichier))
                .nomFichier(PieceDeposee.nomAffichable(fichier.getOriginalFilename(), "memoire.pdf")).commentaire(precision).deposeeLe(LocalDateTime.now()).finale(finale).build());
        contexte.tracer("DEPOT_MANUSCRIT", "Memoire", m.getId(), null, "Version " + numero + (finale ? " finale" : "") + ", " + v.getNomFichier());
        String auteur = VueMemoire.nom(etudiant(m));
        if (finale) {
            alerte.prevenir(Role.SECRETARIAT, "Version finale déposée", auteur + " a déposé la version finale de son mémoire.", LIEN + "/" + m.getId());
        } else {
            prevenirDirecteur(m, "Manuscrit déposé", auteur + " a déposé la version " + numero + " de son mémoire. Donnez votre avis.");
        }
        return mien();
    }

    /** Modifiable jusqu'à la remise à la bibliothèque (EF-STG-09). */
    public MonMemoireDto accorder(Diffusion diffusion) {
        Memoire m = aMoi();
        if (m.getStatut() != StatutMemoire.SOUTENU || m.getTransmisLe() != null) {
            throw new RegleGestionException(m.getTransmisLe() != null ? "Votre mémoire est déjà à la bibliothèque : adressez-vous à elle pour changer votre accord."
                    : "Vous donnerez votre accord après la soutenance.");
        }
        String avant = m.getDiffusion() == null ? null : m.getDiffusion().name();
        m.setDiffusion(diffusion);
        m.setAccordLe(LocalDateTime.now());
        memoireRepository.saveAndFlush(m);
        contexte.tracer("ACCORD_DIFFUSION", "Memoire", m.getId(), avant, diffusion.name());
        return mien();
    }

    @Transactional(readOnly = true)
    public AdmissionService.Fichier maVersion(UUID versionId) {
        VersionMemoire v = versionRepository.findById(versionId).orElseThrow(() -> new ResourceNotFoundException("Version", versionId));
        if (miens(justificatifService.etudiantConnecte()).stream().noneMatch(m -> m.getId().equals(v.getMemoireId()))) {
            throw new ResourceNotFoundException("Version", versionId);
        }
        return lire(v);
    }

    private static boolean enAttente(Memoire m) {
        return m.getStatut() == StatutMemoire.PROPOSE || m.getStatut() == StatutMemoire.REFUSE;
    }

    private List<Memoire> miens(Eleve eleve) {
        return memoireRepository.findByInscriptionIdInOrderByProposeLeDesc(inscriptionRepository.findByEleveId(eleve.getId()).stream().map(InscriptionUniversitaire::getId).toList());
    }

    private Memoire aMoi() {
        MemoireDetailDto dossier = mien().dossier();
        if (dossier == null) {
            throw new RegleGestionException("Proposez d'abord un thème.");
        }
        return memoireRepository.verrouiller(dossier.memoire().id()).orElseThrow();
    }

    private Optional<InscriptionUniversitaire> inscriptionOuverte(Eleve eleve) {
        return inscriptionRepository.findByEleveId(eleve.getId()).stream().filter(i -> i.getStatut() == StatutInscription.VALIDEE && anneeService.estOuverte(i.getAnneeId()))
                .max(Comparator.comparing(InscriptionUniversitaire::getNiveau));
    }

    // --- Suivi ---

    /** Un enseignant voit les siens, toutes années réunies ; les services, ceux de l'année choisie. */
    @Transactional(readOnly = true)
    public List<MemoireDto> lister(UUID anneeId) {
        if (referentielNotes.estEnseignant()) {
            return vue.presenter(vue.deLEnseignant());
        }
        if (anneeId == null) {
            throw new RegleGestionException("Choisissez une année.");
        }
        return vue.presenter(contexte.perimetre().parInscription(memoireRepository.parAnnee(anneeService.annee(anneeId).getId()), Memoire::getInscriptionId));
    }

    @Transactional(readOnly = true)
    public MemoireDetailDto detail(UUID id) {
        return vue.detail(vue.accessible(id, false), true);
    }

    @Transactional(readOnly = true)
    public ChoixMemoireDto choix(UUID id) {
        InscriptionUniversitaire i = inscriptionRepository.findById(vue.accessible(id, false).getInscriptionId()).orElseThrow();
        ReglageStage r = reglageService.reglage();
        List<Ec> cours = cours(i);
        UUID propose = cours.stream().filter(e -> COURS_DE_MEMOIRE.matcher(ThemeProche.sansAccents(e.getIntitule())).find()).reduce((a, b) -> b).map(Ec::getId).orElse(null);
        return new ChoixMemoireDto(cours.stream().map(e -> new CoursMemoireDto(e.getId(), e.getCode() + " " + e.getIntitule(), e.getId().equals(propose))).toList(),
                stageService.encadreurs(i.getAnneeId()), r.getPlafond(), salleRepository.findByEtablissementId(TenantContext.get()).stream().sorted(Comparator.comparing(Salle::getNom))
                .map(s -> new SalleSoutenanceDto(s.getId(), s.getNom())).toList(), r.getJuryMinimum());
    }

    /** Cours de l'année d'études, dans l'ordre des semestres. */
    private List<Ec> cours(InscriptionUniversitaire i) {
        Map<UUID, Ue> ues = ueRepository.findByMaquetteIdOrderBySemestreAscCodeAsc(i.getMaquetteId()).stream().filter(ue -> (ue.getSemestre() + 1) / 2 == i.getNiveau())
                .collect(Collectors.toMap(Ue::getId, Function.identity()));
        return ecRepository.findByMaquetteIdOrderByCodeAsc(i.getMaquetteId()).stream().filter(e -> ues.containsKey(e.getUeId()))
                .sorted(Comparator.comparing(e -> ues.get(e.getUeId()).getSemestre())).toList();
    }

    /** Valide ou refuse un thème ; un thème validé peut ensuite changer de directeur ou de cours (EF-STG-02 et 03). */
    public MemoireDetailDto decider(UUID id, DecisionThemeDto dto) {
        Memoire m = vue.accessible(id, true);
        if (m.getStatut() != StatutMemoire.PROPOSE && !(m.getStatut() == StatutMemoire.VALIDE && dto.accepte())) {
            throw new RegleGestionException(m.getStatut() == StatutMemoire.AUTORISE ? "La soutenance est autorisée : retirez d'abord cette autorisation." : "Ce thème est déjà décidé.");
        }
        InscriptionUniversitaire i = inscriptionRepository.findById(m.getInscriptionId()).orElseThrow();
        anneeService.nonCloturee(i.getAnneeId());
        String motif = AdmissionService.vide(dto.motif());
        String avant = m.getStatut() + (m.getDirecteurId() == null ? "" : ", directeur " + nommer(m.getDirecteurId()));
        boolean nouveau = m.getStatut() == StatutMemoire.PROPOSE;
        if (!dto.accepte()) {
            if (motif == null) {
                throw new RegleGestionException("Indiquez pourquoi le thème est refusé : l'étudiant pourra le corriger.");
            }
            m.setStatut(StatutMemoire.REFUSE);
        } else {
            affecter(m, i, dto);
            m.setStatut(StatutMemoire.VALIDE);
        }
        if (nouveau) {
            m.setDecisionMotif(motif);
            m.setDecideLe(LocalDateTime.now());
            m.setDecideParId(contexte.utilisateurId());
        }
        memoireRepository.saveAndFlush(m);
        contexte.tracer(dto.accepte() ? "VALIDATION_THEME" : "REFUS_THEME", "Memoire", id, avant,
                m.getStatut() + (m.getDirecteurId() == null ? "" : ", directeur " + nommer(m.getDirecteurId())) + (motif == null ? "" : " ; " + motif));
        informer(m, !dto.accepte() ? "Thème refusé" : nouveau ? "Thème validé" : "Encadrement modifié", !dto.accepte() ? "Motif : " + motif + " Corrigez votre proposition."
                : "Votre directeur est " + nommer(m.getDirecteurId()) + "." + (motif == null ? "" : " " + motif));
        return vue.detail(m, true);
    }

    private void affecter(Memoire m, InscriptionUniversitaire i, DecisionThemeDto dto) {
        if (dto.ecId() == null || cours(i).stream().noneMatch(e -> e.getId().equals(dto.ecId()))) {
            throw new RegleGestionException("Choisissez le cours qui recevra la note de la soutenance.");
        }
        if (dto.directeurId() == null) {
            throw new RegleGestionException("Choisissez le directeur.");
        }
        if (m.getStatut() == StatutMemoire.PROPOSE && !dto.confirme()) {
            List<ThemeProcheDto> proches = vue.proches(m.getTheme(), i.getEleveId(), true);
            if (!proches.isEmpty()) {
                ThemeProcheDto p = proches.get(0);
                throw new RegleGestionException("Ce thème ressemble à « " + p.theme() + " » (" + p.etudiant() + ", " + p.annee() + "). Confirmez pour l'accepter quand même.");
            }
        }
        if (!dto.directeurId().equals(m.getDirecteurId())) {
            Enseignant directeur = referentiel.enseignantActif(dto.directeurId());
            // Deux validations en même temps ne dépassent pas le plafond.
            contexte.verrouiller("encadrement" + directeur.getId());
            int plafond = reglageService.reglage().getPlafond();
            long encadres = memoireRepository.encadres(i.getAnneeId(), StatutMemoire.REFUSE).stream().filter(x -> x.getDirecteurId().equals(directeur.getId())).count();
            if (encadres >= plafond) {
                throw new RegleGestionException(ReferentielPlanning.nom(directeur) + " encadre déjà " + encadres + " étudiants cette année, le maximum est de " + plafond + ".");
            }
            m.setDirecteurId(directeur.getId());
            m.setAvisFavorable(null);
            m.setAvisCommentaire(null);
            m.setAvisVersion(null);
            m.setAvisLe(null);
            prevenirDirecteur(m, "Mémoire à diriger", VueMemoire.nom(etudiant(m)) + " : « " + m.getTheme() + " ».");
        }
        m.setEcId(dto.ecId());
    }

    // --- Encadrement ---

    public MemoireDetailDto noterRendezVous(UUID id, RendezVousSaisieDto dto) {
        Memoire m = encadre(id);
        if (dto.jour().isAfter(LocalDate.now())) {
            throw new RegleGestionException("Notez un rendez-vous une fois qu'il a eu lieu.");
        }
        if (dto.prochain() != null && !dto.prochain().isAfter(dto.jour())) {
            throw new RegleGestionException("Le prochain rendez-vous vient après celui-ci.");
        }
        rendezVousRepository.saveAndFlush(RendezVousMemoire.builder().memoireId(id).jour(dto.jour()).compteRendu(dto.compteRendu().trim()).prochain(dto.prochain())
                .noteLe(LocalDateTime.now()).noteParId(contexte.utilisateurId()).build());
        informer(m, "Rendez-vous d'encadrement", "Le compte rendu du " + dto.jour().format(ControlePlanning.DATE) + " est dans votre espace."
                + (dto.prochain() == null ? "" : " Prochain rendez-vous le " + dto.prochain().format(ControlePlanning.DATE) + "."));
        return vue.detail(m, true);
    }

    /** L'avis porte sur la dernière version : une nouvelle version en demande un nouveau. */
    public MemoireDetailDto donnerAvis(UUID id, AvisMemoireSaisieDto dto) {
        Memoire m = encadre(id);
        if (m.getStatut() != StatutMemoire.VALIDE) {
            throw new RegleGestionException("La soutenance est déjà autorisée.");
        }
        int version = versionRepository.findByMemoireIdOrderByNumeroDesc(id).stream().mapToInt(VersionMemoire::getNumero).findFirst()
                .orElseThrow(() -> new RegleGestionException("L'étudiant n'a pas encore déposé son manuscrit."));
        String commentaire = AdmissionService.vide(dto.commentaire());
        if (!dto.favorable() && commentaire == null) {
            throw new RegleGestionException("Dites à l'étudiant ce qu'il doit reprendre.");
        }
        m.setAvisFavorable(dto.favorable());
        m.setAvisCommentaire(commentaire);
        m.setAvisVersion(version);
        m.setAvisLe(LocalDateTime.now());
        memoireRepository.saveAndFlush(m);
        contexte.tracer("AVIS_MEMOIRE", "Memoire", id, null, (dto.favorable() ? "Favorable" : "Défavorable") + " sur la version " + version + (commentaire == null ? "" : " ; " + commentaire));
        informer(m, dto.favorable() ? "Avis favorable de votre directeur" : "Manuscrit à reprendre", "Version " + version + (commentaire == null ? "." : " : " + commentaire));
        if (dto.favorable()) {
            alerte.prevenir(Role.RESPONSABLE_PEDAGOGIQUE, "Soutenance à autoriser", VueMemoire.nom(etudiant(m)) + " a l'avis favorable de son directeur.", LIEN + "/" + id);
        }
        return vue.detail(m, true);
    }

    private Memoire encadre(UUID id) {
        Memoire m = vue.accessible(id, true);
        if (!vue.droits(m).encadrer()) {
            throw new RegleGestionException(enAttente(m) ? "Le thème n'est pas encore validé." : m.getStatut() == StatutMemoire.SOUTENU ? "Ce mémoire est déjà soutenu."
                    : "Seul le directeur du mémoire suit l'étudiant.");
        }
        return m;
    }

    // --- Autorisation de soutenir (EF-STG-06) ---

    public MemoireDetailDto autoriser(UUID id, String derogation) {
        Memoire m = vue.accessible(id, true);
        if (m.getStatut() != StatutMemoire.VALIDE) {
            throw new RegleGestionException(enAttente(m) ? "Le thème n'est pas encore validé." : "La soutenance est déjà autorisée.");
        }
        List<ConditionDto> manquantes = vue.conditions(m).stream().filter(c -> !c.remplie()).toList();
        String motif = AdmissionService.vide(derogation);
        if (!manquantes.isEmpty()) {
            String details = manquantes.stream().map(c -> c.libelle() + " : " + c.detail()).collect(Collectors.joining(" "));
            if (motif == null) {
                throw new RegleGestionException("La soutenance ne peut pas être autorisée. " + details);
            }
            if (versionRepository.findByMemoireIdOrderByNumeroDesc(id).isEmpty()) {
                throw new RegleGestionException("Sans manuscrit, il n'y a rien à soutenir.");
            }
            contexte.exigerDirection("Autoriser une soutenance par dérogation");
        }
        m.setStatut(StatutMemoire.AUTORISE);
        m.setAutoriseLe(LocalDateTime.now());
        m.setAutoriseParId(contexte.utilisateurId());
        m.setDerogation(manquantes.isEmpty() ? null : motif);
        memoireRepository.saveAndFlush(m);
        contexte.tracer("AUTORISATION_SOUTENANCE", "Memoire", id, null, manquantes.isEmpty() ? "Conditions remplies" : "Dérogation : " + motif + " ; "
                + manquantes.stream().map(ConditionDto::libelle).collect(Collectors.joining(", ")));
        informer(m, "Soutenance autorisée", "Vous recevrez la date, la salle et le jury.");
        alerte.prevenir(Role.SECRETARIAT, "Soutenance à planifier", VueMemoire.nom(etudiant(m)) + " est autorisé(e) à soutenir.", LIEN + "/" + id);
        return vue.detail(m, true);
    }

    // --- Bibliothèque (EF-STG-09) ---

    public MemoireDetailDto transmettre(UUID id) {
        Memoire m = vue.accessible(id, true);
        if (m.getStatut() != StatutMemoire.SOUTENU || m.getTransmisLe() != null) {
            throw new RegleGestionException(m.getTransmisLe() != null ? "Ce mémoire est déjà à la bibliothèque." : "Ce mémoire n'est pas encore soutenu.");
        }
        if (versionRepository.findByMemoireIdOrderByNumeroDesc(id).stream().noneMatch(VersionMemoire::isFinale)) {
            throw new RegleGestionException("L'étudiant n'a pas encore déposé la version finale.");
        }
        if (m.getDiffusion() == null) {
            throw new RegleGestionException("L'étudiant n'a pas encore donné son accord de diffusion.");
        }
        m.setTransmisLe(LocalDateTime.now());
        m.setTransmisParId(contexte.utilisateurId());
        memoireRepository.saveAndFlush(m);
        contexte.tracer("TRANSMISSION_BIBLIOTHEQUE", "Memoire", id, null, m.getDiffusion().name());
        alerte.prevenir(Role.BIBLIOTHECAIRE, "Mémoire à cataloguer", "« " + m.getTheme() + " », de " + VueMemoire.nom(etudiant(m)) + ", attend sa cote.", "/universite/bibliotheque");
        informer(m, "Mémoire remis à la bibliothèque", "« " + m.getTheme() + " » est archivé selon votre accord.");
        return vue.detail(m, true);
    }

    @Transactional(readOnly = true)
    public AdmissionService.Fichier version(UUID id, UUID versionId) {
        return lire(versionRepository.findById(versionId).filter(v -> v.getMemoireId().equals(vue.accessible(id, false).getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Version", versionId)));
    }

    private AdmissionService.Fichier lire(VersionMemoire v) {
        return new AdmissionService.Fichier(v.getNomFichier(), v.getFichier(), storageService.lire(v.getFichier()));
    }

    // --- Messages ---

    Eleve etudiant(Memoire m) {
        return eleveRepository.findById(inscriptionRepository.findById(m.getInscriptionId()).orElseThrow().getEleveId()).orElseThrow();
    }

    void informer(Memoire m, String titre, String message) {
        messagerie.etudiant(etudiant(m), new Messagerie.Avis(TypeMessage.STAGE, TypeNotificationInterne.INFO, titre, message, StageService.LIEN_ETUDIANT));
    }

    private void prevenirDirecteur(Memoire m, String titre, String message) {
        Utilisateur compte = enseignantRepository.findById(m.getDirecteurId()).map(Enseignant::getUtilisateur).orElse(null);
        if (compte != null) {
            alerte.creer(compte, TypeNotificationInterne.INFO, titre, message, LIEN + "/" + m.getId());
        }
    }

    private String nommer(UUID enseignantId) {
        return enseignantRepository.findById(enseignantId).map(ReferentielPlanning::nom).orElse("");
    }
}
