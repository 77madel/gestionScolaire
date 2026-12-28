package com.gestionscolaire.universite.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.DecisionJury;
import com.gestionscolaire.universite.model.DocumentOfficiel;
import com.gestionscolaire.universite.model.Droit;
import com.gestionscolaire.universite.model.EtatDocument;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.Jury;
import com.gestionscolaire.universite.model.JuryDecision;
import com.gestionscolaire.universite.model.JuryMembre;
import com.gestionscolaire.universite.model.JuryPoint;
import com.gestionscolaire.universite.model.LigneProcesVerbal;
import com.gestionscolaire.universite.model.Maquette;
import com.gestionscolaire.universite.model.PartGarant;
import com.gestionscolaire.universite.model.ProcesVerbal;
import com.gestionscolaire.universite.model.ReglesEvaluation;
import com.gestionscolaire.universite.model.StatutControle;
import com.gestionscolaire.universite.model.StatutCorrection;
import com.gestionscolaire.universite.model.StatutJury;
import com.gestionscolaire.universite.model.TypeMessage;
import com.gestionscolaire.universite.repository.CorrectionNoteRepository;
import com.gestionscolaire.universite.repository.DocumentOfficielRepository;
import com.gestionscolaire.universite.repository.JuryDecisionRepository;
import com.gestionscolaire.universite.repository.JuryMembreRepository;
import com.gestionscolaire.universite.repository.JuryPointRepository;
import com.gestionscolaire.universite.repository.JuryRepository;
import com.gestionscolaire.universite.repository.LigneProcesVerbalRepository;
import com.gestionscolaire.universite.repository.MaquetteRepository;
import com.gestionscolaire.universite.repository.ProcesVerbalRepository;
import com.gestionscolaire.universite.repository.UeRepository;
import com.gestionscolaire.universite.service.EvaluationUniversitaireService.Situation;
import com.gestionscolaire.universite.service.ReferentielNotes.Cours;
import com.gestionscolaire.universite.service.ResultatNotes.Dossier;
import com.gestionscolaire.universite.web.EvaluationDtos.ReglesEvaluationDto;
import com.gestionscolaire.universite.web.EvaluationDtos.ResultatDto;
import com.gestionscolaire.universite.web.EvaluationDtos.ResultatUeDto;
import com.gestionscolaire.universite.web.JuryDtos.CompteDto;
import com.gestionscolaire.universite.web.JuryDtos.DecisionSaisieDto;
import com.gestionscolaire.universite.web.JuryDtos.DeliberationDto;
import com.gestionscolaire.universite.web.JuryDtos.EffetDto;
import com.gestionscolaire.universite.web.JuryDtos.EntetePvDto;
import com.gestionscolaire.universite.web.JuryDtos.EtudiantJuryDto;
import com.gestionscolaire.universite.web.JuryDtos.JuryDto;
import com.gestionscolaire.universite.web.JuryDtos.JurySaisieDto;
import com.gestionscolaire.universite.web.JuryDtos.JurysDto;
import com.gestionscolaire.universite.web.JuryDtos.LignePvDto;
import com.gestionscolaire.universite.web.JuryDtos.MonResultatDto;
import com.gestionscolaire.universite.web.JuryDtos.PointsDto;
import com.gestionscolaire.universite.web.JuryDtos.PointsSaisieDto;
import com.gestionscolaire.universite.web.JuryDtos.PvDto;
import com.gestionscolaire.universite.web.JuryDtos.PvResumeDto;
import com.gestionscolaire.universite.web.JuryDtos.SimulationDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Jurys et délibérations (EF-JUR-01 à 10). L'application calcule et propose ; le jury confirme, ou change avec un motif (PR-17).
 */
@Service
@RequiredArgsConstructor
@Transactional
public class JuryService {

    private static final Set<Role> ROLES_JURY = EnumSet.of(Role.ADMINISTRATEUR, Role.RESPONSABLE_PEDAGOGIQUE, Role.SECRETARIAT, Role.ENSEIGNANT);

    private final JuryRepository juryRepository;
    private final JuryMembreRepository membreRepository;
    private final JuryPointRepository pointRepository;
    private final JuryDecisionRepository decisionRepository;
    private final ProcesVerbalRepository pvRepository;
    private final LigneProcesVerbalRepository ligneRepository;
    private final DocumentOfficielRepository documentRepository;
    private final CorrectionNoteRepository correctionRepository;
    private final MaquetteRepository maquetteRepository;
    private final UeRepository ueRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final EleveRepository eleveRepository;
    private final EvaluationUniversitaireService evaluationService;
    private final ResultatNotes resultats;
    private final UeReconnues ueReconnues;
    private final ReferentielNotes referentielNotes;
    private final AssiduiteService assiduiteService;
    private final AnneeUniversitaireService anneeService;
    private final StructureService structureService;
    private final JustificatifService justificatifService;
    private final PlanningService planningService;
    private final SituationService situationService;
    private final SecurityService securityService;
    private final AlertePresence alerte;
    private final Messagerie messagerie;
    private final AlerteGarants alerteGarants;
    private final ContexteUniversite contexte;
    private final ObjectMapper json;

    // --- Constitution (EF-JUR-01) ---

    @Transactional(readOnly = true)
    public JurysDto semestre(UUID anneeId, UUID formationId, int semestre) {
        List<JuryDto> jurys = Stream.of(1, 2).map(session -> juryRepository.findByAnneeIdAndFormationIdAndSemestreAndSession(anneeId, formationId, semestre, session)
                .orElseGet(() -> Jury.builder().anneeId(anneeId).formationId(formationId).semestre(semestre).session(session).build())).map(j -> presenter(j, true)).toList();
        return new JurysDto(jurys, utilisateurRepository.findByEtablissementIdAndRoleIn(TenantContext.get(), ROLES_JURY).stream().filter(JuryService::peutSieger)
                .map(u -> new CompteDto(u.getId(), nom(u), u.getRole().name())).sorted(Comparator.comparing(CompteDto::nom)).toList());
    }

    /** Jurys où siège la personne connectée. */
    @Transactional(readOnly = true)
    public List<JuryDto> miens() {
        return juryRepository.siegeant(contexte.utilisateurId()).stream().filter(j -> !anneeService.estCloturee(j.getAnneeId())).map(j -> presenter(j, true))
                .sorted(Comparator.comparing(JuryDto::annee).reversed().thenComparing(JuryDto::formation).thenComparing(JuryDto::semestre).thenComparing(JuryDto::session)).toList();
    }

    public JuryDto constituer(JurySaisieDto dto) {
        anneeService.nonCloturee(dto.anneeId());
        if (dto.semestre() > structureService.formation(dto.formationId()).getNombreSemestres()) {
            throw new RegleGestionException("Cette formation n'a pas de semestre " + dto.semestre() + ".");
        }
        contexte.verrouiller("jury");
        Jury jury = juryRepository.findByAnneeIdAndFormationIdAndSemestreAndSession(dto.anneeId(), dto.formationId(), dto.semestre(), dto.session())
                .orElseGet(() -> Jury.builder().anneeId(dto.anneeId()).formationId(dto.formationId()).semestre(dto.semestre()).session(dto.session()).build());
        if (jury.getStatut() != StatutJury.PREPARE) {
            throw new RegleGestionException("La délibération est ouverte ou signée : le jury ne change plus.");
        }
        Set<UUID> membres = new HashSet<>(dto.membreIds());
        if (membres.contains(dto.presidentId()) || membres.size() < dto.membreIds().size()) {
            throw new RegleGestionException("Une personne ne siège qu'une fois dans le jury.");
        }
        Stream.concat(Stream.of(dto.presidentId()), membres.stream()).forEach(id -> utilisateurRepository.findById(id)
                .filter(u -> TenantContext.get().equals(u.getEtablissementId()) && peutSieger(u)).orElseThrow(() -> new ResourceNotFoundException("Compte", id)));
        String avant = jury.getId() == null ? null : decrire(jury);
        jury.setPresidentId(dto.presidentId());
        jury = juryRepository.saveAndFlush(jury);
        UUID juryId = jury.getId();
        List<JuryMembre> actuels = membreRepository.findByJuryId(juryId);
        membreRepository.deleteAllInBatch(actuels.stream().filter(m -> !membres.contains(m.getUtilisateurId())).toList());
        actuels.forEach(m -> membres.remove(m.getUtilisateurId()));
        membreRepository.saveAllAndFlush(membres.stream().map(id -> JuryMembre.builder().juryId(juryId).utilisateurId(id).build()).toList());
        contexte.tracer("CONSTITUTION_JURY", "Jury", juryId, avant, decrire(jury));
        return presenter(jury, true);
    }

    private static boolean peutSieger(Utilisateur u) {
        return Boolean.TRUE.equals(u.getStatutActif()) && ROLES_JURY.contains(u.getRole());
    }

    // --- Ouverture (EF-JUR-02) ---

    public DeliberationDto ouvrir(UUID id) {
        Jury jury = preside(id);
        exiger(jury, StatutJury.PREPARE, "Cette délibération est déjà ouverte ou signée.");
        anneeService.nonCloturee(jury.getAnneeId());
        List<String> manques = manques(jury);
        if (!manques.isEmpty()) {
            throw new RegleGestionException("Le jury ne peut pas s'ouvrir. " + String.join(" ", manques));
        }
        jury.setStatut(StatutJury.OUVERT);
        jury.setOuvertLe(LocalDateTime.now());
        juryRepository.saveAndFlush(jury);
        // Après une suspension, les calculs ont pu changer : seules les décisions qui tiennent encore sont gardées.
        Map<UUID, EtudiantJuryDto> etudiants = etudiants(jury).stream().collect(Collectors.toMap(EtudiantJuryDto::inscriptionId, Function.identity()));
        decisionRepository.deleteAllInBatch(decisionRepository.findByJuryId(id).stream().filter(d -> {
            EtudiantJuryDto e = etudiants.get(d.getInscriptionId());
            return e == null || d.getProposee() != e.proposee() || !e.possibles().contains(d.getDecision());
        }).toList());
        contexte.tracer("OUVERTURE_JURY", "Jury", id, null, decrire(jury));
        return deliberation(jury);
    }

    /** Referme la délibération sans signer, pour corriger une note ou changer le jury. */
    public JuryDto suspendre(UUID id) {
        Jury jury = preside(id);
        exiger(jury, StatutJury.OUVERT, "La délibération n'est pas ouverte.");
        jury.setStatut(StatutJury.PREPARE);
        juryRepository.saveAndFlush(jury);
        contexte.tracer("SUSPENSION_JURY", "Jury", id, null, decrire(jury));
        return presenter(jury, true);
    }

    /** Notes manquantes ou pas verrouillées, corrections en attente (PR-17). */
    private List<String> manques(Jury jury) {
        List<String> manques = new ArrayList<>();
        if (jury.getSession() == 2 && juryRepository.findByAnneeIdAndFormationIdAndSemestreAndSession(jury.getAnneeId(), jury.getFormationId(), jury.getSemestre(), 1)
                .filter(j -> j.getStatut() == StatutJury.SIGNE).isEmpty()) {
            return List.of("Le procès-verbal de la première session n'est pas signé.");
        }
        int juges = 0;
        for (Cours cours : referentielNotes.semestre(jury.getAnneeId(), jury.getFormationId(), jury.getSemestre())) {
            Situation s = evaluationService.situation(cours);
            if (s.etudiants().isEmpty() || jury.getSession() == 2 && resultats.repassage(cours, s.etudiants()).inscriptions().isEmpty()) {
                continue;
            }
            juges++;
            if (referentielNotes.controle(cours, jury.getSession()).getStatut() != StatutControle.VERROUILLE) {
                List<String> raisons = evaluationService.manques(s, jury.getSession());
                manques.add(cours.ec().getIntitule() + " : " + (raisons.isEmpty() ? "les notes sont complètes mais pas verrouillées." : String.join(" ", raisons)));
            }
            long corrections = s.evaluations().stream().flatMap(e -> correctionRepository.findByEvaluationIdOrderByDemandeeLeDesc(e.getId()).stream())
                    .filter(c -> c.getStatut() == StatutCorrection.DEMANDEE).count();
            if (corrections > 0) {
                manques.add(cours.ec().getIntitule() + " : " + (corrections > 1 ? corrections + " corrections de notes attendent une décision." : "une correction de note attend une décision."));
            }
        }
        if (juges == 0) {
            manques.add(jury.getSession() == 1 ? "Aucun étudiant n'est inscrit dans ce semestre." : "Aucun étudiant n'est au rattrapage.");
        }
        if (manques.isEmpty()) {
            // Un étudiant sans groupe n'est dans aucune liste de notes : rien d'autre ne le signale.
            List<String> sansNotes = etudiants(jury).stream().filter(e -> e.proposee() == null).map(e -> e.prenom() + " " + e.nom()).toList();
            if (!sansNotes.isEmpty()) {
                manques.add("Il manque des notes à " + String.join(", ", sansNotes) + " : vérifiez les groupes et les options, ou enregistrez la sortie.");
            }
        }
        return manques;
    }

    // --- Délibération (EF-JUR-03 à 07) ---

    @Transactional(readOnly = true)
    public DeliberationDto deliberation(UUID id) {
        Jury jury = siege(id);
        if (jury.getStatut() == StatutJury.PREPARE) {
            throw new RegleGestionException("La délibération n'est pas ouverte.");
        }
        return deliberation(jury);
    }

    private DeliberationDto deliberation(Jury jury) {
        ReglesEvaluation regles = juges(jury).stream().map(InscriptionUniversitaire::getMaquetteId).findFirst().flatMap(maquetteRepository::findById).map(Maquette::getRegles)
                .orElseGet(ReglesEvaluation::new);
        return new DeliberationDto(presenter(jury, false), ReglesNotes.toDto(regles), etudiants(jury));
    }

    private List<EtudiantJuryDto> etudiants(Jury jury) {
        return etudiants(jury, null);
    }

    /** Étudiants jugés ; un étudiant sorti ou suspendu ne l'est que s'il a toutes ses notes. essai : règles à essayer à la place de celles des maquettes. */
    private List<EtudiantJuryDto> etudiants(Jury jury, ReglesEvaluation essai) {
        List<InscriptionUniversitaire> inscriptions = juges(jury);
        Map<UUID, Eleve> eleves = referentielNotes.eleves(inscriptions);
        Map<UUID, Dossier> dossiers = resultats.dossiers(jury.getAnneeId(), jury.getSemestre(), inscriptions, jury.getId(), essai);
        Map<UUID, List<JuryPoint>> points = pointRepository.findByJuryId(jury.getId()).stream().collect(Collectors.groupingBy(JuryPoint::getInscriptionId));
        Map<UUID, JuryDecision> decisions = decisionRepository.findByJuryId(jury.getId()).stream().collect(Collectors.toMap(JuryDecision::getInscriptionId, Function.identity()));
        Map<UUID, Map<String, Integer>> dettes = dettes(jury, inscriptions);
        Map<UUID, Eleve> presents = situationService.presents(eleves.values());
        return inscriptions.stream().filter(i -> !dossiers.get(i.getId()).ues().isEmpty())
                .filter(i -> presents.containsKey(i.getEleveId()) || ResultatService.toDto(dossiers.get(i.getId()).resultat(jury.getSession()), dossiers.get(i.getId()).regles()).complet()).map(i -> {
            Eleve eleve = eleves.get(i.getEleveId());
            Dossier d = dossiers.get(i.getId());
            ResultatDto r = ResultatService.toDto(d.resultat(jury.getSession()), d.regles());
            int manquants = manquants(r, dettes.getOrDefault(eleve.getId(), Map.of()));
            int detteMax = d.regles().getCreditsDetteMax();
            Set<DecisionJury> possibles = possibles(jury, r, manquants, detteMax);
            JuryDecision decision = decisions.get(i.getId());
            return new EtudiantJuryDto(i.getId(), eleve.getMatricule(), eleve.getNom(), eleve.getPrenom(), i.getNiveau(), r, seuil(r, d.regles()),
                    points.getOrDefault(i.getId(), List.of()).stream().map(this::presenter).sorted(Comparator.comparing(PointsDto::ue)).toList(), manquants, detteMax,
                    possibles.stream().findFirst().orElse(null), List.copyOf(possibles), decision == null ? null : decision.getDecision(), decision == null ? null : decision.getMotif());
        }).sorted(Comparator.comparing(EtudiantJuryDto::nom, String.CASE_INSENSITIVE_ORDER).thenComparing(EtudiantJuryDto::prenom, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(EtudiantJuryDto::matricule)).toList();
    }

    /** Moyenne qu'il faut à une UE pour être acquise : le minimum de la compensation quand la moyenne du semestre la permet. */
    private static BigDecimal seuil(ResultatDto r, ReglesEvaluation regles) {
        boolean compense = regles.isCompensationEntreUe() && regles.getMoyenneUeMinimum() != null && r.moyenne() != null && r.moyenne().compareTo(regles.getSeuilValidation()) >= 0;
        return compense ? regles.getMoyenneUeMinimum() : regles.getSeuilValidation();
    }

    /** Première session : tous les étudiants du semestre. Rattrapage : ceux que le premier jury y a envoyés. */
    private List<InscriptionUniversitaire> juges(Jury jury) {
        List<InscriptionUniversitaire> inscriptions = assiduiteService.inscriptions(jury.getAnneeId(), jury.getFormationId(), jury.getSemestre());
        if (jury.getSession() == 1) {
            return inscriptions;
        }
        Set<UUID> envoyes = juryRepository.findByAnneeIdAndFormationIdAndSemestreAndSession(jury.getAnneeId(), jury.getFormationId(), jury.getSemestre(), 1).stream()
                .flatMap(j -> pvRepository.findByJuryIdOrderByVersionDesc(j.getId()).stream()).filter(ProcesVerbal::isEnVigueur)
                .flatMap(pv -> ligneRepository.findByPvId(pv.getId()).stream()).filter(l -> l.getDecision() == DecisionJury.RATTRAPAGE)
                .map(LigneProcesVerbal::getInscriptionId).collect(Collectors.toSet());
        return inscriptions.stream().filter(i -> envoyes.contains(i.getId())).toList();
    }

    /** Ce que le jury peut décider, la proposition en premier. Vide si des notes manquent. */
    private static Set<DecisionJury> possibles(Jury jury, ResultatDto r, int manquants, int detteMax) {
        Set<DecisionJury> possibles = new LinkedHashSet<>();
        if (!r.complet()) {
            return possibles;
        }
        if (r.creditsAcquis() == r.credits()) {
            possibles.add(DecisionJury.VALIDE);
        } else {
            if (jury.getSession() == 1) {
                possibles.add(DecisionJury.RATTRAPAGE);
            }
            if (manquants <= detteMax) {
                possibles.add(DecisionJury.DETTE);
            }
        }
        possibles.add(DecisionJury.AJOURNE);
        possibles.add(DecisionJury.EXCLUSION);
        return possibles;
    }

    /** UE d'autres semestres de la formation, déjà jugées et jamais acquises ni reconnues : crédits par code, pour chaque étudiant. */
    private Map<UUID, Map<String, Integer>> dettes(Jury jury, List<InscriptionUniversitaire> inscriptions) {
        Set<UUID> eleveIds = inscriptions.stream().map(InscriptionUniversitaire::getEleveId).collect(Collectors.toSet());
        Map<UUID, Jury> jurys = juryRepository.findByFormationId(jury.getFormationId()).stream()
                .filter(j -> !j.getAnneeId().equals(jury.getAnneeId()) || j.getSemestre() != jury.getSemestre()).collect(Collectors.toMap(Jury::getId, Function.identity()));
        Map<UUID, ProcesVerbal> pvs = jurys.keySet().stream().flatMap(id -> pvRepository.findByJuryIdOrderByVersionDesc(id).stream()).filter(ProcesVerbal::isEnVigueur)
                .collect(Collectors.toMap(ProcesVerbal::getId, Function.identity()));
        Map<UUID, Map<String, Integer>> dettes = new HashMap<>();
        Map<UUID, Set<String>> acquises = new HashMap<>();
        for (LigneProcesVerbal l : eleveIds.isEmpty() || pvs.isEmpty() ? List.<LigneProcesVerbal>of() : ligneRepository.enVigueur(eleveIds)) {
            if (pvs.containsKey(l.getPvId())) {
                for (ResultatUeDto ue : lire(l.getDetail(), LignePvDto.class).resultat().ues()) {
                    if (acquise(ue)) {
                        acquises.computeIfAbsent(l.getEleveId(), x -> new HashSet<>()).add(ue.code());
                    } else {
                        dettes.computeIfAbsent(l.getEleveId(), x -> new HashMap<>()).put(ue.code(), ue.credits());
                    }
                }
            }
        }
        dettes.forEach((eleve, ues) -> ues.keySet().removeAll(acquises.getOrDefault(eleve, Set.of())));
        Map<UUID, Map<String, UeReconnues.UeReconnue>> reconnues = ueReconnues.de(inscriptions);
        for (InscriptionUniversitaire i : inscriptions) {
            if (dettes.containsKey(i.getEleveId()) && reconnues.containsKey(i.getId())) {
                dettes.get(i.getEleveId()).keySet().removeIf(code -> reconnues.get(i.getId()).containsKey(UeReconnues.cle(code)));
            }
        }
        return dettes;
    }

    private static int manquants(ResultatDto r, Map<String, Integer> dettes) {
        Map<String, Integer> manquantes = new HashMap<>(dettes);
        r.ues().forEach(ue -> {
            if (acquise(ue)) {
                manquantes.remove(ue.code());
            } else {
                manquantes.put(ue.code(), ue.credits());
            }
        });
        return manquantes.values().stream().mapToInt(Integer::intValue).sum();
    }

    private static boolean acquise(ResultatUeDto ue) {
        return CalculNotes.EtatUe.valueOf(ue.etat()).acquise();
    }

    /** Ajoute des points à la moyenne d'une UE, ou les retire. La décision de l'étudiant est à reprendre. */
    public EtudiantJuryDto ajouterPoints(UUID id, PointsSaisieDto dto) {
        Jury jury = ouvert(id);
        EtudiantJuryDto avant = etudiant(jury, dto.inscriptionId());
        ResultatUeDto ue = avant.resultat().ues().stream().filter(u -> u.ueId().equals(dto.ueId())).findFirst().orElseThrow(() -> new ResourceNotFoundException("UE", dto.ueId()));
        JuryPoint actuel = pointRepository.findByJuryId(id).stream().filter(p -> p.getInscriptionId().equals(dto.inscriptionId()) && p.getUeId().equals(dto.ueId())).findFirst().orElse(null);
        String motif = AdmissionService.vide(dto.motif());
        String ancien = actuel == null ? null : actuel.getPoints().stripTrailingZeros().toPlainString();
        if (dto.points().signum() == 0) {
            if (actuel != null) {
                pointRepository.delete(actuel);
                pointRepository.flush();
            }
        } else {
            if (motif == null) {
                throw new RegleGestionException("Indiquez pourquoi le jury ajoute ces points : le motif figure au procès-verbal.");
            }
            if (actuel == null && acquise(ue)) {
                throw new RegleGestionException("Cette UE est déjà acquise.");
            }
            if (ue.moyenne() == null) {
                throw new RegleGestionException("Cette UE n'a pas encore de moyenne.");
            }
            JuryPoint point = actuel == null ? JuryPoint.builder().juryId(id).inscriptionId(dto.inscriptionId()).ueId(dto.ueId()).build() : actuel;
            point.setPoints(dto.points());
            point.setMotif(motif);
            point.setAccordeParId(contexte.utilisateurId());
            point.setAccordeLe(LocalDateTime.now());
            pointRepository.saveAndFlush(point);
        }
        decisionRepository.deleteAllInBatch(decisionRepository.findByJuryId(id).stream().filter(d -> d.getInscriptionId().equals(dto.inscriptionId())).toList());
        contexte.tracer("POINTS_DE_JURY", "Jury", id, ancien, avant.matricule() + " " + ue.code() + " +" + dto.points().toPlainString() + (motif == null ? "" : " ; " + motif));
        return etudiant(jury, dto.inscriptionId());
    }

    /** Confirme la proposition, ou décide autre chose avec un motif. */
    public EtudiantJuryDto decider(UUID id, DecisionSaisieDto dto) {
        Jury jury = ouvert(id);
        EtudiantJuryDto e = etudiant(jury, dto.inscriptionId());
        if (!e.possibles().contains(dto.decision())) {
            throw new RegleGestionException(switch (dto.decision()) {
                case VALIDE -> "Il manque des crédits à cet étudiant : ajoutez d'abord des points de jury.";
                case DETTE -> "Il lui manque " + e.manquants() + " crédits, et la formation en accepte " + e.detteMax() + " au plus.";
                default -> "Cette décision n'est pas possible pour cet étudiant.";
            });
        }
        String motif = dto.decision() == e.proposee() ? null : AdmissionService.vide(dto.motif());
        if (dto.decision() != e.proposee() && motif == null) {
            throw new RegleGestionException("Indiquez pourquoi le jury s'écarte de la proposition.");
        }
        JuryDecision decision = decisionRepository.findByJuryId(id).stream().filter(d -> d.getInscriptionId().equals(dto.inscriptionId())).findFirst()
                .orElseGet(() -> JuryDecision.builder().juryId(id).inscriptionId(dto.inscriptionId()).build());
        String avant = decision.getDecision() == null ? null : e.matricule() + " " + decision.getDecision();
        decisionRepository.saveAndFlush(remplir(decision, e.proposee(), dto.decision(), motif));
        contexte.tracer("DECISION_JURY", "Jury", id, avant, e.matricule() + " " + dto.decision() + (motif == null ? "" : " ; " + motif));
        return etudiant(jury, dto.inscriptionId());
    }

    /** Confirme la proposition pour tous ceux qui n'ont pas encore de décision. */
    public DeliberationDto confirmer(UUID id) {
        Jury jury = ouvert(id);
        List<EtudiantJuryDto> restants = etudiants(jury).stream().filter(e -> e.decision() == null && e.proposee() != null).toList();
        decisionRepository.saveAllAndFlush(restants.stream()
                .map(e -> remplir(JuryDecision.builder().juryId(id).inscriptionId(e.inscriptionId()).build(), e.proposee(), e.proposee(), null)).toList());
        contexte.tracer("CONFIRMATION_DECISIONS_JURY", "Jury", id, null, restants.stream().map(e -> e.matricule() + " " + e.proposee()).collect(Collectors.joining(", ")));
        return deliberation(jury);
    }

    private JuryDecision remplir(JuryDecision d, DecisionJury proposee, DecisionJury decision, String motif) {
        d.setProposee(proposee);
        d.setDecision(decision);
        d.setMotif(motif);
        d.setDecideeParId(contexte.utilisateurId());
        d.setDecideeLe(LocalDateTime.now());
        return d;
    }

    /** Ce que donneraient d'autres règles, sans rien enregistrer (EF-JUR-07). */
    @Transactional(readOnly = true)
    public SimulationDto simuler(UUID id, ReglesEvaluationDto dto) {
        Jury jury = siege(id);
        exiger(jury, StatutJury.OUVERT, "La délibération n'est pas ouverte.");
        Map<UUID, EtudiantJuryDto> apres = etudiants(jury, ReglesNotes.verifiees(dto)).stream().collect(Collectors.toMap(EtudiantJuryDto::inscriptionId, Function.identity()));
        List<EtudiantJuryDto> avant = etudiants(jury);
        return new SimulationDto(avant.size(), avant.stream().map(e -> {
            EtudiantJuryDto a = apres.get(e.inscriptionId());
            return new EffetDto(e.inscriptionId(), e.nom() + " " + e.prenom(), e.resultat().moyenne(), a.resultat().moyenne(), e.resultat().creditsAcquis(), a.resultat().creditsAcquis(),
                    e.proposee(), a.proposee());
        }).filter(e -> e.avant() != e.apres() || e.creditsAvant() != e.creditsApres() || !Objects.equals(e.moyenneAvant(), e.moyenneApres())).toList());
    }

    private EtudiantJuryDto etudiant(Jury jury, UUID inscriptionId) {
        return etudiants(jury).stream().filter(e -> e.inscriptionId().equals(inscriptionId)).findFirst().orElseThrow(() -> new ResourceNotFoundException("Étudiant", inscriptionId));
    }

    // --- Procès-verbal (EF-JUR-08 à 10) ---

    /** Fige les résultats et les décisions sous un numéro. */
    public JuryDto signer(UUID id) {
        Jury jury = preside(id);
        exiger(jury, StatutJury.OUVERT, "La délibération n'est pas ouverte.");
        List<EtudiantJuryDto> etudiants = etudiants(jury);
        List<String> restants = etudiants.stream().filter(e -> e.decision() == null || !e.possibles().contains(e.decision())).map(e -> e.prenom() + " " + e.nom()).toList();
        if (!restants.isEmpty()) {
            throw new RegleGestionException("Il manque une décision pour " + restants.size() + (restants.size() > 1 ? " étudiants : " : " étudiant : ")
                    + String.join(", ", restants.subList(0, Math.min(5, restants.size()))) + (restants.size() > 5 ? "..." : "."));
        }
        Map<UUID, UUID> eleves = juges(jury).stream().collect(Collectors.toMap(InscriptionUniversitaire::getId, InscriptionUniversitaire::getEleveId));
        int version = pvRepository.findByJuryIdOrderByVersionDesc(id).stream().findFirst().map(p -> p.getVersion() + 1).orElse(1);
        ProcesVerbal pv = pvRepository.saveAndFlush(ProcesVerbal.builder().juryId(id).version(version).numero(contexte.numeroSuivant("PV", pvRepository::dernierNumero))
                .entete(ecrire(entete(jury))).motif(jury.getMotifReouverture()).signeLe(LocalDateTime.now()).signeParId(contexte.utilisateurId()).enVigueur(true).build());
        ligneRepository.saveAllAndFlush(etudiants.stream().map(e -> LigneProcesVerbal.builder().pvId(pv.getId()).inscriptionId(e.inscriptionId()).eleveId(eleves.get(e.inscriptionId()))
                .decision(e.decision()).detail(ecrire(new LignePvDto(e.inscriptionId(), e.matricule(), e.nom(), e.prenom(), e.resultat(), e.points(), e.manquants(), e.proposee(),
                        e.decision(), e.motif()))).build()).toList());
        jury.setStatut(StatutJury.SIGNE);
        jury.setMotifReouverture(null);
        juryRepository.saveAndFlush(jury);
        contexte.tracer("SIGNATURE_PV", "Jury", id, null, pv.getNumero() + ", " + decrire(jury));
        alerte.prevenir(Role.ADMINISTRATEUR, "Procès-verbal signé", pv.getNumero() + ", " + nommer(jury) + " : les résultats peuvent être publiés.", "/universite/jurys");
        return presenter(jury, false);
    }

    private EntetePvDto entete(Jury jury) {
        Set<UUID> maquettes = juges(jury).stream().map(InscriptionUniversitaire::getMaquetteId).collect(Collectors.toSet());
        return new EntetePvDto(planningService.etablissement().getNom(), structureService.formation(jury.getFormationId()).getIntitule(), anneeService.annee(jury.getAnneeId()).getLibelle(),
                jury.getSemestre(), jury.getSession(), jury.getOuvertLe(), contexte.nomComplet(jury.getPresidentId()), membres(jury),
                maquetteRepository.findAllById(maquettes).stream().map(m -> m.getPromotion() + " : " + ReglesNotes.decrire(m.getRegles()) + ".").sorted().toList());
    }

    /** Montre les résultats aux étudiants, tout de suite ou à la date choisie (EF-JUR-09). */
    public JuryDto publier(UUID id, LocalDateTime le) {
        Jury jury = jury(id);
        contexte.verrouiller("jury" + id);
        ProcesVerbal pv = pvEnVigueur(id);
        if (pv.estPublie()) {
            throw new RegleGestionException("Ces résultats sont déjà publiés.");
        }
        LocalDateTime maintenant = LocalDateTime.now();
        if (le != null && le.isAfter(maintenant.plusYears(1))) {
            throw new RegleGestionException("Choisissez une date dans l'année qui vient.");
        }
        pv.setPublicationLe(le == null || le.isBefore(maintenant) ? maintenant : le);
        pvRepository.saveAndFlush(pv);
        contexte.tracer("PUBLICATION_RESULTATS", "Jury", id, null, pv.getNumero() + ", le " + pv.getPublicationLe().format(ControlePlanning.DATE) + " à "
                + pv.getPublicationLe().format(ControlePlanning.HEURE));
        if (pv.estPublie()) {
            annoncer(pv);
        }
        return presenter(jury, false);
    }

    /** Prévient les étudiants d'un PV dont la date de publication est passée. */
    void annoncer(UUID pvId) {
        annoncer(pvRepository.findById(pvId).orElseThrow());
    }

    private void annoncer(ProcesVerbal pv) {
        if (pv.isPrevenus() || !pv.estPublie()) {
            return;
        }
        Jury jury = juryRepository.findById(pv.getJuryId()).orElseThrow();
        List<Eleve> eleves = eleveRepository.findAllById(ligneRepository.findByPvId(pv.getId()).stream().map(LigneProcesVerbal::getEleveId).toList());
        messagerie.etudiants(eleves, new Messagerie.Avis(TypeMessage.RESULTATS,
                TypeNotificationInterne.NOTE, "Résultats publiés", majuscule(nommer(jury)) + " : tes résultats sont disponibles.", "/espace-eleve/bulletins"));
        alerteGarants.prevenir(eleves, PartGarant.RESULTATS, TypeNotificationInterne.NOTE, "Résultats publiés",
                e -> "Les résultats de " + AlerteGarants.nom(e) + " sont publiés : " + nommer(jury) + ".");
        pv.setPrevenus(true);
        pvRepository.saveAndFlush(pv);
    }

    /** Décision motivée de la direction. Le PV signé reste consultable ; le prochain le remplacera (EF-JUR-10). */
    public JuryDto rouvrir(UUID id, String motif) {
        Jury jury = jury(id);
        contexte.exiger(Droit.JURYS_ROUVRIR, "Rouvrir une délibération");
        contexte.verrouiller("jury" + id);
        exiger(jury, StatutJury.SIGNE, "Le procès-verbal n'est pas signé.");
        anneeService.nonCloturee(jury.getAnneeId());
        if (jury.getSession() == 1) {
            juryRepository.findByAnneeIdAndFormationIdAndSemestreAndSession(jury.getAnneeId(), jury.getFormationId(), jury.getSemestre(), 2)
                    .filter(j -> j.getStatut() != StatutJury.PREPARE).ifPresent(j -> {
                        throw new RegleGestionException("Le jury de rattrapage s'appuie sur ce procès-verbal : "
                                + (j.getStatut() == StatutJury.OUVERT ? "il doit d'abord suspendre sa délibération." : "rouvrez d'abord sa délibération."));
                    });
        }
        ProcesVerbal pv = pvEnVigueur(id);
        List<String> delivres = documentRepository.findByEleveIdInAndEtat(ligneRepository.findByPvId(pv.getId()).stream().map(LigneProcesVerbal::getEleveId).toList(), EtatDocument.VALIDE).stream()
                .filter(d -> d.getFormationId().equals(jury.getFormationId())).map(DocumentOfficiel::getNumero).sorted().toList();
        if (!delivres.isEmpty()) {
            throw new RegleGestionException("Des diplômes ou des attestations s'appuient sur ce procès-verbal : annulez d'abord " + String.join(", ", delivres.subList(0, Math.min(5, delivres.size())))
                    + (delivres.size() > 5 ? "..." : "."));
        }
        pv.setEnVigueur(false);
        pvRepository.saveAndFlush(pv);
        jury.setStatut(StatutJury.PREPARE);
        jury.setMotifReouverture(motif.trim());
        juryRepository.saveAndFlush(jury);
        contexte.tracer("REOUVERTURE_JURY", "Jury", id, pv.getNumero(), motif.trim());
        Stream.concat(Stream.of(jury.getPresidentId()), membreRepository.findByJuryId(id).stream().map(JuryMembre::getUtilisateurId)).map(utilisateurRepository::findById)
                .flatMap(Optional::stream).forEach(u -> alerte.creer(u, TypeNotificationInterne.INFO, "Délibération rouverte",
                        majuscule(nommer(jury)) + " : " + motif.trim(), "/universite/jurys"));
        return presenter(jury, true);
    }

    /** Un PV, même remplacé, pour le jury et l'administration. */
    @Transactional(readOnly = true)
    public PvDto pv(UUID pvId) {
        ProcesVerbal pv = pvRepository.findById(pvId).orElseThrow(() -> new ResourceNotFoundException("Procès-verbal", pvId));
        securityService.verifierMemeEtablissement(pv.getEtablissementId());
        if (referentielNotes.estEnseignant()) {
            siege(pv.getJuryId());
        }
        return new PvDto(presenter(pv), lire(pv.getEntete(), EntetePvDto.class), lignes(pvId));
    }

    @Transactional(readOnly = true)
    public PlanningService.Document pvPdf(UUID pvId) {
        return DocumentJury.pv(pv(pvId));
    }

    List<LignePvDto> lignes(UUID pvId) {
        return ligneRepository.findByPvId(pvId).stream().map(l -> lire(l.getDetail(), LignePvDto.class))
                .sorted(Comparator.comparing(LignePvDto::nom, String.CASE_INSENSITIVE_ORDER).thenComparing(LignePvDto::prenom, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(LignePvDto::matricule)).toList();
    }

    /** Résultats publiés de l'étudiant connecté, du plus récent au plus ancien. */
    @Transactional(readOnly = true)
    public List<MonResultatDto> mesResultats() {
        return resultatsPublies(justificatifService.etudiantConnecte().getId());
    }

    List<MonResultatDto> resultatsPublies(UUID eleveId) {
        List<MonResultatDto> miens = new ArrayList<>();
        for (LigneProcesVerbal l : ligneRepository.enVigueur(List.of(eleveId))) {
            ProcesVerbal pv = pvRepository.findById(l.getPvId()).orElseThrow();
            if (pv.estPublie()) {
                EntetePvDto entete = lire(pv.getEntete(), EntetePvDto.class);
                miens.add(new MonResultatDto(entete.annee(), entete.formation(), entete.semestre(), entete.session(), lire(l.getDetail(), LignePvDto.class).resultat(), l.getDecision()));
            }
        }
        return miens.stream().sorted(Comparator.comparing(MonResultatDto::annee).thenComparing(MonResultatDto::semestre).thenComparing(MonResultatDto::session).reversed()).toList();
    }

    // --- Outils ---

    Jury jury(UUID id) {
        Jury jury = juryRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Jury", id));
        securityService.verifierMemeEtablissement(jury.getEtablissementId());
        return jury;
    }

    /** Seuls les membres désignés accèdent à la délibération. */
    private Jury siege(UUID id) {
        Jury jury = jury(id);
        if (!siege(jury)) {
            throw new RegleGestionException("Seuls les membres du jury accèdent à cette délibération.");
        }
        return jury;
    }

    private boolean siege(Jury jury) {
        UUID moi = contexte.utilisateurId();
        return jury.getId() != null && (jury.getPresidentId().equals(moi) || membreRepository.findByJuryId(jury.getId()).stream().anyMatch(m -> m.getUtilisateurId().equals(moi)));
    }

    private Jury preside(UUID id) {
        contexte.verrouiller("jury" + id);
        Jury jury = siege(id);
        if (!jury.getPresidentId().equals(contexte.utilisateurId())) {
            throw new RegleGestionException("C'est au président du jury de le faire.");
        }
        return jury;
    }

    private Jury ouvert(UUID id) {
        contexte.verrouiller("jury" + id);
        Jury jury = siege(id);
        exiger(jury, StatutJury.OUVERT, "La délibération n'est pas ouverte.");
        return jury;
    }

    private static void exiger(Jury jury, StatutJury statut, String sinon) {
        if (jury.getStatut() != statut) {
            throw new RegleGestionException(sinon);
        }
    }

    private ProcesVerbal pvEnVigueur(UUID juryId) {
        return pvRepository.findByJuryIdOrderByVersionDesc(juryId).stream().filter(ProcesVerbal::isEnVigueur).findFirst()
                .orElseThrow(() -> new RegleGestionException("Le procès-verbal n'est pas signé."));
    }

    private JuryDto presenter(Jury j, boolean avecManques) {
        boolean constitue = j.getId() != null;
        List<UUID> membres = constitue ? membreRepository.findByJuryId(j.getId()).stream().map(JuryMembre::getUtilisateurId).toList() : List.of();
        return new JuryDto(j.getId(), j.getAnneeId(), j.getFormationId(), anneeService.annee(j.getAnneeId()).getLibelle(), structureService.formation(j.getFormationId()).getIntitule(),
                j.getSemestre(), j.getSession(), j.getStatut(), j.getPresidentId(), contexte.nomComplet(j.getPresidentId()), membres, membres(j), siege(j),
                constitue && j.getPresidentId().equals(contexte.utilisateurId()), j.getMotifReouverture(),
                avecManques && j.getStatut() == StatutJury.PREPARE ? manques(j) : List.of(),
                constitue ? pvRepository.findByJuryIdOrderByVersionDesc(j.getId()).stream().map(this::presenter).toList() : List.of());
    }

    private List<String> membres(Jury j) {
        return j.getId() == null ? List.of() : membreRepository.findByJuryId(j.getId()).stream().map(m -> contexte.nomComplet(m.getUtilisateurId())).sorted().toList();
    }

    private PvResumeDto presenter(ProcesVerbal p) {
        return new PvResumeDto(p.getId(), p.getNumero(), p.getVersion(), p.getSigneLe(), contexte.nomComplet(p.getSigneParId()), p.getMotif(), p.isEnVigueur(), p.getPublicationLe(), p.estPublie());
    }

    private PointsDto presenter(JuryPoint p) {
        return new PointsDto(p.getUeId(), ueRepository.findById(p.getUeId()).orElseThrow().getCode(), p.getPoints(), p.getMotif(), contexte.nomComplet(p.getAccordeParId()));
    }

    private String nommer(Jury j) {
        return structureService.formation(j.getFormationId()).getIntitule() + ", semestre " + j.getSemestre() + ", " + (j.getSession() == 1 ? "première session" : "rattrapage");
    }

    private String decrire(Jury j) {
        return nommer(j) + ", " + anneeService.annee(j.getAnneeId()).getLibelle() + " ; président " + contexte.nomComplet(j.getPresidentId()) + " ; membres " + String.join(", ", membres(j));
    }

    private static String nom(Utilisateur u) {
        return u.getPrenom() + " " + u.getNom();
    }

    private static String majuscule(String texte) {
        return Character.toUpperCase(texte.charAt(0)) + texte.substring(1);
    }

    private String ecrire(Object contenu) {
        try {
            return json.writeValueAsString(contenu);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    <T> T lire(String contenu, Class<T> type) {
        try {
            return json.readValue(contenu, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
