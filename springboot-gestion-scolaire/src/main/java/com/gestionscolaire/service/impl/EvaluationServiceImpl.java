package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Evaluation;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.EvaluationRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.EvaluationService;
import com.gestionscolaire.service.JournalAuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class EvaluationServiceImpl implements EvaluationService {

    private final EvaluationRepository evaluationRepository;
    private final SecurityService securityService;
    private final UtilisateurRepository utilisateurRepository;
    private final JournalAuditService journalAuditService;
    private final com.gestionscolaire.regles.ReglesCycleResolver reglesCycleResolver;

    @Override
    public Evaluation create(Evaluation evaluation) {
        verifierAffectation(evaluation);
        verifierDateDansPeriode(evaluation);
        verifierBareme(evaluation);
        return evaluationRepository.save(evaluation);
    }

    @Override
    public Evaluation update(UUID id, Evaluation evaluation) {
        Evaluation existante = findById(id);
        // L'enseignant doit être affecté à la classe/matière d'origine ET à celle du nouveau contenu
        // (sinon il pourrait réutiliser l'id d'une évaluation d'un autre enseignant) - cf. NOT-01.
        verifierAffectation(existante);
        verifierAffectation(evaluation);
        verifierDateDansPeriode(evaluation);
        verifierBareme(evaluation);
        evaluation.setId(id);
        // Une dérogation déjà accordée par la direction n'est jamais effacée par une modification
        // ordinaire de l'évaluation (seul accorderDerogation() la fait évoluer) - cf. NOT-05.
        evaluation.setDateLimiteDerogation(existante.getDateLimiteDerogation());
        return evaluationRepository.save(evaluation);
    }

    private void verifierAffectation(Evaluation evaluation) {
        securityService.verifierEnseignantAffecte(
                evaluation.getEnseignant() != null ? evaluation.getEnseignant().getId() : null,
                evaluation.getClasse() != null ? evaluation.getClasse().getId() : null,
                evaluation.getMatiere() != null ? evaluation.getMatiere().getId() : null);
    }

    /** Le barème ne dépasse pas la note maximale du cycle de la classe (10 en 1er cycle du fondamental). */
    private void verifierBareme(Evaluation evaluation) {
        reglesCycleResolver.pour(evaluation.getClasse()).verifierBaremeEvaluation(evaluation.getBareme());
    }

    /** La date de l'évaluation doit tomber dans la période à laquelle elle est rattachée. */
    private void verifierDateDansPeriode(Evaluation evaluation) {
        if (evaluation.getDate() == null || evaluation.getPeriode() == null) {
            return;
        }
        LocalDate dateDebut = evaluation.getPeriode().getDateDebut();
        LocalDate dateFin = evaluation.getPeriode().getDateFin();
        if (dateDebut != null && dateFin != null
                && (evaluation.getDate().isBefore(dateDebut) || evaluation.getDate().isAfter(dateFin))) {
            throw new RegleGestionException("La date de l'évaluation doit être comprise dans les dates de la période (du "
                    + dateDebut + " au " + dateFin + ").");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Evaluation findById(UUID id) {
        Evaluation evaluation = evaluationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Évaluation", id));
        securityService.verifierMemeEtablissement(evaluation.getEtablissementId());
        return evaluation;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Evaluation> findByClasseEtPeriode(UUID classeId, UUID periodeId) {
        return evaluationRepository.findByClasseIdAndPeriodeIdAndEtablissementId(classeId, periodeId, TenantContext.get());
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        evaluationRepository.deleteById(id);
    }

    @Override
    public Evaluation accorderDerogation(UUID evaluationId, LocalDate nouvelleDateLimite, UUID utilisateurId, String motif) {
        if (nouvelleDateLimite == null) {
            throw new RegleGestionException("La nouvelle date limite est obligatoire.");
        }
        Evaluation evaluation = findById(evaluationId);

        String ancienneValeur = evaluation.getDateLimiteDerogation() != null
                ? evaluation.getDateLimiteDerogation().toString() : "aucune dérogation";
        String nouvelleValeur = nouvelleDateLimite + (motif != null && !motif.isBlank() ? " (motif : " + motif + ")" : "");

        evaluation.setDateLimiteDerogation(nouvelleDateLimite);
        Evaluation sauvegardee = evaluationRepository.save(evaluation);

        Utilisateur auteur = utilisateurId != null ? utilisateurRepository.findById(utilisateurId).orElse(null) : null;
        journalAuditService.tracer(auteur, "DEROGATION_SAISIE_NOTES", "Evaluation", evaluationId, ancienneValeur, nouvelleValeur);

        return sauvegardee;
    }
}
