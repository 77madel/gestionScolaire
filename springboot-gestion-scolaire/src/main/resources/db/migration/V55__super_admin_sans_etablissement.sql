ALTER TABLE utilisateur ALTER COLUMN etablissement_id DROP NOT NULL;

ALTER TABLE utilisateur DROP CONSTRAINT IF EXISTS ck_utilisateur_etablissement;
ALTER TABLE utilisateur ADD CONSTRAINT ck_utilisateur_etablissement
    CHECK (role = 'SUPER_ADMIN' OR etablissement_id IS NOT NULL);