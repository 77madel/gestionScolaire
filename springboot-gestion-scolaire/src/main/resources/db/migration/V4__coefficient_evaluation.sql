-- ============================================================================
-- V4__coefficient_evaluation.sql
-- Corrige un défaut de calcul : le type d'évaluation (Devoir/Composition/Examen)
-- n'avait aucun poids réel dans la moyenne de matière - chaque évaluation comptait
-- à égalité. On ajoute un coefficient propre à chaque évaluation, utilisé pour
-- pondérer correctement le calcul de moyenne (cf. NoteServiceImpl.moyenneMatiere).
-- ============================================================================

ALTER TABLE evaluation ADD COLUMN coefficient NUMERIC(3,1) NOT NULL DEFAULT 1.0;

-- Ajuste les évaluations déjà existantes à un poids par défaut cohérent avec
-- la convention usuelle (composition/examen comptent plus qu'un devoir).
UPDATE evaluation SET coefficient = 1.0 WHERE type_evaluation = 'DEVOIR';
UPDATE evaluation SET coefficient = 2.0 WHERE type_evaluation = 'COMPOSITION';
UPDATE evaluation SET coefficient = 3.0 WHERE type_evaluation = 'EXAMEN';
