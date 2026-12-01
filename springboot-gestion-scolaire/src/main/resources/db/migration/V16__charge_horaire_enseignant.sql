-- ----------------------------------------------------------------------------
-- Charge horaire hebdomadaire maximale contractuelle d'un enseignant (optionnelle) :
-- permet de contrôler automatiquement la surcharge lors d'une affectation - cf. CLS-06.
-- ----------------------------------------------------------------------------
ALTER TABLE enseignant
    ADD COLUMN volume_horaire_max NUMERIC(4,1) NULL;
