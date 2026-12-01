-- ----------------------------------------------------------------------------
-- Nom de fichier original du document justificatif d'une sortie d'élève
-- (le chemin de stockage réel est déjà porté par sortie_eleve.document_justificatif).
-- ----------------------------------------------------------------------------
ALTER TABLE sortie_eleve
    ADD COLUMN nom_fichier_original VARCHAR(255) NULL;
