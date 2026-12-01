-- ----------------------------------------------------------------------------
-- Seuils d'alerte d'assiduité paramétrables par l'établissement : nombre
-- d'absences/retards non justifiés sur une période à partir duquel une alerte
-- est levée pour un élève (ex. 3 absences non justifiées) - cf. ABS-05.
-- ----------------------------------------------------------------------------
ALTER TABLE etablissement
    ADD COLUMN seuil_alerte_absences_non_justifiees INTEGER NOT NULL DEFAULT 3,
    ADD COLUMN seuil_alerte_retards_non_justifies   INTEGER NOT NULL DEFAULT 3;
