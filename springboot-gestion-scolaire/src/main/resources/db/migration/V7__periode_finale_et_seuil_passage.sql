-- ----------------------------------------------------------------------------
-- Base pour la proposition automatique de fin d'année (INS-09) :
-- - une période peut être marquée comme "finale" (celle dont le bulletin
--   sert de base à la décision de passage/redoublement/sortie) ;
-- - l'établissement définit son seuil de passage (moyenne générale /20).
-- ----------------------------------------------------------------------------
ALTER TABLE periode
    ADD COLUMN periode_finale BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE etablissement
    ADD COLUMN seuil_passage NUMERIC(4,2) NOT NULL DEFAULT 10.00;
