-- Espace université : prérequis entre UE (EF-MAQ-05), programme détaillé des EC (EF-MAQ-09), équivalences (EF-ADM-10, RG-EVA-05).

-- L'UE demande d'avoir acquis l'autre, d'un semestre précédent de la même maquette.
CREATE TABLE univ_prerequis (
    ue_id     UUID NOT NULL,
    requis_id UUID NOT NULL,
    CONSTRAINT pk_univ_prerequis PRIMARY KEY (ue_id, requis_id),
    CONSTRAINT ck_univ_prerequis CHECK (ue_id <> requis_id),
    CONSTRAINT fk_univ_prerequis_ue FOREIGN KEY (ue_id) REFERENCES univ_ue (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_prerequis_requis FOREIGN KEY (requis_id) REFERENCES univ_ue (id) ON DELETE CASCADE
);
CREATE INDEX idx_univ_prerequis_requis ON univ_prerequis (requis_id);

-- Un prérequis manquant est signalé, ou bloque l'inscription : chaque université choisit, puis chaque formation.
ALTER TABLE univ_reglage_evaluation ADD COLUMN prerequis_bloquants BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE univ_maquette ADD COLUMN prerequis_bloquants BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE univ_inscription ADD COLUMN prerequis_motif VARCHAR(500);
ALTER TABLE univ_inscription ADD COLUMN prerequis_le TIMESTAMP;
ALTER TABLE univ_inscription ADD COLUMN prerequis_par_id UUID;
ALTER TABLE univ_inscription ADD CONSTRAINT fk_univ_inscription_prerequis_par FOREIGN KEY (prerequis_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL;

-- Programme détaillé d'un EC. Il se complète même quand la maquette est validée.
CREATE TABLE univ_syllabus (
    ec_id            UUID NOT NULL,
    etablissement_id UUID NOT NULL,
    objectifs        TEXT,
    plan             TEXT,
    evaluation       TEXT,
    bibliographie    TEXT,
    modifie_le       TIMESTAMP NOT NULL,
    modifie_par_id   UUID,
    CONSTRAINT pk_univ_syllabus PRIMARY KEY (ec_id),
    CONSTRAINT fk_univ_syllabus_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_syllabus_ec FOREIGN KEY (ec_id) REFERENCES univ_ec (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_syllabus_modifie_par FOREIGN KEY (modifie_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_univ_syllabus_etablissement ON univ_syllabus (etablissement_id);

-- Décision qui reconnaît des UE à un étudiant, à partir de l'année de cette inscription.
-- EQUIVALENCE : études faites ailleurs. JURY : UE déjà acquises ici, gardées par un redoublant.
CREATE TABLE univ_equivalence (
    id               UUID NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL,
    inscription_id   UUID NOT NULL,
    nature           VARCHAR(12) NOT NULL,
    origine          VARCHAR(200) NOT NULL,
    reference        VARCHAR(200) NOT NULL,
    decidee_le       DATE NOT NULL,
    commentaire      VARCHAR(500),
    fichier          VARCHAR(255),
    nom_fichier      VARCHAR(255),
    saisie_le        TIMESTAMP NOT NULL,
    saisie_par_id    UUID,
    CONSTRAINT pk_univ_equivalence PRIMARY KEY (id),
    CONSTRAINT ck_univ_equivalence_nature CHECK (nature IN ('EQUIVALENCE', 'JURY')),
    CONSTRAINT fk_univ_equivalence_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_equivalence_inscription FOREIGN KEY (inscription_id) REFERENCES univ_inscription (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_equivalence_saisie_par FOREIGN KEY (saisie_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_univ_equivalence_etablissement ON univ_equivalence (etablissement_id);
CREATE INDEX idx_univ_equivalence_inscription ON univ_equivalence (inscription_id);

-- UE reconnue, désignée par son code : il ne change pas d'une version de maquette à l'autre. Sans moyenne, elle ne compte pas dans celle du semestre.
CREATE TABLE univ_equivalence_ue (
    id             UUID NOT NULL DEFAULT gen_random_uuid(),
    equivalence_id UUID NOT NULL,
    code           VARCHAR(20) NOT NULL,
    intitule       VARCHAR(150) NOT NULL,
    semestre       INTEGER NOT NULL,
    credits        INTEGER NOT NULL,
    moyenne        NUMERIC(4, 2),
    CONSTRAINT pk_univ_equivalence_ue PRIMARY KEY (id),
    CONSTRAINT ck_univ_equivalence_ue_moyenne CHECK (moyenne BETWEEN 0 AND 20),
    CONSTRAINT fk_univ_equivalence_ue_equivalence FOREIGN KEY (equivalence_id) REFERENCES univ_equivalence (id) ON DELETE CASCADE
);
CREATE UNIQUE INDEX uq_univ_equivalence_ue_code ON univ_equivalence_ue (equivalence_id, UPPER(code));

-- Un compte limité à une formation ne tient que les équivalences de celle-ci.
DO $$
BEGIN
    EXECUTE 'CREATE OR REPLACE VIEW univ_localisation AS ' || rtrim(pg_get_viewdef('univ_localisation'::regclass), '; ' || chr(10))
        || ' UNION ALL SELECT x.id, i.formation_id FROM univ_equivalence x JOIN univ_inscription i ON i.id = x.inscription_id'
        || ' UNION ALL SELECT u.id, i.formation_id FROM univ_equivalence_ue u JOIN univ_equivalence x ON x.id = u.equivalence_id JOIN univ_inscription i ON i.id = x.inscription_id';
END $$;
