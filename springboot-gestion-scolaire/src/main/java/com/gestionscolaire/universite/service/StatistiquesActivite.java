package com.gestionscolaire.universite.service;

import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Salle;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.SalleRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.EtatLigne;
import com.gestionscolaire.universite.model.EtatVacation;
import com.gestionscolaire.universite.model.ExamenSalle;
import com.gestionscolaire.universite.model.FormatStatistique;
import com.gestionscolaire.universite.model.JourFerie;
import com.gestionscolaire.universite.model.OrganisationExamen;
import com.gestionscolaire.universite.model.ReglageStatistique;
import com.gestionscolaire.universite.model.Seance;
import com.gestionscolaire.universite.model.StatutEtatVacation;
import com.gestionscolaire.universite.repository.EtatLigneRepository;
import com.gestionscolaire.universite.repository.EtatVacationRepository;
import com.gestionscolaire.universite.repository.ExamenSalleRepository;
import com.gestionscolaire.universite.repository.JourFerieRepository;
import com.gestionscolaire.universite.repository.OrganisationExamenRepository;
import com.gestionscolaire.universite.repository.SeanceRepository;
import com.gestionscolaire.universite.service.StatistiqueService.Annees;
import com.gestionscolaire.universite.service.StatistiquesEtudiants.Resultat;
import com.gestionscolaire.universite.web.ScolariteDto.AnneeDto;
import com.gestionscolaire.universite.web.StatistiqueDtos.ChiffreDto;
import com.gestionscolaire.universite.web.StatistiqueDtos.ColonneDto;
import com.gestionscolaire.universite.web.StatistiqueDtos.LigneDto;
import com.gestionscolaire.universite.web.StatistiqueDtos.TableauDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.ToLongFunction;
import java.util.stream.Collectors;

import static com.gestionscolaire.universite.service.Tableaux.heures;
import static com.gestionscolaire.universite.service.Tableaux.ligne;
import static com.gestionscolaire.universite.service.Tableaux.nombre;
import static com.gestionscolaire.universite.service.Tableaux.part;
import static com.gestionscolaire.universite.service.Tableaux.taux;
import static com.gestionscolaire.universite.service.Tableaux.texte;
import static com.gestionscolaire.universite.service.Tableaux.valeurs;

/** Heures d'enseignement et occupation des salles (EF-PIL-05, 06). */
@Component
@RequiredArgsConstructor
class StatistiquesActivite {

    private final ServiceEnseignants service;
    private final EnseignantRepository enseignantRepository;
    private final EtatVacationRepository etatRepository;
    private final EtatLigneRepository ligneRepository;
    private final SalleRepository salleRepository;
    private final SeanceRepository seanceRepository;
    private final OrganisationExamenRepository examenRepository;
    private final ExamenSalleRepository examenSalleRepository;
    private final JourFerieRepository jourFerieRepository;

    // --- Heures ---

    /** En minutes. */
    private record Volumes(long prevues, long faites, long validees, long approuvees, long payees) {

        private static final Volumes VIDE = new Volumes(0, 0, 0, 0, 0);

        Volumes plus(Volumes v) {
            return new Volumes(prevues + v.prevues, faites + v.faites, validees + v.validees, approuvees + v.approuvees, payees + v.payees);
        }
    }

    /** avecPaiements : faux pour le responsable pédagogique, qui ne suit pas les paiements des enseignants. */
    Resultat enseignement(Annees annees, boolean avecPaiements) {
        Map<UUID, Volumes> volumes = volumes(annees.annee());
        Volumes total = volumes.values().stream().reduce(Volumes.VIDE, Volumes::plus);
        Volumes passe = annees.precedente() == null ? null : volumes(annees.precedente()).values().stream().reduce(Volumes.VIDE, Volumes::plus);
        List<ChiffreDto> chiffres = new ArrayList<>(List.of(
                chiffre("Heures prévues", total, passe, Volumes::prevues, "Volumes des maquettes pour les groupes confiés à un enseignant."),
                chiffre("Heures faites", total, passe, Volumes::faites, "Séances passées déclarées faites."),
                chiffre("Heures approuvées", total, passe, Volumes::approuvees, "Heures faites, validées par le responsable puis approuvées par la direction.")));
        List<ColonneDto> colonnes = new ArrayList<>(List.of(texte("Enseignant"), heures("Prévues"), heures("Faites"), taux("Avancement"), heures("Validées"), heures("Approuvées")));
        if (avecPaiements) {
            chiffres.add(chiffre("Heures payées", total, passe, Volumes::payees, "Heures des états de vacation payés. Les heures qui entrent dans le service dû n'y sont pas."));
            colonnes.add(heures("Payées"));
        }
        Map<UUID, String> noms = enseignantRepository.findAllById(volumes.keySet()).stream().collect(Collectors.toMap(Enseignant::getId, ReferentielPlanning::nom));
        List<LigneDto> lignes = volumes.entrySet().stream().sorted(Comparator.comparing(x -> noms.get(x.getKey()), String.CASE_INSENSITIVE_ORDER))
                .map(x -> new LigneDto(rang(noms.get(x.getKey()), x.getValue(), avecPaiements), "/universite/vacations/enseignants/" + x.getKey())).toList();
        return new Resultat(chiffres, List.of(new TableauDto("Par enseignant", "Le nom ouvre le détail de l'enseignant, cours par cours.", colonnes, lignes, rang("Total", total, avecPaiements), 3, false)));
    }

    private static ChiffreDto chiffre(String titre, Volumes total, Volumes passe, ToLongFunction<Volumes> volume, String definition) {
        return new ChiffreDto(titre, FormatStatistique.HEURES, ServiceEnseignants.heures(volume.applyAsLong(total)), passe == null ? null : ServiceEnseignants.heures(volume.applyAsLong(passe)), definition);
    }

    private static List<Object> rang(String nom, Volumes v, boolean avecPaiements) {
        List<Object> rang = new ArrayList<>(valeurs(nom, ServiceEnseignants.heures(v.prevues()), ServiceEnseignants.heures(v.faites()), part(v.faites(), v.prevues()),
                ServiceEnseignants.heures(v.validees()), ServiceEnseignants.heures(v.approuvees())));
        if (avecPaiements) {
            rang.add(ServiceEnseignants.heures(v.payees()));
        }
        return rang;
    }

    private Map<UUID, Volumes> volumes(AnneeDto annee) {
        Map<UUID, Volumes> volumes = new HashMap<>();
        service.lignes(annee.id()).forEach((enseignant, lignes) -> lignes.forEach(l -> volumes.merge(enseignant,
                new Volumes(l.prevues(), l.faites(), l.validees(), l.approuvees(), 0), Volumes::plus)));
        Map<UUID, UUID> payes = etatRepository.findByAnneeIdOrderByNumeroDesc(annee.id()).stream().filter(e -> e.getStatut() == StatutEtatVacation.PAYE)
                .collect(Collectors.toMap(EtatVacation::getId, EtatVacation::getEnseignantId));
        ligneRepository.findByEtatIdIn(payes.keySet()).stream().filter(EtatLigne::isActive)
                .forEach(l -> volumes.merge(payes.get(l.getEtatId()), new Volumes(0, 0, 0, 0, l.getPayees()), Volumes::plus));
        return volumes;
    }

    // --- Salles ---

    private record Occupation(UUID salleId, LocalDateTime debut, LocalDateTime fin) {
    }

    private record Creneau(LocalTime debut, LocalTime fin) {

        long minutes() {
            return Duration.between(debut, fin).toMinutes();
        }

        /** Minutes de l'occupation qui tombent dans ce créneau. */
        long commun(Occupation o) {
            LocalTime d = o.debut().toLocalTime().isAfter(debut) ? o.debut().toLocalTime() : debut;
            LocalTime f = o.fin().toLocalTime().isBefore(fin) ? o.fin().toLocalTime() : fin;
            return Math.max(0, Duration.between(d, f).toMinutes());
        }
    }

    Resultat salles(LocalDate du, LocalDate au, ReglageStatistique reglage) {
        UUID id = TenantContext.get();
        List<Salle> salles = salleRepository.findByEtablissementId(id).stream().sorted(Comparator.comparing(Salle::getNom, String.CASE_INSENSITIVE_ORDER)).toList();
        List<Integer> jours = reglage.listeJours();
        List<JourFerie> feries = jourFerieRepository.findByEtablissementIdOrderByDebutAsc(id);
        List<LocalDate> ouverts = du.datesUntil(au.plusDays(1)).filter(j -> jours.contains(j.getDayOfWeek().getValue())
                && feries.stream().noneMatch(f -> !j.isBefore(f.getDebut()) && !j.isAfter(f.getFin()))).toList();
        List<Creneau> creneaux = creneaux(reglage);
        List<Occupation> toutes = occupations(id, du, au);
        List<Occupation> occupations = toutes.stream().filter(o -> ouverts.contains(o.debut().toLocalDate())).toList();
        long journee = creneaux.stream().mapToLong(Creneau::minutes).sum();
        Map<Integer, Long> joursOuverts = ouverts.stream().collect(Collectors.groupingBy(j -> j.getDayOfWeek().getValue(), Collectors.counting()));

        List<ColonneDto> colonnes = new ArrayList<>(List.of(texte("Créneau")));
        jours.forEach(j -> colonnes.add(taux(nom(j))));
        colonnes.add(taux("Tous les jours"));
        List<LigneDto> lignes = creneaux.stream().map(c -> new LigneDto(occupation(heure(c.debut()) + " à " + heure(c.fin()), List.of(c), jours, joursOuverts, occupations, salles.size()), null)).toList();
        TableauDto parCreneau = new TableauDto("Taux d'occupation par jour et par créneau",
                "Heures où les salles sont prises, divisées par les heures où elles sont ouvertes. Cours publiés et examens annoncés, hors jours fériés.", colonnes, lignes,
                occupation("Tous les créneaux", creneaux, jours, joursOuverts, occupations, salles.size()), null, true);

        Map<UUID, Long> parSalle = occupations.stream().collect(Collectors.groupingBy(Occupation::salleId, Collectors.summingLong(o -> creneaux.stream().mapToLong(c -> c.commun(o)).sum())));
        long ouvertes = journee * ouverts.size();
        long prises = parSalle.values().stream().mapToLong(Long::longValue).sum();
        TableauDto detail = new TableauDto("Par salle", null, List.of(texte("Salle"), nombre("Places"), heures("Occupée"), heures("Ouverte"), taux("Occupation")),
                salles.stream().map(s -> {
                    long minutes = parSalle.getOrDefault(s.getId(), 0L);
                    return ligne(s.getNom(), s.getCapacite(), ServiceEnseignants.heures(minutes), ServiceEnseignants.heures(ouvertes), part(minutes, ouvertes));
                }).toList(),
                valeurs("Total", salles.stream().mapToInt(Salle::getCapacite).sum(), ServiceEnseignants.heures(prises), ServiceEnseignants.heures(ouvertes * salles.size()),
                        part(prises, ouvertes * salles.size())), 4, false);
        long reelles = toutes.stream().mapToLong(o -> Duration.between(o.debut(), o.fin()).toMinutes()).sum();
        return new Resultat(List.of(
                new ChiffreDto("Occupation des salles", FormatStatistique.TAUX, part(prises, ouvertes * salles.size()), null,
                        "Heures où les salles sont prises, divisées par leurs heures d'ouverture, du " + du.format(ControlePlanning.DATE) + " au " + au.format(ControlePlanning.DATE) + "."),
                new ChiffreDto("Salles", FormatStatistique.NOMBRE, salles.size(), null, "Toutes les salles enregistrées."),
                new ChiffreDto("Jours ouverts", FormatStatistique.NOMBRE, ouverts.size(), null, "Jours d'ouverture de la période, sans les jours fériés."),
                new ChiffreDto("Heures hors ouverture", FormatStatistique.HEURES, ServiceEnseignants.heures(reelles - prises), null,
                        "Cours et examens placés en dehors des jours et des heures d'ouverture. Ils ne comptent pas dans les taux.")), List.of(parCreneau, detail));
    }

    private static List<Object> occupation(String nom, List<Creneau> creneaux, List<Integer> jours, Map<Integer, Long> joursOuverts, List<Occupation> occupations, int salles) {
        long duree = salles * creneaux.stream().mapToLong(Creneau::minutes).sum();
        List<Object> valeurs = new ArrayList<>(List.of(nom));
        long prises = 0;
        for (int jour : jours) {
            long minutes = occupations.stream().filter(o -> o.debut().getDayOfWeek().getValue() == jour).mapToLong(o -> creneaux.stream().mapToLong(c -> c.commun(o)).sum()).sum();
            valeurs.add(part(minutes, duree * joursOuverts.getOrDefault(jour, 0L)));
            prises += minutes;
        }
        valeurs.add(part(prises, duree * joursOuverts.values().stream().mapToLong(Long::longValue).sum()));
        return valeurs;
    }

    private List<Occupation> occupations(UUID etablissementId, LocalDate du, LocalDate au) {
        LocalDateTime debut = du.atStartOfDay();
        LocalDateTime fin = au.plusDays(1).atStartOfDay();
        List<Occupation> occupations = new ArrayList<>(seanceRepository.chevauchant(etablissementId, debut, fin).stream().filter(Seance::isPubliee)
                .map(s -> new Occupation(s.getSalleId(), s.getDebut(), s.getFin())).toList());
        Map<UUID, OrganisationExamen> examens = examenRepository.chevauchant(etablissementId, debut, fin).stream().filter(e -> e.getPublieLe() != null)
                .collect(Collectors.toMap(OrganisationExamen::getEvaluationId, e -> e));
        for (ExamenSalle s : examenSalleRepository.findByEvaluationIdIn(examens.keySet())) {
            OrganisationExamen e = examens.get(s.getEvaluationId());
            occupations.add(new Occupation(s.getSalleId(), e.getDebut(), e.getFin()));
        }
        return occupations;
    }

    /** Le dernier créneau s'arrête à la fermeture. */
    private static List<Creneau> creneaux(ReglageStatistique r) {
        List<Creneau> creneaux = new ArrayList<>();
        int fermeture = r.getFermeture().toSecondOfDay() / 60;
        for (int debut = r.getOuverture().toSecondOfDay() / 60; debut < fermeture; debut += r.getCreneau()) {
            creneaux.add(new Creneau(LocalTime.ofSecondOfDay(debut * 60L), LocalTime.ofSecondOfDay(Math.min(debut + r.getCreneau(), fermeture) * 60L)));
        }
        return creneaux;
    }

    private static String nom(int jour) {
        String nom = DayOfWeek.of(jour).getDisplayName(TextStyle.FULL, Locale.FRENCH);
        return nom.substring(0, 1).toUpperCase() + nom.substring(1);
    }

    private static String heure(LocalTime heure) {
        return heure.format(ControlePlanning.HEURE);
    }
}
