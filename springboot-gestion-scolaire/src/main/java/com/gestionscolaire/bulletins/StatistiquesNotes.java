package com.gestionscolaire.bulletins;

import com.gestionscolaire.dto.PilotageEcoleDtos.*;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.AffectationEnseignant;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.Periode;
import com.gestionscolaire.model.enums.StatutBulletin;
import com.gestionscolaire.regles.Moyennes;
import com.gestionscolaire.regles.ReglesCycleResolver;
import com.gestionscolaire.repository.AffectationEnseignantRepository;
import com.gestionscolaire.repository.BulletinRepository;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.PeriodeRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

/** Moyenne, réussite et répartition des notes par classe et par matière (STA-02), avec les mêmes calculs que le bulletin. */
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StatistiquesNotes {

    private static final int TRANCHES = 10;

    private final CalculBulletins calcul;
    private final PeriodeRepository periodeRepository;
    private final ClasseRepository classeRepository;
    private final BulletinRepository bulletinRepository;
    private final AffectationEnseignantRepository affectationRepository;
    private final EnseignantRepository enseignantRepository;
    private final ReglesCycleResolver reglesCycle;
    private final SecurityService securite;
    private final AuteurCourant auteur;

    /** Un enseignant ne voit que ses matières, et toute la classe dont il est le professeur principal. */
    public ResultatsPeriodeDto lire(UUID periodeId) {
        Periode periode = periodeRepository.findById(periodeId).orElseThrow(() -> new ResourceNotFoundException("Période", periodeId));
        UUID ecole = TenantContext.get(), annee = periode.getAnneeScolaire().getId();
        UUID moi = securite.limiteASesCours() ? enseignantRepository.findByUtilisateurId(auteur.id()).orElseThrow().getId() : null;
        Map<UUID, List<AffectationEnseignant>> affectations = affectationRepository.findByAnneeScolaireIdAndEtablissementId(annee, ecole).stream().collect(Collectors.groupingBy(a -> a.getClasse().getId()));
        Map<UUID, List<Object[]>> bulletins = bulletinRepository.moyennesDeLaPeriode(periodeId, ecole).stream().collect(Collectors.groupingBy(b -> (UUID) b[0]));
        List<ClasseResultatsDto> classes = new ArrayList<>();
        for (Classe c : classeRepository.findCompletes(annee, ecole)) {
            List<AffectationEnseignant> siennes = affectations.getOrDefault(c.getId(), List.of());
            boolean toute = moi == null || c.getProfesseurPrincipal() != null && c.getProfesseurPrincipal().getId().equals(moi);
            if (toute || siennes.stream().anyMatch(a -> a.getEnseignant().getId().equals(moi))) {
                classes.add(classe(c, periode, siennes, toute ? null : moi, toute ? bulletins.getOrDefault(c.getId(), List.of()) : null));
            }
        }
        return new ResultatsPeriodeDto(periodeId, periode.getLibelle(), periode.getAnneeScolaire().getLibelle(), classes);
    }

    private ClasseResultatsDto classe(Classe c, Periode periode, List<AffectationEnseignant> affectations, UUID seulementDe, List<Object[]> bulletins) {
        BigDecimal bareme = reglesCycle.pour(c).bareme().echelleMoyenne();
        List<ResultatEleve> eleves = calcul.sansConduite(c, periode);
        List<MatiereResultatsDto> matieres = new ArrayList<>();
        for (int m = 0; !eleves.isEmpty() && m < eleves.get(0).matieres().size(); m++) {
            int rang = m;
            UUID id = eleves.get(0).matieres().get(m).programme().getMatiere().getId();
            List<AffectationEnseignant> enseignants = affectations.stream().filter(a -> a.getMatiere().getId().equals(id)).toList();
            if (seulementDe == null || enseignants.stream().anyMatch(a -> a.getEnseignant().getId().equals(seulementDe))) {
                matieres.add(new MatiereResultatsDto(id, eleves.get(0).matieres().get(m).programme().getMatiere().getLibelle(),
                        enseignants.stream().map(a -> a.getEnseignant().getPrenom() + " " + a.getEnseignant().getNom()).distinct().collect(Collectors.joining(", ")),
                        chiffres(eleves.stream().map(e -> Moyennes.affichee(e.matieres().get(rang).notes().moyenne())).filter(Objects::nonNull).toList(), bareme)));
            }
        }
        matieres.sort(Comparator.comparing(MatiereResultatsDto::matiere, String.CASE_INSENSITIVE_ORDER));
        return new ClasseResultatsDto(c.getId(), c.getNom(), c.getNiveau().getLibelle(), bareme.intValue(), eleves.size(),
                bulletins == null ? null : chiffres(bulletins.stream().map(b -> (BigDecimal) b[1]).toList(), bareme),
                bulletins == null ? 0 : (int) bulletins.stream().filter(b -> b[2] == StatutBulletin.PUBLIE).count(), matieres);
    }

    static ChiffresDto chiffres(List<BigDecimal> moyennes, BigDecimal bareme) {
        if (moyennes.isEmpty()) {
            return new ChiffresDto(0, null, null, null, null, Collections.nCopies(TRANCHES, 0));
        }
        Integer[] tranches = new Integer[TRANCHES];
        Arrays.fill(tranches, 0);
        for (BigDecimal m : moyennes) {
            tranches[Math.min(TRANCHES - 1, m.multiply(BigDecimal.valueOf(TRANCHES)).divide(bareme, 0, RoundingMode.DOWN).intValue())]++;
        }
        return new ChiffresDto(moyennes.size(), moyennes.stream().reduce(BigDecimal.ZERO, BigDecimal::add).divide(BigDecimal.valueOf(moyennes.size()), 2, RoundingMode.HALF_UP),
                Collections.min(moyennes), Collections.max(moyennes), reussite(moyennes, bareme), List.of(tranches));
    }

    /** Part, en pourcentage, de ceux qui ont au moins la moitié du barème ; null sans aucune moyenne. */
    public static Integer reussite(Collection<BigDecimal> moyennes, BigDecimal bareme) {
        return moyennes.isEmpty() ? null : (int) Math.round(100.0 * moyennes.stream().filter(m -> m.add(m).compareTo(bareme) >= 0).count() / moyennes.size());
    }
}
