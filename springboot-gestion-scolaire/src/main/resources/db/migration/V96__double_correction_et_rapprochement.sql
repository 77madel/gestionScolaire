-- Double correction d'une épreuve (EF-EVA-10) : une seconde personne note les copies sans voir la première note.
ALTER TABLE univ_reglage_evaluation
    ADD COLUMN ecart_correcteurs NUMERIC(4, 2) NOT NULL DEFAULT 3,
    ADD CONSTRAINT ck_univ_reglage_evaluation_ecart CHECK (ecart_correcteurs BETWEEN 0 AND 20);

CREATE TABLE univ_double_correction (
    evaluation_id    UUID PRIMARY KEY REFERENCES univ_evaluation (id) ON DELETE CASCADE,
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    correcteur_id    UUID NOT NULL REFERENCES enseignant (id)
);
CREATE INDEX idx_univ_double_correction_correcteur ON univ_double_correction (correcteur_id);

-- premiere et finale : la note d'avant et celle retenue, une fois les deux notes harmonisées.
CREATE TABLE univ_seconde_note (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    evaluation_id    UUID NOT NULL REFERENCES univ_double_correction (evaluation_id),
    inscription_id   UUID NOT NULL REFERENCES univ_inscription (id),
    valeur           NUMERIC(5, 2) NOT NULL CHECK (valeur >= 0),
    saisie_par_id    UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    saisie_le        TIMESTAMP NOT NULL,
    premiere         NUMERIC(5, 2),
    finale           NUMERIC(5, 2),
    harmonisee_par_id UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    harmonisee_le    TIMESTAMP,
    CONSTRAINT uk_univ_seconde_note UNIQUE (evaluation_id, inscription_id),
    CONSTRAINT ck_univ_seconde_note_harmonisee CHECK ((finale IS NULL) = (premiere IS NULL) AND (finale IS NULL) = (harmonisee_le IS NULL))
);

-- Le relevé de la banque se compare aux reçus comme celui de l'opérateur mobile. libelle : le motif du virement.
ALTER TABLE univ_paiement_mobile
    ADD COLUMN canal   VARCHAR(10) NOT NULL DEFAULT 'MOBILE',
    ADD COLUMN libelle VARCHAR(200),
    ADD CONSTRAINT ck_univ_paiement_mobile_canal CHECK (canal IN ('MOBILE', 'BANQUE')),
    DROP CONSTRAINT uq_univ_paiement_mobile,
    ADD CONSTRAINT uq_univ_paiement_mobile UNIQUE (etablissement_id, canal, reference);

-- Un compte limité à une formation ne tient que les secondes notes de celle-ci.
DO $$
BEGIN
    EXECUTE 'CREATE OR REPLACE VIEW univ_localisation AS ' || rtrim(pg_get_viewdef('univ_localisation'::regclass), '; ' || chr(10))
        || ' UNION ALL SELECT x.id, i.formation_id FROM univ_seconde_note x JOIN univ_inscription i ON i.id = x.inscription_id';
END $$;
