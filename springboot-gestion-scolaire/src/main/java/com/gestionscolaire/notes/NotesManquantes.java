package com.gestionscolaire.notes;

import com.gestionscolaire.model.AffectationEnseignant;
import com.gestionscolaire.model.Periode;
import com.gestionscolaire.repository.AffectationEnseignantRepository;
import com.gestionscolaire.repository.EvaluationRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.security.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/** Matières confiées à un enseignant qui n'ont pas encore toutes leurs notes. */
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NotesManquantes {

    private final AffectationEnseignantRepository affectationRepository;
    private final EvaluationRepository evaluationRepository;
    private final InscriptionRepository inscriptionRepository;

    /** quoi : « aucune évaluation » ou « 3 notes ». */
    public record Manque(AffectationEnseignant affectation, String quoi) {
    }

    public List<Manque> dePeriode(Periode p) {
        UUID ecole = TenantContext.get(), annee = p.getAnneeScolaire().getId();
        Map<UUID, Long> effectifs = inscriptionRepository.compterParClasse(annee, ecole).stream().collect(Collectors.toMap(l -> (UUID) l[0], l -> (Long) l[1]));
        Map<List<Object>, Object[]> saisies = evaluationRepository.remplissageParMatiere(p.getId(), ecole).stream().collect(Collectors.toMap(l -> List.of(l[0], l[1]), l -> l));
        List<Manque> manques = new ArrayList<>();
        for (AffectationEnseignant a : affectationRepository.findByAnneeScolaireIdAndEtablissementId(annee, ecole)) {
            long eleves = effectifs.getOrDefault(a.getClasse().getId(), 0L);
            Object[] saisie = saisies.get(List.<Object>of(a.getClasse().getId(), a.getMatiere().getId()));
            if (eleves > 0 && saisie == null) {
                manques.add(new Manque(a, "aucune évaluation"));
            } else if (eleves > 0) {
                long vides = eleves * (Long) saisie[2] - (Long) saisie[3];
                if (vides > 0) {
                    manques.add(new Manque(a, vides + (vides > 1 ? " notes" : " note")));
                }
            }
        }
        return manques;
    }
}
