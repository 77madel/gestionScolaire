package com.gestionscolaire.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Evaluation;
import com.gestionscolaire.model.Matiere;
import com.gestionscolaire.model.Note;
import com.gestionscolaire.model.Periode;
import com.gestionscolaire.repository.EvaluationRepository;
import com.gestionscolaire.repository.NoteRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.impl.NoteServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Vérifie que la saisie est bloquée après la date limite de la période - cf. NOT-05. */
@ExtendWith(MockitoExtension.class)
class NoteServiceImplTest {

    @Mock
    private NoteRepository noteRepository;

    @Mock
    private EvaluationRepository evaluationRepository;

    @Mock
    private SecurityService securityService;

    @Mock
    private com.gestionscolaire.repository.ReglageBulletinRepository reglageRepository;

    @org.junit.jupiter.api.BeforeEach
    void reglagesDeDepart() {
        org.mockito.Mockito.lenient().when(reglageRepository.de(org.mockito.ArgumentMatchers.any())).thenReturn(new com.gestionscolaire.model.ReglageBulletin());
    }

    /** Vraies règles par cycle (pas de mock) : le calcul testé est celui de production. */
    @org.mockito.Spy
    private com.gestionscolaire.regles.ReglesCycleResolver reglesCycleResolver = com.gestionscolaire.regles.ReglesCycleResolver.parDefaut();

    @InjectMocks
    private NoteServiceImpl noteService;

    @AfterEach
    void nettoyerTenantContext() {
        TenantContext.clear();
    }

    @Test
    void saisir_devraitEchouer_siDateLimiteDepassee() {
        Periode periodeFermee = Periode.builder()
                .dateLimiteSaisieNotes(LocalDate.now().minusDays(1))
                .build();
        Evaluation evaluation = Evaluation.builder().periode(periodeFermee).build();
        Note note = Note.builder().evaluation(evaluation).valeur(new BigDecimal("15.00")).build();

        assertThatThrownBy(() -> noteService.saisir(note))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("date limite");
    }

    @Test
    void saisir_devraitReussir_siPeriodeEncoreOuverte() {
        Periode periodeOuverte = Periode.builder()
                .dateLimiteSaisieNotes(LocalDate.now().plusDays(5))
                .build();
        Evaluation evaluation = Evaluation.builder().periode(periodeOuverte).build();
        Note note = Note.builder().evaluation(evaluation).valeur(new BigDecimal("15.00")).build();

        when(noteRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var resultat = noteService.saisir(note);

        org.assertj.core.api.Assertions.assertThat(resultat.getValeur()).isEqualByComparingTo("15.00");
    }

    @Test
    void saisir_devraitPropagerLException_siEnseignantNonAffecteALaClasseOuLaMatiere() {
        Periode periodeOuverte = Periode.builder().dateLimiteSaisieNotes(LocalDate.now().plusDays(5)).build();
        Enseignant enseignant = new Enseignant();
        enseignant.setId(UUID.randomUUID());
        Classe classe = new Classe();
        classe.setId(UUID.randomUUID());
        Matiere matiere = new Matiere();
        matiere.setId(UUID.randomUUID());
        Evaluation evaluation = Evaluation.builder()
                .periode(periodeOuverte).enseignant(enseignant).classe(classe).matiere(matiere).build();
        Note note = Note.builder().evaluation(evaluation).valeur(new BigDecimal("15.00")).build();

        doThrow(new AccessDeniedException("Vous n'êtes pas affecté à cette classe pour cette matière."))
                .when(securityService).verifierEnseignantAffecte(eq(enseignant.getId()), eq(classe.getId()), eq(matiere.getId()));

        assertThatThrownBy(() -> noteService.saisir(note)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void saisir_devraitReussir_siPeriodeFermeeMaisDerogationEncoreValide() {
        Periode periodeFermee = Periode.builder().dateLimiteSaisieNotes(LocalDate.now().minusDays(1)).build();
        Evaluation evaluation = Evaluation.builder()
                .periode(periodeFermee).dateLimiteDerogation(LocalDate.now().plusDays(2)).build();
        Note note = Note.builder().evaluation(evaluation).valeur(new BigDecimal("15.00")).build();

        when(noteRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var resultat = noteService.saisir(note);

        org.assertj.core.api.Assertions.assertThat(resultat.getValeur()).isEqualByComparingTo("15.00");
    }

    @Test
    void saisir_devraitEchouer_siDerogationElleMemeDepassee() {
        Periode periodeFermee = Periode.builder().dateLimiteSaisieNotes(LocalDate.now().minusDays(10)).build();
        Evaluation evaluation = Evaluation.builder()
                .periode(periodeFermee).dateLimiteDerogation(LocalDate.now().minusDays(1)).build();
        Note note = Note.builder().evaluation(evaluation).valeur(new BigDecimal("15.00")).build();

        assertThatThrownBy(() -> noteService.saisir(note))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("date limite");
    }

    @Test
    void restaurer_devraitRendreLaNoteDeNouveauVisible() {
        UUID etablissementId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        TenantContext.set(etablissementId);
        Note note = Note.builder().valeur(new BigDecimal("15.00")).build();
        note.setId(id);
        note.setEtablissementId(etablissementId);
        when(noteRepository.restaurer(id, etablissementId)).thenReturn(1);
        when(noteRepository.findById(id)).thenReturn(Optional.of(note));

        Note restauree = noteService.restaurer(id);

        org.assertj.core.api.Assertions.assertThat(restauree.getId()).isEqualTo(id);
    }

    @Test
    void restaurer_devraitEchouer_siAucuneNoteNAEteModifiee() {
        UUID etablissementId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        TenantContext.set(etablissementId);
        when(noteRepository.restaurer(id, etablissementId)).thenReturn(0);

        assertThatThrownBy(() -> noteService.restaurer(id))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void findByEvaluation_devraitPropagerLException_siEnseignantNonAffecteALaClasseOuLaMatiere() {
        UUID evaluationId = UUID.randomUUID();
        Classe classe = new Classe();
        classe.setId(UUID.randomUUID());
        Matiere matiere = new Matiere();
        matiere.setId(UUID.randomUUID());
        Evaluation evaluation = Evaluation.builder().id(evaluationId).classe(classe).matiere(matiere).build();
        when(evaluationRepository.findById(evaluationId)).thenReturn(Optional.of(evaluation));
        doThrow(new AccessDeniedException("Vous n'êtes pas affecté à cette classe pour cette matière."))
                .when(securityService).verifierEnseignantAffecte(eq(classe.getId()), eq(matiere.getId()));

        assertThatThrownBy(() -> noteService.findByEvaluation(evaluationId)).isInstanceOf(AccessDeniedException.class);
        verify(noteRepository, org.mockito.Mockito.never()).findByEvaluationId(any());
    }

    @Test
    void findByEvaluation_devraitReussir_siAucuneRestrictionLevee() {
        UUID evaluationId = UUID.randomUUID();
        Classe classe = new Classe();
        classe.setId(UUID.randomUUID());
        Matiere matiere = new Matiere();
        matiere.setId(UUID.randomUUID());
        Evaluation evaluation = Evaluation.builder().id(evaluationId).classe(classe).matiere(matiere).build();
        when(evaluationRepository.findById(evaluationId)).thenReturn(Optional.of(evaluation));
        when(noteRepository.findByEvaluationId(evaluationId)).thenReturn(List.of());

        assertThat(noteService.findByEvaluation(evaluationId)).isEmpty();
    }
}
