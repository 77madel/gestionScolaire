-- ============================================================================
-- V56 : cycle d'enseignement de chaque niveau et profil de chaque établissement
-- (étape 1 du plan "profils d'établissement").
--
-- 1. niveau.cycle (texte libre, ex. "Superieur", "Lycée") est renommé cycle_libelle et conservé.
--    Une nouvelle colonne niveau.cycle (FONDAMENTAL_1 | FONDAMENTAL_2 | SECONDAIRE | UNIVERSITE)
--    est déduite d'abord de cet ancien texte, puis du libellé du niveau.
-- 2. etablissement.profil (FONDAMENTAL | SECONDAIRE | FONDAMENTAL_SECONDAIRE | UNIVERSITE) est
--    déduit des cycles de ses niveaux.
-- 3. Rien n'est deviné en silence : chaque cas non reconnu ou incohérent reçoit une valeur
--    provisoire (pour que l'application continue de démarrer) ET une ligne dans
--    migration_cycle_ambiguite, à trancher par l'administration. À consulter après déploiement :
--      SELECT * FROM migration_cycle_ambiguite ORDER BY etablissement_id, type;
-- ============================================================================

CREATE TABLE migration_cycle_ambiguite (
    id               BIGSERIAL PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    niveau_id        UUID REFERENCES niveau (id) ON DELETE CASCADE,
    type             VARCHAR(40) NOT NULL,
    detail           TEXT NOT NULL,
    valeur_retenue   VARCHAR(30) NOT NULL,
    date_detection   TIMESTAMP NOT NULL DEFAULT now()
);

-- ---------------------------------------------------------------------------
-- 1. Cycle des niveaux
-- ---------------------------------------------------------------------------
ALTER TABLE niveau RENAME COLUMN cycle TO cycle_libelle;
ALTER TABLE niveau ADD COLUMN cycle VARCHAR(20);

-- Texte normalisé (minuscules, sans accents) pour les comparaisons.
CREATE TEMPORARY TABLE niveau_normalise ON COMMIT DROP AS
SELECT id,
       etablissement_id,
       libelle,
       cycle_libelle,
       translate(lower(coalesce(cycle_libelle, '')), 'éèêëàâäîïôöûüùç', 'eeeeaaaiioouuuc') AS c,
       translate(lower(trim(libelle)), 'éèêëàâäîïôöûüùç', 'eeeeaaaiioouuuc')               AS l
FROM niveau;

-- 1.a Depuis l'ancien texte libre du cycle.
UPDATE niveau n SET cycle = CASE
        WHEN nn.c ~ '(sup|univ|licence|master|lmd|doctorat)'                    THEN 'UNIVERSITE'
        WHEN nn.c ~ '(lycee|secondaire|seconde cycle du secondaire)'            THEN 'SECONDAIRE'
        WHEN nn.c ~ '(college|second cycle|2nd cycle|2e cycle|fondamental 2|f2)' THEN 'FONDAMENTAL_2'
        WHEN nn.c ~ '(primaire|premier cycle|1er cycle|fondamental 1|f1|elementaire)' THEN 'FONDAMENTAL_1'
    END
FROM niveau_normalise nn
WHERE nn.id = n.id;

-- 1.b Sinon, depuis le libellé du niveau (1re..6e, 7e..9e, 10e/11e/12e/Terminale, L1/M1/Licence...).
UPDATE niveau n SET cycle = CASE
        WHEN nn.l ~ '(licence|master|doctorat|^l ?[1-3]\M|^m ?[12]\M|^s[1-6]\M|bts|dut)'      THEN 'UNIVERSITE'
        WHEN nn.l ~ '(terminale|^tle\M|^(10|11|12) ?(e|eme|ieme)\M)' THEN 'SECONDAIRE'
        WHEN nn.l ~ '^[7-9] ?(e|eme|ieme)\M'                                                THEN 'FONDAMENTAL_2'
        WHEN nn.l ~ '^([1-6] ?(e|eme|ieme|ere|re)\M|cp|ce ?[12]|cm ?[12])'                  THEN 'FONDAMENTAL_1'
    END
FROM niveau_normalise nn
WHERE nn.id = n.id AND n.cycle IS NULL;

-- 1.c Non reconnus : cycle majoritaire de l'établissement, sinon SECONDAIRE ; tracé à trancher.
CREATE TEMPORARY TABLE niveau_non_reconnu ON COMMIT DROP AS
SELECT id FROM niveau WHERE cycle IS NULL;

WITH majoritaire AS (
    SELECT DISTINCT ON (etablissement_id) etablissement_id, cycle
    FROM niveau
    WHERE cycle IS NOT NULL
    GROUP BY etablissement_id, cycle
    ORDER BY etablissement_id, count(*) DESC, cycle
)
UPDATE niveau n
SET cycle = coalesce((SELECT m.cycle FROM majoritaire m WHERE m.etablissement_id = n.etablissement_id), 'SECONDAIRE')
WHERE n.cycle IS NULL;

INSERT INTO migration_cycle_ambiguite (etablissement_id, niveau_id, type, detail, valeur_retenue)
SELECT n.etablissement_id, n.id, 'NIVEAU_NON_RECONNU',
       'Niveau "' || n.libelle || '" (ancien cycle : ' || coalesce('"' || n.cycle_libelle || '"', 'aucun')
           || ') : cycle non reconnu, valeur provisoire à trancher.',
       n.cycle
FROM niveau n
JOIN niveau_non_reconnu r ON r.id = n.id;

ALTER TABLE niveau ALTER COLUMN cycle SET NOT NULL;
ALTER TABLE niveau ADD CONSTRAINT ck_niveau_cycle
    CHECK (cycle IN ('FONDAMENTAL_1', 'FONDAMENTAL_2', 'SECONDAIRE', 'UNIVERSITE'));

-- ---------------------------------------------------------------------------
-- 2. Profil des établissements
-- ---------------------------------------------------------------------------
ALTER TABLE etablissement ADD COLUMN profil VARCHAR(30);

WITH cycles AS (
    SELECT e.id,
           bool_or(n.cycle = 'UNIVERSITE')                       AS a_univ,
           bool_or(n.cycle IN ('FONDAMENTAL_1', 'FONDAMENTAL_2')) AS a_fond,
           bool_or(n.cycle = 'SECONDAIRE')                       AS a_sec,
           count(n.id)                                           AS nb_niveaux,
           count(n.id) FILTER (WHERE n.cycle = 'UNIVERSITE')     AS nb_univ
    FROM etablissement e
    LEFT JOIN niveau n ON n.etablissement_id = e.id
    GROUP BY e.id
)
UPDATE etablissement e SET profil = CASE
        WHEN c.nb_niveaux = 0                                  THEN 'FONDAMENTAL_SECONDAIRE'
        WHEN c.a_univ AND c.nb_univ * 2 >= c.nb_niveaux        THEN 'UNIVERSITE'
        WHEN c.a_fond AND c.a_sec                              THEN 'FONDAMENTAL_SECONDAIRE'
        WHEN c.a_fond                                          THEN 'FONDAMENTAL'
        WHEN c.a_sec                                           THEN 'SECONDAIRE'
        ELSE 'FONDAMENTAL_SECONDAIRE'
    END
FROM cycles c
WHERE c.id = e.id;

-- Établissement sans aucun niveau : profil provisoire le plus large hors université.
INSERT INTO migration_cycle_ambiguite (etablissement_id, type, detail, valeur_retenue)
SELECT e.id, 'ETABLISSEMENT_SANS_NIVEAU',
       'Établissement "' || e.nom || '" sans aucun niveau : profil provisoire, à confirmer.', e.profil
FROM etablissement e
WHERE NOT EXISTS (SELECT 1 FROM niveau n WHERE n.etablissement_id = e.id);

-- Université mélangée à d'autres cycles : interdit par le nouveau modèle, à trancher.
INSERT INTO migration_cycle_ambiguite (etablissement_id, type, detail, valeur_retenue)
SELECT e.id, 'MELANGE_UNIVERSITE_ET_AUTRE',
       'Établissement "' || e.nom || '" : niveaux universitaires ET non universitaires ('
           || string_agg(DISTINCT n.cycle, ', ') || '). Profil provisoire, niveaux à reclasser.',
       e.profil
FROM etablissement e
JOIN niveau n ON n.etablissement_id = e.id
GROUP BY e.id, e.nom, e.profil
HAVING bool_or(n.cycle = 'UNIVERSITE') AND bool_or(n.cycle <> 'UNIVERSITE');

ALTER TABLE etablissement ALTER COLUMN profil SET NOT NULL;
ALTER TABLE etablissement ADD CONSTRAINT ck_etablissement_profil
    CHECK (profil IN ('FONDAMENTAL', 'SECONDAIRE', 'FONDAMENTAL_SECONDAIRE', 'UNIVERSITE'));
