-- Étape 5 du plan "profils d'établissement" : DEF (fin de 9e) et baccalauréat (Terminale).
--
-- 1. Résultats saisis par l'établissement (un par élève, année scolaire et examen). La décision
--    de fin d'année d'une classe d'examen en dépend : sans résultat, aucun passage.
-- 2. Nouveau motif de sortie ORIENTE_LYCEE : admis au DEF dans un établissement sans lycée.
-- 3. Motif de la sortie proposée sur la décision de fin d'année (DIPLOME, ORIENTE_LYCEE...).

CREATE TABLE resultat_examen (
    id                UUID        NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id  UUID        NOT NULL,
    eleve_id          UUID        NOT NULL,
    annee_scolaire_id UUID        NOT NULL,
    examen            VARCHAR(10) NOT NULL,
    resultat          VARCHAR(10) NOT NULL,
    date_saisie       DATE        NOT NULL,
    CONSTRAINT pk_resultat_examen PRIMARY KEY (id),
    CONSTRAINT uq_resultat_examen UNIQUE (eleve_id, annee_scolaire_id, examen),
    CONSTRAINT ck_resultat_examen_examen CHECK (examen IN ('DEF', 'BAC')),
    CONSTRAINT ck_resultat_examen_resultat CHECK (resultat IN ('ADMIS', 'AJOURNE')),
    CONSTRAINT fk_resultat_examen_etablissement FOREIGN KEY (etablissement_id)
        REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_resultat_examen_eleve FOREIGN KEY (eleve_id)
        REFERENCES eleve (id) ON DELETE CASCADE,
    CONSTRAINT fk_resultat_examen_annee FOREIGN KEY (annee_scolaire_id)
        REFERENCES annee_scolaire (id) ON DELETE CASCADE
);

CREATE INDEX idx_resultat_examen_annee ON resultat_examen (etablissement_id, annee_scolaire_id, examen);

ALTER TABLE sortie_eleve DROP CONSTRAINT ck_sortie_motif;
ALTER TABLE sortie_eleve ADD CONSTRAINT ck_sortie_motif
    CHECK (motif IN ('DIPLOME', 'DEMISSION', 'TRANSFERT', 'EXCLUSION', 'ORIENTE_LYCEE'));

ALTER TABLE decision_fin_annee ADD COLUMN motif_sortie VARCHAR(20);
ALTER TABLE decision_fin_annee ADD CONSTRAINT ck_decision_motif_sortie
    CHECK (motif_sortie IS NULL OR motif_sortie IN ('DIPLOME', 'DEMISSION', 'TRANSFERT', 'EXCLUSION', 'ORIENTE_LYCEE'));
