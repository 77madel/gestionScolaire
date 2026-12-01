-- ----------------------------------------------------------------------------
-- Compteur du nombre de redoublements de l'élève sur l'ensemble de sa scolarité
-- dans l'établissement - incrémenté automatiquement quand une réinscription de
-- type REDOUBLEMENT est validée (cf. InscriptionServiceImpl.validerInscription).
-- ----------------------------------------------------------------------------
ALTER TABLE eleve
    ADD COLUMN nombre_redoublements INTEGER NOT NULL DEFAULT 0;
