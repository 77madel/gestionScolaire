-- ----------------------------------------------------------------------------
-- Motif facultatif accompagnant un dossier d'inscription marqué INCOMPLET ou
-- REJETE par l'administration - cf. INS-06.
-- ----------------------------------------------------------------------------
ALTER TABLE inscription
    ADD COLUMN motif_statut VARCHAR(255) NULL;
