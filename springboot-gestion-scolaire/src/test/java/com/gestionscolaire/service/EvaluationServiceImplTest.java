package com.gestionscolaire.service;

import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Evaluation;
import com.gestionscolaire.model.Matiere;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.EvaluationRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.service.impl.EvaluationServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Vérifie qu'une évaluation ne peut être créée/modifiée que par un enseignant réellement affecté - cf. NOT-01. */
@ExtendWith(MockitoExtension.class)
class EvaluationServiceImplTest {

    @Mock
    private EvaluationRepository evaluationRepository;

    @Mock
    private SecurityService securityService;

    @Mock
    private UtilisateurRepository utilisateurRepository;

    @Mock
    private JournalAuditService journalAuditService;

    /** Vraies règles par cycle (pas de mock) : le calcul testé est celui de production. */
    @org.mockito.Spy
    private com.gestionscolaire.regles.ReglesCycleResolver reglesCycleResolver = com.gestionscolaire.regles.ReglesCycleResolver.parDefaut();

    @InjectMocks
    private EvaluationServiceImpl evaluationService;

    @Test
    void create_devraitVerifierLAffectationAvantEnregistrement() {
        Enseignant enseignant = new Enseignant();
        enseignant.setId(UUID.randomUUID());
        Classe classe = new Classe();
        classe.setId(UUID.randomUUID());
        Matiere matiere = new Matiere();
        matiere.setId(UUID.randomUUID());
        Evaluation evaluation = Evaluation.builder().enseignant(enseignant).classe(classe).matiere(matiere).build();
        when(evaluationRepository.save(any())).thenReturn(evaluation);

        evaluationService.create(evaluation);

        verify(securityService).verifierEnseignantAffecte(enseignant.getId(), classe.getId(), matiere.getId());
    }

    @Test
    void create_devraitEchouer_siLEnseignantNEstPasAffecte() {
        Enseignant enseignant = new Enseignant();
        enseignant.setId(UUID.randomUUID());
        Classe classe = new Classe();
        classe.setId(UUID.randomUUID());
        Matiere matiere = new Matiere();
        matiere.setId(UUID.randomUUID());
        Evaluation evaluation = Evaluation.builder().enseignant(enseignant).classe(classe).matiere(matiere).build();

        doThrow(new AccessDeniedException("non affecté")).when(securityService)
                .verifierEnseignantAffecte(eq(enseignant.getId()), eq(classe.getId()), eq(matiere.getId()));

        assertThatThrownBy(() -> evaluationService.create(evaluation)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void update_devraitVerifierLAffectationDeLExistanteEtDeLaNouvelleValeur() {
        UUID id = UUID.randomUUID();
        Enseignant enseignant = new Enseignant();
        enseignant.setId(UUID.randomUUID());
        Classe classe = new Classe();
        classe.setId(UUID.randomUUID());
        Matiere matiere = new Matiere();
        matiere.setId(UUID.randomUUID());
        Evaluation existante = Evaluation.builder().enseignant(enseignant).classe(classe).matiere(matiere).build();
        Evaluation nouvelleValeur = Evaluation.builder().enseignant(enseignant).classe(classe).matiere(matiere).build();

        when(evaluationRepository.findById(id)).thenReturn(java.util.Optional.of(existante));
        when(evaluationRepository.save(any())).thenReturn(nouvelleValeur);

        evaluationService.update(id, nouvelleValeur);

        verify(securityService, org.mockito.Mockito.times(2))
                .verifierEnseignantAffecte(enseignant.getId(), classe.getId(), matiere.getId());
        assertThat(nouvelleValeur.getId()).isEqualTo(id);
    }

    @Test
    void update_nePeutPasEffacerOuDefinirUneDerogation_meSiLeDtoEnContientUne() {
        UUID id = UUID.randomUUID();
        Enseignant enseignant = new Enseignant();
        enseignant.setId(UUID.randomUUID());
        Classe classe = new Classe();
        classe.setId(UUID.randomUUID());
        Matiere matiere = new Matiere();
        matiere.setId(UUID.randomUUID());
        LocalDate derogationExistante = LocalDate.of(2026, 12, 31);
        Evaluation existante = Evaluation.builder().enseignant(enseignant).classe(classe).matiere(matiere)
                .dateLimiteDerogation(derogationExistante).build();
        // Un enseignant malveillant tente de s'auto-accorder une dérogation via un simple PUT - cf. NOT-05.
        Evaluation nouvelleValeur = Evaluation.builder().enseignant(enseignant).classe(classe).matiere(matiere)
                .dateLimiteDerogation(LocalDate.of(2030, 1, 1)).build();

        when(evaluationRepository.findById(id)).thenReturn(Optional.of(existante));
        when(evaluationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Evaluation resultat = evaluationService.update(id, nouvelleValeur);

        assertThat(resultat.getDateLimiteDerogation()).isEqualTo(derogationExistante);
    }

    @Test
    void accorderDerogation_devraitEnregistrerLaNouvelleDateEtTracerDansLeJournalAudit() {
        UUID evaluationId = UUID.randomUUID();
        UUID utilisateurId = UUID.randomUUID();
        Evaluation evaluation = Evaluation.builder().build();
        Utilisateur direction = new Utilisateur();
        LocalDate nouvelleDateLimite = LocalDate.of(2026, 12, 15);

        when(evaluationRepository.findById(evaluationId)).thenReturn(Optional.of(evaluation));
        when(evaluationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(utilisateurRepository.findById(utilisateurId)).thenReturn(Optional.of(direction));

        Evaluation resultat = evaluationService.accorderDerogation(evaluationId, nouvelleDateLimite, utilisateurId, "Panne électrique");

        assertThat(resultat.getDateLimiteDerogation()).isEqualTo(nouvelleDateLimite);
        verify(journalAuditService).tracer(eq(direction), eq("DEROGATION_SAISIE_NOTES"), eq("Evaluation"), eq(evaluationId),
                any(), any());
    }
}
