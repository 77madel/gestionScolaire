package com.gestionscolaire.service;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.model.Note;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface NoteService {

    /** Saisit une note ; refuse la saisie si la période est verrouillée - cf. NOT-05. */
    Note saisir(Note note);

    Note update(UUID id, Note note);

    Note findById(UUID id);

    List<Note> findByEvaluation(UUID evaluationId);

    List<Note> findByEleve(UUID eleveId);
    Page<Note> findByEleve(UUID eleveId, Pageable pageable);

    /** Moyenne d'un élève dans une matière pour une période, en tenant compte des coefficients d'évaluation. */
    BigDecimal moyenneMatiere(UUID eleveId, UUID matiereId, UUID periodeId);

    /** Notes individuelles d'un élève dans une matière pour une période - utilisé pour le détail affiché sur le bulletin (cf. NOT-07). */
    List<Note> findByEleveMatierePeriode(UUID eleveId, UUID matiereId, UUID periodeId);

    void deleteById(UUID id);

    /** Notes soft-supprimées de l'établissement courant - cf. plan "Soft-delete". */
    List<Note> findSupprimes();

    /** Annule une suppression : la note redevient visible normalement. */
    Note restaurer(UUID id);
}
