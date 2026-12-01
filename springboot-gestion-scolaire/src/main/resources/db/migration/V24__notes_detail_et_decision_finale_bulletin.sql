-- ----------------------------------------------------------------------------
-- Détail des notes individuelles par matière (en plus de la moyenne déjà
-- affichée), et décision réelle du conseil de classe (passage/redoublement/
-- sortie, en plus de la mention auto-calculée) sur la période finale - cf. NOT-07.
-- ----------------------------------------------------------------------------
ALTER TABLE bulletin_matiere
    ADD COLUMN notes_detail TEXT;

ALTER TABLE bulletin
    ADD COLUMN decision_conseil_finale VARCHAR(255);
