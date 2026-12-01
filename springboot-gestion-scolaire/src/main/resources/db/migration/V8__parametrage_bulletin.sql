-- ----------------------------------------------------------------------------
-- Paramétrage du calcul des bulletins, propre à l'établissement :
-- - nombre de décimales d'arrondi de la moyenne générale ;
-- - affichage (ou non) du rang et du taux d'assiduité sur le bulletin ;
-- - seuils de mentions automatiques (félicitations/encouragements/avertissement),
--   qui remplissent automatiquement la décision du conseil à la génération.
-- ----------------------------------------------------------------------------
ALTER TABLE etablissement
    ADD COLUMN bulletin_decimales_moyenne   SMALLINT     NOT NULL DEFAULT 2,
    ADD COLUMN bulletin_afficher_rang       BOOLEAN      NOT NULL DEFAULT TRUE,
    ADD COLUMN bulletin_afficher_assiduite  BOOLEAN      NOT NULL DEFAULT TRUE,
    ADD COLUMN bulletin_seuil_felicitations NUMERIC(4,2) NULL,
    ADD COLUMN bulletin_seuil_encouragements NUMERIC(4,2) NULL,
    ADD COLUMN bulletin_seuil_avertissement NUMERIC(4,2) NULL;
