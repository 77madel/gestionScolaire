-- Étape 7 du plan "profils d'établissement" : le délai de déconnexion pour inactivité, codé en
-- dur à 3 minutes dans l'interface, devient un réglage de l'établissement. La valeur actuelle (3)
-- est conservée par défaut ; le plan conseille 15 minutes.
ALTER TABLE etablissement ADD COLUMN delai_inactivite_minutes INTEGER NOT NULL DEFAULT 3;
ALTER TABLE etablissement ADD CONSTRAINT ck_etablissement_delai_inactivite
    CHECK (delai_inactivite_minutes BETWEEN 1 AND 240);
