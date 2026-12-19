package com.gestionscolaire.regles;

import com.gestionscolaire.model.Niveau;
import com.gestionscolaire.model.enums.ExamenNational;
import com.gestionscolaire.repository.NiveauRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

/**
 * Dit si un niveau est une classe d'examen : le dernier niveau de son cycle dans l'établissement,
 * quand ce cycle se termine par un examen national (9e -> DEF, Terminale -> BAC).
 */
@Component
@RequiredArgsConstructor
public class ExamensFinDeCycle {

    private final ReglesCycleResolver reglesCycleResolver;
    private final NiveauRepository niveauRepository;

    public Optional<ExamenNational> examenPour(Niveau niveau, UUID etablissementId) {
        if (niveau == null || niveau.getCycle() == null) {
            return Optional.empty();
        }
        return reglesCycleResolver.pour(niveau.getCycle()).examenFinDeCycle()
                .filter(examen -> !niveauRepository.existsByCycleAndOrdreGreaterThanAndEtablissementId(
                        niveau.getCycle(), niveau.getOrdre(), etablissementId));
    }
}
