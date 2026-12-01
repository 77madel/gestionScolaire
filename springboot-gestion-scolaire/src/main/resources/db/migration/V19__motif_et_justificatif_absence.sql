-- ----------------------------------------------------------------------------
-- Catégorisation du motif d'une absence/retard élève (maladie, autorisation,
-- sans motif) et nom de fichier original de la pièce jointe justificative
-- (le chemin de stockage était déjà porté par document_justificatif) - cf. ABS-04.
-- ----------------------------------------------------------------------------
ALTER TABLE absence
    ADD COLUMN type_motif               VARCHAR(20),
    ADD COLUMN nom_fichier_justificatif VARCHAR(255);

ALTER TABLE absence
    ADD CONSTRAINT ck_absence_type_motif CHECK (type_motif IN ('MALADIE', 'AUTORISATION', 'SANS_MOTIF'));
