package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Salle;
import com.gestionscolaire.model.enums.StatutCompte;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.SalleRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.AffectationCours;
import com.gestionscolaire.universite.model.Ec;
import com.gestionscolaire.universite.model.Groupe;
import com.gestionscolaire.universite.model.Indisponibilite;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.JourFerie;
import com.gestionscolaire.universite.model.Maquette;
import com.gestionscolaire.universite.model.Seance;
import com.gestionscolaire.universite.model.SeanceGroupe;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.StatutMaquette;
import com.gestionscolaire.universite.model.StatutSeance;
import com.gestionscolaire.universite.model.Ue;
import com.gestionscolaire.universite.repository.AffectationCoursRepository;
import com.gestionscolaire.universite.repository.DossierEnseignantRepository;
import com.gestionscolaire.universite.repository.EcRepository;
import com.gestionscolaire.universite.repository.GroupeRepository;
import com.gestionscolaire.universite.repository.IndisponibiliteRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.JourFerieRepository;
import com.gestionscolaire.universite.repository.MaquetteRepository;
import com.gestionscolaire.universite.repository.SeanceGroupeRepository;
import com.gestionscolaire.universite.repository.SeanceRepository;
import com.gestionscolaire.universite.repository.UeRepository;
import com.gestionscolaire.universite.web.PlanningDtos.AffectationCoursDto;
import com.gestionscolaire.universite.web.PlanningDtos.AffectationCoursSaisieDto;
import com.gestionscolaire.universite.web.PlanningDtos.ChargeEnseignantDto;
import com.gestionscolaire.universite.web.PlanningDtos.EcPlanningDto;
import com.gestionscolaire.universite.web.PlanningDtos.EnseignantPlanningDto;
import com.gestionscolaire.universite.web.PlanningDtos.IndisponibiliteDto;
import com.gestionscolaire.universite.web.PlanningDtos.JourFerieDto;
import com.gestionscolaire.universite.web.PlanningDtos.SallePlanningDto;
import com.gestionscolaire.universite.web.PlanningDtos.SemestrePlanningDto;
import com.gestionscolaire.universite.web.PlanningDtos.VolumeDto;
import com.gestionscolaire.universite.web.ScolariteDto.GroupeDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Affectations des enseignants, volumes horaires, jours fériés et indisponibilités (EF-EDT-04, EF-EDT-07, RG-PLA-03, PR-15). */
@Service
@RequiredArgsConstructor
@Transactional
public class AffectationCoursService {

    private final AffectationCoursRepository affectationRepository;
    private final SeanceRepository seanceRepository;
    private final SeanceGroupeRepository seanceGroupeRepository;
    private final JourFerieRepository jourFerieRepository;
    private final IndisponibiliteRepository indisponibiliteRepository;
    private final EcRepository ecRepository;
    private final UeRepository ueRepository;
    private final MaquetteRepository maquetteRepository;
    private final GroupeRepository groupeRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final EnseignantRepository enseignantRepository;
    private final SalleRepository salleRepository;
    private final GroupeService groupeService;
    private final StructureService structureService;
    private final AnneeUniversitaireService anneeService;
    private final ReferentielPlanning referentiel;
    private final ServiceEnseignants service;
    private final ReglageVacationService reglages;
    private final DossierEnseignantRepository dossierRepository;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    @Transactional(readOnly = true)
    public SemestrePlanningDto semestre(UUID anneeId, UUID formationId, int semestre) {
        structureService.formation(formationId);
        List<GroupeDto> groupes = groupeService.lister(anneeId).stream()
                .filter(g -> g.formationId().equals(formationId) && g.semestre() == semestre).toList();
        List<UUID> groupeIds = groupes.stream().map(GroupeDto::id).toList();
        List<AffectationCours> affectations = affectationRepository.findByGroupeIdIn(groupeIds);
        List<SeanceGroupe> liens = seanceGroupeRepository.findByGroupeIdIn(groupeIds);
        Map<UUID, Seance> seances = seanceRepository.findAllById(liens.stream().map(SeanceGroupe::getSeanceId).distinct().toList()).stream()
                .collect(Collectors.toMap(Seance::getId, Function.identity()));
        Map<UUID, Enseignant> enseignants = enseignantRepository.findByEtablissementId(TenantContext.get()).stream()
                .collect(Collectors.toMap(Enseignant::getId, Function.identity()));
        Set<UUID> utilises = Stream.concat(affectations.stream().map(AffectationCours::getEcId), seances.values().stream().map(Seance::getEcId))
                .collect(Collectors.toSet());
        Map<UUID, Ec> ecs = ecRepository.findAllById(utilises).stream().collect(Collectors.toMap(Ec::getId, Function.identity()));
        List<EcPlanningDto> lignes = ecs(anneeId, formationId, semestre, ecs);
        List<VolumeDto> volumes = lignes.stream().flatMap(ec -> groupes.stream()
                .map(g -> volume(ecs.get(ec.id()), g, liens, seances))).toList();
        return new SemestrePlanningDto(referentiel.periode(anneeId, formationId, semestre), lignes, groupes,
                enseignants.values().stream().filter(e -> e.getStatut() == StatutCompte.ACTIF)
                        .sorted(Comparator.comparing(Enseignant::getNom, String.CASE_INSENSITIVE_ORDER).thenComparing(Enseignant::getPrenom))
                        .map(e -> new EnseignantPlanningDto(e.getId(), ReferentielPlanning.nom(e), e.getMatriculeEnseignant())).toList(),
                salleRepository.findByEtablissementId(TenantContext.get()).stream().sorted(Comparator.comparing(Salle::getNom))
                        .map(s -> new SallePlanningDto(s.getId(), s.getNom(), s.getCapacite())).toList(),
                affectations.stream().map(a -> toDto(a, enseignants.get(a.getEnseignantId()))).toList(), volumes);
    }

    /**
     * EC du semestre : ceux des maquettes suivies par les inscrits du niveau, sinon ceux de la maquette en vigueur,
     * et ceux déjà employés. ecs est complété avec eux.
     */
    private List<EcPlanningDto> ecs(UUID anneeId, UUID formationId, int semestre, Map<UUID, Ec> ecs) {
        Set<UUID> maquettes = inscriptionRepository.findByAnneeIdAndFormationIdAndNiveauAndStatut(
                        anneeId, formationId, (semestre + 1) / 2, StatutInscription.VALIDEE).stream()
                .map(InscriptionUniversitaire::getMaquetteId).collect(Collectors.toSet());
        List<Maquette> versions = maquetteRepository.findByFormationIdOrderByVersionDesc(formationId);
        if (maquettes.isEmpty()) {
            versions.stream().filter(m -> m.getStatut() == StatutMaquette.VALIDEE).findFirst().ifPresent(m -> maquettes.add(m.getId()));
        }
        Set<UUID> employes = new HashSet<>(ecs.keySet());
        List<EcPlanningDto> lignes = new ArrayList<>();
        for (Maquette m : versions) {
            Map<UUID, Ue> ues = ueRepository.findByMaquetteIdOrderBySemestreAscCodeAsc(m.getId()).stream()
                    .filter(ue -> ue.getSemestre() == semestre).collect(Collectors.toMap(Ue::getId, Function.identity()));
            for (Ec ec : ecRepository.findByMaquetteIdOrderByCodeAsc(m.getId())) {
                Ue ue = ues.get(ec.getUeId());
                if (ue != null && (maquettes.contains(m.getId()) || employes.contains(ec.getId()))) {
                    ecs.put(ec.getId(), ec);
                    lignes.add(new EcPlanningDto(ec.getId(), ec.getCode(), ec.getIntitule(), ue.getCode() + " " + ue.getIntitule(),
                            m.getPromotion(), ec.getHeuresCm(), ec.getHeuresTd(), ec.getHeuresTp()));
                }
            }
        }
        return lignes;
    }

    private static VolumeDto volume(Ec ec, GroupeDto groupe, List<SeanceGroupe> liens, Map<UUID, Seance> seances) {
        List<Seance> siennes = liens.stream().filter(l -> l.getGroupeId().equals(groupe.id())).map(l -> seances.get(l.getSeanceId()))
                .filter(s -> s.getEcId().equals(ec.getId()) && s.isOccupe()).toList();
        LocalDateTime maintenant = LocalDateTime.now();
        return new VolumeDto(ec.getId(), groupe.id(), ReferentielPlanning.heuresPrevues(ec, groupe.type()),
                heures(siennes, s -> true), heures(siennes, s -> s.getStatut() == StatutSeance.FAITE),
                heures(siennes, s -> s.getStatut() == StatutSeance.PLANIFIEE && s.isPubliee() && s.getFin().isBefore(maintenant)));
    }

    private static double heures(List<Seance> seances, Predicate<Seance> filtre) {
        return Math.round(seances.stream().filter(filtre).mapToInt(Seance::minutes).sum() / 60d * 100) / 100d;
    }

    // --- Affectations ---

    /** Une affectation déjà faite n'est pas répétée. */
    public void affecter(AffectationCoursSaisieDto dto) {
        contexte.verrouiller("AFFECTATION");
        ChargeEnseignantDto charge = charge(dto);
        boolean depassee = charge.apres() > charge.avant() && charge.maximum() != null && charge.apres() > charge.maximum();
        String derogation = AdmissionService.vide(dto.derogation());
        if (depassee && derogation == null) {
            throw new RegleGestionException("Cette affectation porte le service à " + DocumentVacation.heures(charge.apres()) + ", pour une charge maximale de " + charge.maximum()
                    + " h. Indiquez un motif pour la dépasser.");
        }
        Enseignant enseignant = referentiel.enseignantActif(dto.enseignantId());
        Ec ec = referentiel.ec(dto.ecId());
        List<Groupe> groupes = referentiel.groupes(dto.groupeIds(), ec);
        anneeService.nonCloturee(groupes.get(0).getAnneeId());
        Set<UUID> dejaFaits = affectationRepository.findByEcIdAndGroupeIdIn(ec.getId(), groupes.stream().map(Groupe::getId).toList()).stream()
                .filter(a -> a.getEnseignantId().equals(enseignant.getId())).map(AffectationCours::getGroupeId).collect(Collectors.toSet());
        for (Groupe g : groupes) {
            if (!dejaFaits.contains(g.getId())) {
                AffectationCours a = affectationRepository.save(AffectationCours.builder().enseignantId(enseignant.getId())
                        .ecId(ec.getId()).groupeId(g.getId()).derogation(depassee ? derogation : null).build());
                contexte.tracer("AFFECTATION_ENSEIGNANT", "AffectationCours", a.getId(), null, decrire(enseignant, ec, g) + (depassee ? " ; dépassement : " + derogation : ""));
            }
        }
    }

    /** Charge de l'enseignant s'il prend aussi ces groupes (EF-ENS-03). */
    @Transactional(readOnly = true)
    public ChargeEnseignantDto charge(AffectationCoursSaisieDto dto) {
        Enseignant enseignant = referentiel.enseignantActif(dto.enseignantId());
        Ec ec = referentiel.ec(dto.ecId());
        List<Groupe> groupes = referentiel.groupes(dto.groupeIds(), ec);
        int avant = service.service(service.lignes(groupes.get(0).getAnneeId()).getOrDefault(enseignant.getId(), List.of()), ServiceEnseignants.Ligne::prevues);
        Integer maximum = dossierRepository.findById(enseignant.getId()).map(d -> ReglageVacationService.heuresMax(d, reglages.regles().get(d.getStatut()))).orElse(null);
        return new ChargeEnseignantDto(ServiceEnseignants.heures(avant), ServiceEnseignants.heures(avant + service.ajout(enseignant.getId(), ec, groupes)), maximum);
    }

    public void retirer(UUID id) {
        AffectationCours a = affectationRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Affectation", id));
        securityService.verifierMemeEtablissement(a.getEtablissementId());
        Groupe groupe = groupeRepository.findById(a.getGroupeId()).orElseThrow();
        anneeService.nonCloturee(groupe.getAnneeId());
        List<UUID> seances = seanceGroupeRepository.findByGroupeIdIn(List.of(groupe.getId())).stream().map(SeanceGroupe::getSeanceId).toList();
        long planifiees = seanceRepository.findAllById(seances).stream().filter(s -> s.isOccupe() && s.getEcId().equals(a.getEcId())
                && s.getEnseignantId().equals(a.getEnseignantId())).count();
        if (planifiees > 0) {
            throw new RegleGestionException("Cet enseignant a " + planifiees + " séance(s) avec ce groupe : confiez-les d'abord à un autre enseignant ou retirez-les.");
        }
        affectationRepository.delete(a);
        contexte.tracer("RETRAIT_AFFECTATION_ENSEIGNANT", "AffectationCours", id,
                decrire(enseignantRepository.findById(a.getEnseignantId()).orElseThrow(), referentiel.ec(a.getEcId()), groupe), null);
    }

    // --- Jours fériés et indisponibilités ---

    @Transactional(readOnly = true)
    public List<JourFerieDto> joursFeries() {
        return jourFerieRepository.findByEtablissementIdOrderByDebutAsc(TenantContext.get()).stream()
                .map(j -> new JourFerieDto(j.getId(), j.getLibelle(), j.getDebut(), j.getFin())).toList();
    }

    public JourFerieDto ajouterJourFerie(JourFerieDto dto) {
        verifierPeriode(dto.debut(), dto.fin());
        JourFerie j = jourFerieRepository.save(JourFerie.builder().libelle(dto.libelle().trim()).debut(dto.debut()).fin(dto.fin()).build());
        contexte.tracer("AJOUT_JOUR_FERIE", "JourFerie", j.getId(), null, j.getLibelle() + " du " + j.getDebut() + " au " + j.getFin());
        return new JourFerieDto(j.getId(), j.getLibelle(), j.getDebut(), j.getFin());
    }

    public void supprimerJourFerie(UUID id) {
        JourFerie j = jourFerieRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Jour férié", id));
        securityService.verifierMemeEtablissement(j.getEtablissementId());
        jourFerieRepository.delete(j);
        contexte.tracer("SUPPRESSION_JOUR_FERIE", "JourFerie", id, j.getLibelle() + " du " + j.getDebut() + " au " + j.getFin(), null);
    }

    @Transactional(readOnly = true)
    public List<IndisponibiliteDto> indisponibilites() {
        Map<UUID, String> noms = enseignantRepository.findByEtablissementId(TenantContext.get()).stream()
                .collect(Collectors.toMap(Enseignant::getId, ReferentielPlanning::nom));
        return indisponibiliteRepository.findByEtablissementIdOrderByDebutAsc(TenantContext.get()).stream()
                .map(i -> toDto(i, noms.get(i.getEnseignantId()))).toList();
    }

    public IndisponibiliteDto ajouterIndisponibilite(IndisponibiliteDto dto) {
        Enseignant enseignant = referentiel.enseignantActif(dto.enseignantId());
        verifierPeriode(dto.debut(), dto.fin());
        if ((dto.heureDebut() == null) != (dto.heureFin() == null)) {
            throw new RegleGestionException("Indiquez les deux heures, ou aucune pour toute la journée.");
        }
        if (dto.heureDebut() != null && !dto.heureFin().isAfter(dto.heureDebut())) {
            throw new RegleGestionException("L'heure de fin doit suivre l'heure de début.");
        }
        if (dto.jour() != null && dto.debut().datesUntil(dto.fin().plusDays(1)).limit(7).noneMatch(d -> d.getDayOfWeek().getValue() == dto.jour())) {
            throw new RegleGestionException("Ce jour de la semaine n'existe pas entre ces deux dates.");
        }
        Indisponibilite i = indisponibiliteRepository.save(Indisponibilite.builder().enseignantId(enseignant.getId()).debut(dto.debut())
                .fin(dto.fin()).jour(dto.jour()).heureDebut(dto.heureDebut()).heureFin(dto.heureFin())
                .motif(dto.motif() == null || dto.motif().isBlank() ? null : dto.motif().trim()).build());
        contexte.tracer("AJOUT_INDISPONIBILITE", "Indisponibilite", i.getId(), null,
                ReferentielPlanning.nom(enseignant) + " du " + i.getDebut() + " au " + i.getFin());
        return toDto(i, ReferentielPlanning.nom(enseignant));
    }

    public void supprimerIndisponibilite(UUID id) {
        Indisponibilite i = indisponibiliteRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Indisponibilité", id));
        securityService.verifierMemeEtablissement(i.getEtablissementId());
        indisponibiliteRepository.delete(i);
        contexte.tracer("SUPPRESSION_INDISPONIBILITE", "Indisponibilite", id, "du " + i.getDebut() + " au " + i.getFin(), null);
    }

    private static void verifierPeriode(LocalDate debut, LocalDate fin) {
        if (fin.isBefore(debut) || !fin.isBefore(debut.plusYears(1))) {
            throw new RegleGestionException("La fin doit suivre le début, et la durée ne dépasse pas un an.");
        }
    }

    private static String decrire(Enseignant enseignant, Ec ec, Groupe g) {
        return ReferentielPlanning.nom(enseignant) + " : " + ec.getCode() + ", " + g.getType() + " " + g.getCode();
    }

    private static AffectationCoursDto toDto(AffectationCours a, Enseignant enseignant) {
        return new AffectationCoursDto(a.getId(), a.getEnseignantId(), ReferentielPlanning.nom(enseignant), a.getEcId(), a.getGroupeId());
    }

    private static IndisponibiliteDto toDto(Indisponibilite i, String enseignant) {
        return new IndisponibiliteDto(i.getId(), i.getEnseignantId(), enseignant, i.getDebut(), i.getFin(), i.getJour(),
                i.getHeureDebut(), i.getHeureFin(), i.getMotif());
    }
}
