package com.gestionscolaire.bulletins;

import com.gestionscolaire.bulletins.ResultatEleve.Matiere;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.notes.NotesComptees;
import com.gestionscolaire.regles.Moyennes;
import com.gestionscolaire.regles.ReglesCycle;
import com.gestionscolaire.regles.ReglesCycleResolver;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AbsenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

/** Calcule toute une classe en une fois : moyennes, totaux et rangs, sans arrondi intermédiaire (NOT-03, règles 16 à 18). */
@Component
@RequiredArgsConstructor
class CalculBulletins {

    private final NoteRepository noteRepository;
    private final InscriptionRepository inscriptionRepository;
    private final MatiereNiveauRepository programmeRepository;
    private final EtablissementRepository etablissementRepository;
    private final ReglageBulletinRepository reglageRepository;
    private final AbsenceService absences;
    private final IncidentDisciplineRepository incidents;
    private final ReglesCycleResolver reglesCycle;

    List<ResultatEleve> calculer(Classe classe, Periode periode) {
        return calculer(classe, periode, true);
    }

    /** Pour vérifier les notes : sans la conduite, la moyenne générale n'est pas celle du bulletin. */
    List<ResultatEleve> sansConduite(Classe classe, Periode periode) {
        return calculer(classe, periode, false);
    }

    private List<ResultatEleve> calculer(Classe classe, Periode periode, boolean conduite) {
        List<Inscription> eleves = eleves(classe);
        if (eleves.isEmpty()) {
            return List.of();
        }
        Etablissement ecole = etablissementRepository.findById(TenantContext.get()).orElseThrow();
        ReglesCycle regles = reglesCycle.pour(classe);
        boolean zero = reglageRepository.de(ecole.getId()).isZeroAbsenceNonJustifiee();
        List<MatiereNiveau> programme = programme(classe);
        Map<UUID, Map<UUID, List<Note>>> notes = noteRepository.dePeriode(periode.getId(), eleves.stream().map(i -> i.getEleve().getId()).toList()).stream()
                .collect(Collectors.groupingBy(n -> n.getEleve().getId(), Collectors.groupingBy(n -> n.getEvaluation().getMatiere().getId())));
        List<ResultatEleve> resultats = eleves.stream().map(i -> resultat(i, periode, programme, notes.getOrDefault(i.getEleve().getId(), Map.of()), regles, ecole, zero, conduite)).toList();
        return classer(resultats, periode);
    }

    List<Inscription> eleves(Classe classe) {
        return inscriptionRepository.findAdmis(classe.getId(), TenantContext.get()).stream().filter(i -> i.getEleve().getStatutScolarite() != StatutScolarite.SORTI)
                .sorted(Comparator.comparing((Inscription i) -> i.getEleve().getNom(), String.CASE_INSENSITIVE_ORDER).thenComparing(i -> i.getEleve().getPrenom(), String.CASE_INSENSITIVE_ORDER)).toList();
    }

    /** Matières du niveau ; le coefficient propre à la filière remplace celui du niveau (CLS-04). */
    List<MatiereNiveau> programme(Classe classe) {
        Map<UUID, MatiereNiveau> parMatiere = new HashMap<>();
        for (MatiereNiveau m : programmeRepository.findByNiveauIdAndEtablissementId(classe.getNiveau().getId(), TenantContext.get())) {
            boolean generale = m.getFiliere() == null;
            if (generale) {
                parMatiere.putIfAbsent(m.getMatiere().getId(), m);
            } else if (classe.getFiliere() != null && classe.getFiliere().getId().equals(m.getFiliere().getId())) {
                parMatiere.put(m.getMatiere().getId(), m);
            }
        }
        return parMatiere.values().stream().sorted(Comparator.comparing(MatiereNiveau::getCoefficient).reversed().thenComparing(m -> m.getMatiere().getLibelle())).toList();
    }

    private ResultatEleve resultat(Inscription i, Periode periode, List<MatiereNiveau> programme, Map<UUID, List<Note>> notes, ReglesCycle regles, Etablissement ecole, boolean zero, boolean avecConduite) {
        BigDecimal points = BigDecimal.ZERO, coefficients = BigDecimal.ZERO;
        List<Matiere> matieres = new ArrayList<>();
        for (MatiereNiveau m : programme) {
            Moyennes.Parties parties = NotesComptees.reunir(notes.getOrDefault(m.getMatiere().getId(), List.of()), regles, ecole, zero);
            BigDecimal total = parties.moyenne() == null ? null : parties.moyenne().multiply(m.getCoefficient());
            matieres.add(new Matiere(m, parties, total, null));
            if (total != null) {
                points = points.add(total);
                coefficients = coefficients.add(m.getCoefficient());
            }
        }
        BigDecimal conduite = avecConduite ? regles.depuisParametrage(conduite(i.getEleve().getId(), periode, ecole)) : BigDecimal.ZERO, poids = ecole.getBulletinCoefConduite();
        // La conduite seule ne fait pas une moyenne.
        if (avecConduite && coefficients.signum() > 0 && poids.signum() > 0) {
            points = points.add(conduite.multiply(poids));
            coefficients = coefficients.add(poids);
        }
        BigDecimal moyenne = coefficients.signum() == 0 ? null : points.divide(coefficients, ecole.getBulletinDecimalesMoyenne(), RoundingMode.HALF_UP);
        return new ResultatEleve(i, matieres, conduite, points, coefficients, moyenne, null, false);
    }

    /** Note de départ de l'école, moins une pénalité par absence non justifiée ou incident de la période ; jamais sous zéro. */
    private BigDecimal conduite(UUID eleve, Periode p, Etablissement ecole) {
        long fautes = absences.compterNonJustifiees(eleve, p.getDateDebut(), p.getDateFin()) + incidents.compter(List.of(eleve), p.getDateDebut(), p.getDateFin()).stream().mapToLong(l -> (Long) l[1]).sum();
        return ecole.getBulletinConduiteNoteBase().subtract(ecole.getBulletinConduitePenalite().multiply(BigDecimal.valueOf(fautes))).max(BigDecimal.ZERO);
    }

    /** Rang sur la moyenne affichée ; les ex æquo partagent leur rang et le suivant est sauté. */
    private static List<ResultatEleve> classer(List<ResultatEleve> resultats, Periode periode) {
        int matieres = resultats.get(0).matieres().size();
        boolean[] composee = new boolean[matieres];
        List<List<BigDecimal>> parMatiere = new ArrayList<>();
        for (int m = 0; m < matieres; m++) {
            int matiere = m;
            composee[m] = resultats.stream().anyMatch(r -> r.matieres().get(matiere).notes().composition() != null);
            parMatiere.add(resultats.stream().map(r -> Moyennes.affichee(r.matieres().get(matiere).notes().moyenne())).filter(Objects::nonNull).toList());
        }
        Set<ResultatEleve> classes = Collections.newSetFromMap(new IdentityHashMap<>());
        resultats.stream().filter(r -> r.moyenne() != null && !arriveSansComposer(r, periode, composee)).forEach(classes::add);
        List<BigDecimal> moyennes = classes.stream().map(ResultatEleve::moyenne).toList();
        return resultats.stream().map(r -> {
            boolean classe = classes.contains(r);
            List<Matiere> siennes = new ArrayList<>();
            for (int m = 0; m < matieres; m++) {
                Matiere x = r.matieres().get(m);
                siennes.add(new Matiere(x.programme(), x.notes(), x.points(), x.notes().moyenne() == null ? null : Moyennes.rangDe(Moyennes.affichee(x.notes().moyenne()), parMatiere.get(m))));
            }
            return r.classer(classe ? Moyennes.rangDe(r.moyenne(), moyennes) : null, classe && moyennes.stream().filter(x -> x.compareTo(r.moyenne()) == 0).count() > 1, siennes);
        }).toList();
    }

    /** Arrivé en cours de période, sans avoir fait toutes les compositions de la classe : « non classé » (règle 18). */
    private static boolean arriveSansComposer(ResultatEleve r, Periode periode, boolean[] composee) {
        if (r.inscription().getDateInscription() == null || !r.inscription().getDateInscription().isAfter(periode.getDateDebut())) {
            return false;
        }
        for (int m = 0; m < composee.length; m++) {
            if (composee[m] && r.matieres().get(m).notes().composition() == null) {
                return true;
            }
        }
        return false;
    }
}
