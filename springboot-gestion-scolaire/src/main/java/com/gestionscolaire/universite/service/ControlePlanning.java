package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Salle;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.SalleRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.Ec;
import com.gestionscolaire.universite.model.ExamenSalle;
import com.gestionscolaire.universite.model.ExamenSurveillant;
import com.gestionscolaire.universite.model.Groupe;
import com.gestionscolaire.universite.model.GroupeMembre;
import com.gestionscolaire.universite.model.Indisponibilite;
import com.gestionscolaire.universite.model.JourFerie;
import com.gestionscolaire.universite.model.MembreSoutenance;
import com.gestionscolaire.universite.model.OrganisationExamen;
import com.gestionscolaire.universite.model.Seance;
import com.gestionscolaire.universite.model.SeanceGroupe;
import com.gestionscolaire.universite.model.Soutenance;
import com.gestionscolaire.universite.repository.EcRepository;
import com.gestionscolaire.universite.repository.ExamenPlaceRepository;
import com.gestionscolaire.universite.repository.ExamenSalleRepository;
import com.gestionscolaire.universite.repository.ExamenSurveillantRepository;
import com.gestionscolaire.universite.repository.GroupeMembreRepository;
import com.gestionscolaire.universite.repository.GroupeRepository;
import com.gestionscolaire.universite.repository.IndisponibiliteRepository;
import com.gestionscolaire.universite.repository.JourFerieRepository;
import com.gestionscolaire.universite.repository.MembreSoutenanceRepository;
import com.gestionscolaire.universite.repository.OrganisationExamenRepository;
import com.gestionscolaire.universite.repository.SeanceGroupeRepository;
import com.gestionscolaire.universite.repository.SeanceRepository;
import com.gestionscolaire.universite.repository.SoutenanceRepository;
import com.gestionscolaire.universite.web.PlanningDtos.PeriodeCoursDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Dit pourquoi une séance ne peut pas être placée (EF-EDT-02 à 04, RG-PLA-01 et 02). La base refuse aussi les chevauchements. */
@Component
@RequiredArgsConstructor
class ControlePlanning {

    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm");

    private final SeanceRepository seanceRepository;
    private final SeanceGroupeRepository seanceGroupeRepository;
    private final GroupeRepository groupeRepository;
    private final GroupeMembreRepository membreRepository;
    private final EcRepository ecRepository;
    private final EnseignantRepository enseignantRepository;
    private final SalleRepository salleRepository;
    private final JourFerieRepository jourFerieRepository;
    private final IndisponibiliteRepository indisponibiliteRepository;
    private final OrganisationExamenRepository examenRepository;
    private final ExamenSalleRepository examenSalleRepository;
    private final ExamenSurveillantRepository surveillantRepository;
    private final ExamenPlaceRepository placeRepository;
    private final SoutenanceRepository soutenanceRepository;
    private final MembreSoutenanceRepository membreSoutenanceRepository;
    private final ReferentielPlanning referentiel;

    /** Ce que des séances ont en commun, avec les contraintes lues une seule fois. */
    record Cible(Ec ec, List<Groupe> groupes, Set<UUID> groupesLies, Enseignant enseignant, Salle salle, PeriodeCoursDto periode,
                 List<JourFerie> joursFeries, List<Indisponibilite> indisponibilites) {
    }

    Cible cible(Ec ec, List<Groupe> groupes, Enseignant enseignant, Salle salle) {
        Groupe premier = groupes.get(0);
        return new Cible(ec, groupes, referentiel.groupesLies(groupes), enseignant, salle,
                referentiel.periode(premier.getAnneeId(), premier.getFormationId(), premier.getSemestre()),
                jourFerieRepository.findByEtablissementIdOrderByDebutAsc(TenantContext.get()),
                indisponibiliteRepository.findByEnseignantIdIn(List.of(enseignant.getId())));
    }

    /** Première raison qui empêche de placer la séance, ou null. seanceId : la séance déplacée, qui ne se gêne pas elle-même. */
    String probleme(Cible cible, LocalDateTime debut, LocalDateTime fin, UUID seanceId) {
        PeriodeCoursDto periode = cible.periode();
        int semestre = cible.groupes().get(0).getSemestre();
        if (periode == null) {
            return "Les dates de cours du semestre " + semestre + " manquent au calendrier de l'année.";
        }
        if (horsPeriode(periode, debut.toLocalDate())) {
            return "Hors des cours du semestre " + semestre + ", qui vont du " + periode.debut().format(DATE) + " au " + periode.fin().format(DATE) + ".";
        }
        String contrainte = contrainte(cible.joursFeries(), cible.indisponibilites(), debut, fin);
        return contrainte != null ? contrainte : conflit(cible, debut, fin, seanceId);
    }

    static boolean horsPeriode(PeriodeCoursDto periode, LocalDate date) {
        return periode == null || date.isBefore(periode.debut()) || date.isAfter(periode.fin());
    }

    static String contrainte(List<JourFerie> joursFeries, List<Indisponibilite> indisponibilites, LocalDateTime debut, LocalDateTime fin) {
        LocalDate date = debut.toLocalDate();
        for (JourFerie j : joursFeries) {
            if (!date.isBefore(j.getDebut()) && !date.isAfter(j.getFin())) {
                return "Jour sans cours : " + j.getLibelle() + ".";
            }
        }
        for (Indisponibilite i : indisponibilites) {
            if (i.touche(debut, fin)) {
                return "L'enseignant est indisponible" + (i.getHeureDebut() == null ? " ce jour-là"
                        : " de " + i.getHeureDebut().format(HEURE) + " à " + i.getHeureFin().format(HEURE))
                        + (i.getMotif() == null ? "." : " (" + i.getMotif() + ").");
            }
        }
        return null;
    }

    private String conflit(Cible cible, LocalDateTime debut, LocalDateTime fin, UUID seanceId) {
        List<Seance> autres = seanceRepository.chevauchant(TenantContext.get(), debut, fin).stream()
                .filter(s -> !s.getId().equals(seanceId)).toList();
        Map<UUID, List<UUID>> groupes = seanceGroupeRepository.findBySeanceIdIn(autres.stream().map(Seance::getId).toList()).stream()
                .collect(Collectors.groupingBy(SeanceGroupe::getSeanceId, Collectors.mapping(SeanceGroupe::getGroupeId, Collectors.toList())));
        for (Seance autre : autres) {
            List<UUID> siens = groupes.getOrDefault(autre.getId(), List.of());
            String occupe = null;
            if (autre.getEnseignantId().equals(cible.enseignant().getId())) {
                occupe = "l'enseignant " + ReferentielPlanning.nom(cible.enseignant());
            } else if (autre.getSalleId().equals(cible.salle().getId())) {
                occupe = "la " + ReferentielPlanning.nommer(cible.salle());
            } else if (siens.stream().anyMatch(cible.groupesLies()::contains)) {
                occupe = cible.groupes().stream().filter(g -> siens.contains(g.getId())).findFirst()
                        .map(g -> "le groupe " + g.getCode()).orElse("des étudiants du groupe " + cible.groupes().get(0).getCode());
            }
            if (occupe != null) {
                return "Conflit : " + occupe + (occupe.startsWith("des") ? " ont" : " a") + " déjà " + decrire(autre, siens) + ".";
            }
        }
        return examen(cible, debut, fin);
    }

    private String examen(Cible cible, LocalDateTime debut, LocalDateTime fin) {
        List<UUID> examens = examenRepository.chevauchant(TenantContext.get(), debut, fin).stream().map(OrganisationExamen::getEvaluationId).toList();
        if (examenSalleRepository.findByEvaluationIdIn(examens).stream().anyMatch(s -> s.getSalleId().equals(cible.salle().getId()))) {
            return "Conflit : un examen occupe la " + ReferentielPlanning.nommer(cible.salle()) + " à cette heure.";
        }
        return surveillantRepository.findByEvaluationIdIn(examens).stream().anyMatch(s -> s.getEnseignantId().equals(cible.enseignant().getId()))
                ? "Conflit : " + ReferentielPlanning.nom(cible.enseignant()) + " surveille un examen à cette heure."
                : soutenance(Map.of(cible.enseignant().getId(), cible.enseignant()), Set.of(cible.salle().getId()), debut, fin, null);
    }

    /** sauf : mémoire dont la soutenance se déplace. */
    private String soutenance(Map<UUID, Enseignant> enseignants, Collection<UUID> salles, LocalDateTime debut, LocalDateTime fin, UUID sauf) {
        List<Soutenance> autres = soutenanceRepository.chevauchant(TenantContext.get(), debut, fin).stream().filter(s -> !s.getMemoireId().equals(sauf)).toList();
        for (Soutenance s : autres) {
            if (salles.contains(s.getSalleId())) {
                return "Conflit : une soutenance occupe la " + salleRepository.findById(s.getSalleId()).map(ReferentielPlanning::nommer).orElse("") + " de " + s.getDebut().format(HEURE)
                        + " à " + s.getFin().format(HEURE) + ".";
            }
        }
        return membreSoutenanceRepository.findByMemoireIdInOrderByPosition(autres.stream().map(Soutenance::getMemoireId).toList()).stream()
                .filter(m -> m.getEnseignantId() != null && enseignants.containsKey(m.getEnseignantId())).findFirst()
                .map(m -> "Conflit : " + ReferentielPlanning.nom(enseignants.get(m.getEnseignantId())) + " est dans un jury de soutenance à cette heure.").orElse(null);
    }

    /** Une soutenance : ni le jury, ni la salle, ni l'étudiant ne sont pris ailleurs (EF-STG-07). */
    void verifierSoutenance(List<Enseignant> jury, Salle salle, UUID inscriptionId, LocalDateTime debut, LocalDateTime fin, UUID memoireId) {
        verifierLibres(jury, Set.of(salle.getId()), debut, fin, memoireId);
        List<UUID> examens = examenRepository.chevauchant(TenantContext.get(), debut, fin).stream().map(OrganisationExamen::getEvaluationId).toList();
        if (examenSalleRepository.findByEvaluationIdIn(examens).stream().anyMatch(s -> s.getSalleId().equals(salle.getId()))) {
            throw new RegleGestionException("Conflit : un examen occupe la " + ReferentielPlanning.nommer(salle) + " à cette heure.");
        }
        Set<UUID> surveillants = surveillantRepository.findByEvaluationIdIn(examens).stream().map(s -> s.getEnseignantId()).collect(Collectors.toSet());
        jury.stream().filter(e -> surveillants.contains(e.getId())).findFirst().ifPresent(e -> {
            throw new RegleGestionException("Conflit : " + ReferentielPlanning.nom(e) + " surveille un examen à cette heure.");
        });
        if (placeRepository.findByEvaluationIdIn(examens).stream().anyMatch(p -> p.getInscriptionId().equals(inscriptionId))) {
            throw new RegleGestionException("Conflit : l'étudiant passe un examen à cette heure.");
        }
    }

    /** Refuse un examen un jour sans cours, avec un surveillant indisponible, ou pendant une séance qui prend la salle ou le surveillant. */
    void verifierLibres(List<Enseignant> surveillants, Collection<UUID> salles, LocalDateTime debut, LocalDateTime fin) {
        verifierLibres(surveillants, salles, debut, fin, null);
    }

    private void verifierLibres(List<Enseignant> surveillants, Collection<UUID> salles, LocalDateTime debut, LocalDateTime fin, UUID memoireId) {
        List<JourFerie> joursFeries = jourFerieRepository.findByEtablissementIdOrderByDebutAsc(TenantContext.get());
        exigerLibre(contrainte(joursFeries, List.of(), debut, fin));
        Map<UUID, Enseignant> parId = surveillants.stream().collect(Collectors.toMap(Enseignant::getId, e -> e));
        for (Indisponibilite i : indisponibiliteRepository.findByEnseignantIdIn(parId.keySet())) {
            if (i.touche(debut, fin)) {
                throw new RegleGestionException(ReferentielPlanning.nom(parId.get(i.getEnseignantId())) + " est indisponible à cette heure" + (i.getMotif() == null ? "." : " (" + i.getMotif() + ")."));
            }
        }
        for (Seance s : seanceRepository.chevauchant(TenantContext.get(), debut, fin)) {
            String occupe = salles.contains(s.getSalleId()) ? "la " + salleRepository.findById(s.getSalleId()).map(ReferentielPlanning::nommer).orElse("")
                    : parId.containsKey(s.getEnseignantId()) ? ReferentielPlanning.nom(parId.get(s.getEnseignantId())) : null;
            if (occupe != null) {
                List<UUID> groupes = seanceGroupeRepository.findBySeanceIdIn(List.of(s.getId())).stream().map(SeanceGroupe::getGroupeId).toList();
                throw new RegleGestionException("Conflit : " + occupe + " a déjà " + decrire(s, groupes) + ".");
            }
        }
        exigerLibre(soutenance(parId, salles, debut, fin, memoireId));
    }

    /** Moment déjà pris : cours, examen ou soutenance. */
    record Creneau(LocalDateTime debut, LocalDateTime fin, Set<UUID> salles, Set<UUID> enseignants, Set<UUID> groupes) {
        boolean chevauche(LocalDateTime autreDebut, LocalDateTime autreFin) {
            return debut.isBefore(autreFin) && fin.isAfter(autreDebut);
        }
    }

    /** Tout ce qui est déjà pris dans l'établissement pendant cette période, lu en une fois. */
    List<Creneau> occupes(LocalDateTime debut, LocalDateTime fin) {
        List<Creneau> occupes = new ArrayList<>();
        List<Seance> seances = seanceRepository.chevauchant(TenantContext.get(), debut, fin);
        Map<UUID, Set<UUID>> groupes = seanceGroupeRepository.findBySeanceIdIn(seances.stream().map(Seance::getId).toList()).stream()
                .collect(Collectors.groupingBy(SeanceGroupe::getSeanceId, Collectors.mapping(SeanceGroupe::getGroupeId, Collectors.toSet())));
        seances.forEach(s -> occupes.add(new Creneau(s.getDebut(), s.getFin(), Set.of(s.getSalleId()), Set.of(s.getEnseignantId()), groupes.getOrDefault(s.getId(), Set.of()))));
        List<OrganisationExamen> examens = examenRepository.chevauchant(TenantContext.get(), debut, fin);
        List<UUID> epreuves = examens.stream().map(OrganisationExamen::getEvaluationId).toList();
        Map<UUID, Set<UUID>> salles = examenSalleRepository.findByEvaluationIdIn(epreuves).stream()
                .collect(Collectors.groupingBy(ExamenSalle::getEvaluationId, Collectors.mapping(ExamenSalle::getSalleId, Collectors.toSet())));
        Map<UUID, Set<UUID>> surveillants = surveillantRepository.findByEvaluationIdIn(epreuves).stream()
                .collect(Collectors.groupingBy(ExamenSurveillant::getEvaluationId, Collectors.mapping(ExamenSurveillant::getEnseignantId, Collectors.toSet())));
        examens.forEach(e -> occupes.add(new Creneau(e.getDebut(), e.getFin(), salles.getOrDefault(e.getEvaluationId(), Set.of()),
                surveillants.getOrDefault(e.getEvaluationId(), Set.of()), Set.of())));
        List<Soutenance> soutenances = soutenanceRepository.chevauchant(TenantContext.get(), debut, fin);
        Map<UUID, Set<UUID>> jurys = membreSoutenanceRepository.findByMemoireIdInOrderByPosition(soutenances.stream().map(Soutenance::getMemoireId).toList()).stream()
                .filter(m -> m.getEnseignantId() != null)
                .collect(Collectors.groupingBy(MembreSoutenance::getMemoireId, Collectors.mapping(MembreSoutenance::getEnseignantId, Collectors.toSet())));
        soutenances.forEach(s -> occupes.add(new Creneau(s.getDebut(), s.getFin(), Set.of(s.getSalleId()), jurys.getOrDefault(s.getMemoireId(), Set.of()), Set.of())));
        return occupes;
    }

    private static void exigerLibre(String probleme) {
        if (probleme != null) {
            throw new RegleGestionException(probleme);
        }
    }

    /** « Algorithmique » (CM1, salle A1, 04/01/2027 de 08:00 à 10:00, Oumar Keita). */
    private String decrire(Seance s, List<UUID> groupeIds) {
        return "« " + ecRepository.findById(s.getEcId()).map(Ec::getIntitule).orElse("") + " » ("
                + ReferentielPlanning.nommer(s.getType(), groupeRepository.findAllById(groupeIds).stream().map(Groupe::getCode).sorted().toList())
                + ", " + salleRepository.findById(s.getSalleId()).map(ReferentielPlanning::nommer).orElse("")
                + ", " + s.getDebut().format(DATE) + " de " + s.getDebut().format(HEURE) + " à " + s.getFin().format(HEURE)
                + ", " + enseignantRepository.findById(s.getEnseignantId()).map(ReferentielPlanning::nom).orElse("") + ")";
    }

    /** Points à confirmer : salle trop petite et volume de la maquette dépassé. remplacees : séances que celles-ci remplacent. */
    List<String> avertissements(Cible cible, int minutes, Collection<UUID> remplacees) {
        List<String> avertissements = new ArrayList<>();
        Map<UUID, Long> effectifs = membreRepository.findByGroupeIdIn(cible.groupes().stream().map(Groupe::getId).toList()).stream()
                .collect(Collectors.groupingBy(GroupeMembre::getGroupeId, Collectors.counting()));
        // Avant la répartition des étudiants, on compte la taille prévue du groupe.
        long attendus = cible.groupes().stream().mapToLong(g -> effectifs.getOrDefault(g.getId(), (long) g.getCapacite())).sum();
        if (attendus > cible.salle().getCapacite()) {
            avertissements.add("La " + ReferentielPlanning.nommer(cible.salle()) + " a " + cible.salle().getCapacite() + " places pour " + attendus + " étudiants.");
        }
        int prevues = ReferentielPlanning.heuresPrevues(cible.ec(), cible.groupes().get(0).getType());
        for (Groupe g : cible.groupes()) {
            List<UUID> ids = seanceGroupeRepository.findByGroupeIdIn(List.of(g.getId())).stream().filter(SeanceGroupe::isOccupe)
                    .map(SeanceGroupe::getSeanceId).filter(id -> !remplacees.contains(id)).toList();
            int total = minutes + seanceRepository.findAllById(ids).stream().filter(s -> s.getEcId().equals(cible.ec().getId()))
                    .mapToInt(Seance::minutes).sum();
            if (total > prevues * 60) {
                avertissements.add("Groupe " + g.getCode() + " : " + heures(total) + " de " + g.getType() + " planifiées pour "
                        + prevues + " h prévues par la maquette.");
            }
        }
        return avertissements;
    }

    static String heures(int minutes) {
        return minutes / 60 + " h" + (minutes % 60 == 0 ? "" : String.format(" %02d", minutes % 60));
    }
}
