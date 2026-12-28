package com.gestionscolaire.service.impl;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Evaluation;
import com.gestionscolaire.model.Note;
import com.gestionscolaire.model.Periode;
import com.gestionscolaire.model.enums.TypeEvaluation;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.EvaluationRepository;
import com.gestionscolaire.repository.NoteRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.NoteService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * La saisie des notes est bloquée après la date limite de la période, sauf dérogation
 * exceptionnelle accordée par la direction sur une évaluation précise - cf. règle de
 * gestion NOT-05 (EvaluationService.accorderDerogation, réservé à ADMIN/RESPONSABLE_PEDAGOGIQUE).
 */
@Service
@RequiredArgsConstructor
@Transactional
public class NoteServiceImpl implements NoteService {

    private final NoteRepository noteRepository;
    private final EtablissementRepository etablissementRepository;
    private final EvaluationRepository evaluationRepository;
    private final SecurityService securityService;
    private final com.gestionscolaire.regles.ReglesCycleResolver reglesCycleResolver;

    @Override
    public Note saisir(Note note) {
        verifierPeriodeOuverte(note);
        verifierAffectation(note);
        verifierValeur(note);
        return noteRepository.save(note);
    }

    @Override
    public Note update(UUID id, Note note) {
        Note existante = findById(id);
        verifierPeriodeOuverte(existante);
        // L'enseignant doit être affecté à la classe/matière de l'évaluation d'origine ET à celle
        // de la nouvelle note (sinon il pourrait réutiliser l'id d'une note d'un autre enseignant) - cf. NOT-01.
        verifierAffectation(existante);
        verifierAffectation(note);
        verifierValeur(note);
        note.setId(id);
        return noteRepository.save(note);
    }

    /** Une note ne peut pas dépasser le barème de son évaluation (0 est déjà exclu par @PositiveOrZero côté DTO). */
    private void verifierValeur(Note note) {
        BigDecimal valeur = note.getValeur();
        BigDecimal bareme = note.getEvaluation() != null ? note.getEvaluation().getBareme() : null;
        if (valeur == null || bareme == null) {
            return;
        }
        if (valeur.compareTo(bareme) > 0) {
            throw new RegleGestionException("La note (" + valeur + ") ne peut pas dépasser le barème de l'évaluation (" + bareme + ").");
        }
    }

    private void verifierAffectation(Note note) {
        Evaluation evaluation = note.getEvaluation();
        securityService.verifierEnseignantAffecte(
                evaluation != null && evaluation.getEnseignant() != null ? evaluation.getEnseignant().getId() : null,
                evaluation != null && evaluation.getClasse() != null ? evaluation.getClasse().getId() : null,
                evaluation != null && evaluation.getMatiere() != null ? evaluation.getMatiere().getId() : null);
    }

    /**
     * Une dérogation accordée par la direction pour CETTE évaluation (cf. EvaluationService.accorderDerogation)
     * remplace la date limite de la période, sans affecter les autres évaluations de la période - cf. NOT-05.
     */
    private void verifierPeriodeOuverte(Note note) {
        Evaluation evaluation = note.getEvaluation();
        Periode periode = evaluation.getPeriode();
        LocalDate dateLimite = evaluation.getDateLimiteDerogation() != null
                ? evaluation.getDateLimiteDerogation()
                : periode.getDateLimiteSaisieNotes();
        if (dateLimite != null && LocalDate.now().isAfter(dateLimite)) {
            throw new RegleGestionException(
                    "La date limite de saisie des notes pour cette période est dépassée. "
                            + "Un déverrouillage explicite de la direction est requis.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Note findById(UUID id) {
        Note note = noteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Note", id));
        securityService.verifierMemeEtablissement(note.getEtablissementId());
        return note;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Note> findByEvaluation(UUID evaluationId) {
        Evaluation evaluation = evaluationRepository.findById(evaluationId)
                .orElseThrow(() -> new ResourceNotFoundException("Évaluation", evaluationId));
        securityService.verifierMemeEtablissement(evaluation.getEtablissementId());
        // Un enseignant ne voit les notes d'une évaluation que s'il est affecté à la classe/
        // matière concernée - "ses élèves" au sens de la matrice de rôles, pas toute l'école.
        securityService.verifierEnseignantAffecte(
                evaluation.getClasse() != null ? evaluation.getClasse().getId() : null,
                evaluation.getMatiere() != null ? evaluation.getMatiere().getId() : null);
        return noteRepository.findByEvaluationId(evaluationId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Note> findByEleve(UUID eleveId) {
        return noteRepository.findByEleveIdAndEtablissementId(eleveId, TenantContext.get());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Note> findByEleve(UUID eleveId, Pageable pageable) {
        return noteRepository.findByEleveIdAndEtablissementId(eleveId, TenantContext.get(), pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Note> findByEleveMatierePeriode(UUID eleveId, UUID matiereId, UUID periodeId) {
        return noteRepository.findByEleveMatierePeriode(eleveId, matiereId, periodeId);
    }

    /**
     * Moyenne d'un élève dans une matière/période : chaque évaluation est normalisée
     * sur l'échelle du cycle de sa classe (sur 20, ou sur 10 en 1er cycle du fondamental) puis pondérée par SON PROPRE coefficient (Devoir/Composition/Examen
     * ne comptent plus à égalité - cf. correctif V4, la version précédente faisait
     * une simple moyenne arithmétique qui ignorait totalement ce poids), multiplié
     * par le poids Devoir/Examen configuré par l'établissement (cf. paramétrage bulletin).
     */
    @Override
    @Transactional(readOnly = true)
    public BigDecimal moyenneMatiere(UUID eleveId, UUID matiereId, UUID periodeId) {
        List<Note> notes = noteRepository.findByEleveMatierePeriode(eleveId, matiereId, periodeId);
        if (notes.isEmpty()) {
            return null;
        }
        Etablissement etablissement = etablissementRepository.findById(TenantContext.get()).orElse(null);
        BigDecimal sommePonderee = BigDecimal.ZERO;
        BigDecimal sommeCoefficients = BigDecimal.ZERO;
        for (Note note : notes) {
            BigDecimal bareme = note.getEvaluation().getBareme();
            BigDecimal coefficient = note.getEvaluation().getCoefficient().multiply(poidsType(note.getEvaluation().getTypeEvaluation(), etablissement));
            BigDecimal normalisee = reglesCycleResolver.pour(note.getEvaluation().getClasse())
                    .normaliser(note.getValeur(), bareme);
            sommePonderee = sommePonderee.add(normalisee.multiply(coefficient));
            sommeCoefficients = sommeCoefficients.add(coefficient);
        }
        if (sommeCoefficients.compareTo(BigDecimal.ZERO) == 0) {
            return null;
        }
        return sommePonderee.divide(sommeCoefficients, 2, RoundingMode.HALF_UP);
    }

    /** Poids établissement d'un type d'évaluation (Devoir/Examen) ; neutre (1) si non configuré ou pour les autres types. */
    private BigDecimal poidsType(TypeEvaluation type, Etablissement etablissement) {
        if (etablissement == null || type == null) {
            return BigDecimal.ONE;
        }
        if (type == TypeEvaluation.DEVOIR && etablissement.getBulletinCoefDevoir() != null) {
            return etablissement.getBulletinCoefDevoir();
        }
        if (type == TypeEvaluation.EXAMEN && etablissement.getBulletinCoefExamen() != null) {
            return etablissement.getBulletinCoefExamen();
        }
        return BigDecimal.ONE;
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        noteRepository.deleteById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Note> findSupprimes() {
        return noteRepository.findSupprimes(TenantContext.get());
    }

    @Override
    public Note restaurer(UUID id) {
        if (noteRepository.restaurer(id, TenantContext.get()) == 0) {
            throw new ResourceNotFoundException("Note", id);
        }
        return findById(id);
    }
}
