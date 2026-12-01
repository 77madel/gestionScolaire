-- ----------------------------------------------------------------------------
-- Dérogation exceptionnelle de date limite de saisie des notes, accordée par la
-- direction pour une évaluation précise (sans modifier la date limite globale de
-- la période, qui concerne toutes les classes/matières) - cf. NOT-05.
-- ----------------------------------------------------------------------------
ALTER TABLE evaluation
    ADD COLUMN date_limite_derogation DATE;
