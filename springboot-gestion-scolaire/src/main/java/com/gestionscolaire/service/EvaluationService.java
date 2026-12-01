package com.gestionscolaire.service;

import com.gestionscolaire.model.Evaluation;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface EvaluationService {
    Evaluation create(Evaluation evaluation);
    Evaluation update(UUID id, Evaluation evaluation);
    Evaluation findById(UUID id);
    List<Evaluation> findByClasseEtPeriode(UUID classeId, UUID periodeId);
    void deleteById(UUID id);

    /**
     * Accorde une dérogation exceptionnelle de date limite de saisie pour cette évaluation précise
     * (sans toucher à la date limite globale de la période) ; tracée dans le journal d'audit - cf. NOT-05.
     * Réservée à la direction (ADMIN/RESPONSABLE_PEDAGOGIQUE) au niveau de la route.
     */
    Evaluation accorderDerogation(UUID evaluationId, LocalDate nouvelleDateLimite, UUID utilisateurId, String motif);
}
