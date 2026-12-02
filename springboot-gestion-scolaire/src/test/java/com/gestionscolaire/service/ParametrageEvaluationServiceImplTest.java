package com.gestionscolaire.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.Matiere;
import com.gestionscolaire.model.Niveau;
import com.gestionscolaire.model.ParametrageEvaluation;
import com.gestionscolaire.model.enums.TypeEvaluation;
import com.gestionscolaire.repository.ParametrageEvaluationRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.service.impl.ParametrageEvaluationServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/** Vérifie l'unicité du paramétrage (niveau/matière/type) et son enregistrement - cf. NOT-02. */
@ExtendWith(MockitoExtension.class)
class ParametrageEvaluationServiceImplTest {

    @Mock
    private ParametrageEvaluationRepository parametrageEvaluationRepository;
    @Mock
    private SecurityService securityService;

    @InjectMocks
    private ParametrageEvaluationServiceImpl parametrageEvaluationService;

    private ParametrageEvaluation nouveauParametrage(UUID niveauId, UUID matiereId) {
        Niveau niveau = new Niveau();
        niveau.setId(niveauId);
        Matiere matiere = new Matiere();
        matiere.setId(matiereId);
        return ParametrageEvaluation.builder()
                .niveau(niveau).matiere(matiere).typeEvaluation(TypeEvaluation.DEVOIR)
                .bareme(new BigDecimal("20.00")).coefficient(BigDecimal.ONE).build();
    }

    @Test
    void create_devraitEchouer_siLeTypeEstDejaParametrePourCeNiveauEtCetteMatiere() {
        UUID niveauId = UUID.randomUUID();
        UUID matiereId = UUID.randomUUID();
        ParametrageEvaluation nouveau = nouveauParametrage(niveauId, matiereId);
        ParametrageEvaluation existant = nouveauParametrage(niveauId, matiereId);
        existant.setId(UUID.randomUUID());

        when(parametrageEvaluationRepository.findByNiveauIdAndMatiereIdAndTypeEvaluation(niveauId, matiereId, TypeEvaluation.DEVOIR))
                .thenReturn(Optional.of(existant));

        assertThatThrownBy(() -> parametrageEvaluationService.create(nouveau))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("déjà paramétré");
    }

    @Test
    void create_devraitReussir_siAucunParametrageExistantPourCeTriplet() {
        UUID niveauId = UUID.randomUUID();
        UUID matiereId = UUID.randomUUID();
        ParametrageEvaluation nouveau = nouveauParametrage(niveauId, matiereId);

        when(parametrageEvaluationRepository.findByNiveauIdAndMatiereIdAndTypeEvaluation(niveauId, matiereId, TypeEvaluation.DEVOIR))
                .thenReturn(Optional.empty());
        when(parametrageEvaluationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ParametrageEvaluation resultat = parametrageEvaluationService.create(nouveau);

        assertThat(resultat.getBareme()).isEqualByComparingTo("20.00");
    }

    @Test
    void update_neDevraitPasEchouer_siLeDoublonTrouveEstLaLigneEnCoursDeModification() {
        UUID niveauId = UUID.randomUUID();
        UUID matiereId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        ParametrageEvaluation existante = nouveauParametrage(niveauId, matiereId);
        existante.setId(id);

        when(parametrageEvaluationRepository.findById(id)).thenReturn(Optional.of(existante));
        when(parametrageEvaluationRepository.findByNiveauIdAndMatiereIdAndTypeEvaluation(niveauId, matiereId, TypeEvaluation.DEVOIR))
                .thenReturn(Optional.of(existante));
        when(parametrageEvaluationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ParametrageEvaluation modification = nouveauParametrage(niveauId, matiereId);
        modification.setCoefficient(new BigDecimal("2.0"));

        ParametrageEvaluation resultat = parametrageEvaluationService.update(id, modification);

        assertThat(resultat.getCoefficient()).isEqualByComparingTo("2.0");
    }
}
