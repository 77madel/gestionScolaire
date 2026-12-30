package com.gestionscolaire.pilotage;

import com.gestionscolaire.bulletins.StatistiquesNotes;
import com.gestionscolaire.dto.PilotageEcoleDtos.AnneeResultatsDto;
import com.gestionscolaire.dto.PilotageEcoleDtos.ExamenAnneeDto;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import com.gestionscolaire.regles.ReglesCycleResolver;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Une année face à l'autre, et les résultats de l'école face à ceux du DEF et du baccalauréat (STA-06). */
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
class AnneesComparees {

    private static final BigDecimal CENT = BigDecimal.valueOf(100);

    private final EtablissementRepository etablissementRepository;
    private final AnneeScolaireRepository anneeRepository;
    private final InscriptionRepository inscriptionRepository;
    private final BulletinRepository bulletinRepository;
    private final ClasseRepository classeRepository;
    private final DecisionFinAnneeRepository decisionRepository;
    private final SortieEleveRepository sortieRepository;
    private final ResultatExamenNationalRepository examenRepository;
    private final ReglesCycleResolver reglesCycle;

    /** De la plus ancienne à la plus récente, sans celles où personne n'était inscrit. */
    List<AnneeResultatsDto> lire() {
        UUID ecole = TenantContext.get();
        AnneeScolaire active = etablissementRepository.findById(ecole).orElseThrow().getAnneeScolaireActive();
        Map<UUID, Object[]> effectifs = inscriptionRepository.compterParAnnee(ecole).stream().collect(Collectors.toMap(l -> (UUID) l[0], l -> l));
        Map<UUID, Map<UUID, BigDecimal>> moyennes = moyennes(ecole);
        Map<UUID, Map<TypeDecision, Long>> decisions = decisionRepository.compterParAnnee(ecole).stream().collect(Collectors.groupingBy(l -> (UUID) l[0], Collectors.toMap(l -> (TypeDecision) l[1], l -> (Long) l[2])));
        Map<UUID, List<ResultatExamenNational>> examens = examenRepository.findByEtablissementId(ecole).stream().collect(Collectors.groupingBy(r -> r.getAnneeScolaire().getId()));
        List<LocalDate> abandons = sortieRepository.findByEtablissementId(ecole).stream().filter(s -> s.getMotif() == MotifSortie.DEMISSION).map(SortieEleve::getDateSortie).toList();
        List<AnneeScolaire> annees = anneeRepository.findByEtablissementId(ecole).stream().filter(a -> effectifs.containsKey(a.getId())).sorted(Comparator.comparing(AnneeScolaire::getDateDebut)).toList();
        List<AnneeResultatsDto> lignes = new ArrayList<>();
        for (int i = 0; i < annees.size(); i++) {
            AnneeScolaire a = annees.get(i);
            // Un départ pendant les vacances compte dans l'année qui vient de finir.
            LocalDate suivante = i + 1 < annees.size() ? annees.get(i + 1).getDateDebut() : LocalDate.MAX;
            Map<TypeDecision, Long> prises = decisions.getOrDefault(a.getId(), Map.of());
            long passages = prises.getOrDefault(TypeDecision.PASSAGE, 0L) + prises.getOrDefault(TypeDecision.REORIENTATION, 0L), redoublements = prises.getOrDefault(TypeDecision.REDOUBLEMENT, 0L);
            Map<UUID, BigDecimal> siennes = moyennes.getOrDefault(a.getId(), Map.of());
            lignes.add(new AnneeResultatsDto(a.getId(), a.getLibelle(), active != null && active.getId().equals(a.getId()), ((Number) effectifs.get(a.getId())[1]).longValue(), ((Number) effectifs.get(a.getId())[2]).longValue(),
                    StatistiquesNotes.reussite(siennes.values(), CENT), passages, redoublements, part(passages, passages + redoublements), abandons.stream().filter(d -> !d.isBefore(a.getDateDebut()) && d.isBefore(suivante)).count(),
                    examens.getOrDefault(a.getId(), List.of()).stream().collect(Collectors.groupingBy(ResultatExamenNational::getExamen, TreeMap::new, Collectors.toList())).entrySet().stream().map(e -> examen(e.getKey(), e.getValue(), siennes)).toList()));
        }
        return lignes;
    }

    /** Moyenne de l'année de chaque élève, en pourcentage du barème de sa classe : (année, (élève, moyenne)). */
    private Map<UUID, Map<UUID, BigDecimal>> moyennes(UUID ecole) {
        List<Object[]> bulletins = bulletinRepository.moyennesPubliees(ecole);
        Map<UUID, BigDecimal> baremes = classeRepository.findAllById(bulletins.stream().map(b -> (UUID) b[2]).collect(Collectors.toSet())).stream().collect(Collectors.toMap(Classe::getId, c -> reglesCycle.pour(c).bareme().echelleMoyenne()));
        Function<Object[], BigDecimal> surCent = b -> ((BigDecimal) b[3]).multiply(CENT).divide(baremes.get((UUID) b[2]), 4, RoundingMode.HALF_UP);
        return bulletins.stream().collect(Collectors.groupingBy(b -> (UUID) b[0], Collectors.groupingBy(b -> (UUID) b[1],
                Collectors.collectingAndThen(Collectors.toList(), l -> l.stream().map(surCent).reduce(BigDecimal.ZERO, BigDecimal::add).divide(BigDecimal.valueOf(l.size()), 4, RoundingMode.HALF_UP)))));
    }

    private static ExamenAnneeDto examen(ExamenNational examen, List<ResultatExamenNational> resultats, Map<UUID, BigDecimal> moyennes) {
        long presents = resultats.stream().filter(r -> r.getResultat() != ResultatExamen.ABSENT).count(), admis = resultats.stream().filter(r -> r.getResultat() == ResultatExamen.ADMIS).count();
        return new ExamenAnneeDto(examen == ExamenNational.BAC ? "Baccalauréat" : examen.libelle(), presents, admis, part(admis, presents),
                StatistiquesNotes.reussite(resultats.stream().filter(r -> r.getResultat() != ResultatExamen.ABSENT).map(r -> moyennes.get(r.getEleve().getId())).filter(Objects::nonNull).toList(), CENT));
    }

    private static Integer part(long n, long total) {
        return total == 0 ? null : (int) Math.round(100.0 * n / total);
    }
}
