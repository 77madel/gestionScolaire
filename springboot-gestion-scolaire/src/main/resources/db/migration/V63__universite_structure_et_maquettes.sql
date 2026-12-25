-- Espace université, lot 1 : structure académique et maquettes LMD.
--
-- Structure : unités (faculté, institut, école) -> départements -> formations.
-- Maquette : une version par promotion d'une formation, composée d'UE (par semestre) et d'EC.
-- Une maquette validée est verrouillée : une évolution passe par une nouvelle version, si bien que
-- les anciennes promotions gardent leurs règles.
-- Sans rapport avec les tables lmd_* de V59, supprimées par V62.

CREATE TABLE univ_unite (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    parent_id        UUID,
    type             VARCHAR(20)  NOT NULL,
    code             VARCHAR(20)  NOT NULL,
    intitule         VARCHAR(150) NOT NULL,
    archivee         BOOLEAN      NOT NULL DEFAULT FALSE,
    CONSTRAINT pk_univ_unite PRIMARY KEY (id),
    CONSTRAINT uq_univ_unite_code UNIQUE (etablissement_id, code),
    CONSTRAINT ck_univ_unite_type CHECK (type IN ('FACULTE', 'INSTITUT', 'ECOLE', 'DEPARTEMENT')),
    -- Un département a toujours une unité mère ; une faculté, un institut ou une école jamais.
    CONSTRAINT ck_univ_unite_parent CHECK ((type = 'DEPARTEMENT') = (parent_id IS NOT NULL)),
    CONSTRAINT fk_univ_unite_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_unite_parent FOREIGN KEY (parent_id) REFERENCES univ_unite (id)
);

CREATE TABLE univ_formation (
    id                UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id  UUID         NOT NULL,
    unite_id          UUID         NOT NULL,
    code              VARCHAR(20)  NOT NULL,
    intitule          VARCHAR(150) NOT NULL,
    diplome           VARCHAR(20)  NOT NULL,
    domaine           VARCHAR(120),
    mention           VARCHAR(120),
    specialite        VARCHAR(120),
    nombre_semestres  INTEGER      NOT NULL,
    archivee          BOOLEAN      NOT NULL DEFAULT FALSE,
    CONSTRAINT pk_univ_formation PRIMARY KEY (id),
    CONSTRAINT uq_univ_formation_code UNIQUE (etablissement_id, code),
    CONSTRAINT ck_univ_formation_diplome CHECK (diplome IN ('LICENCE', 'LICENCE_PRO', 'MASTER', 'DOCTORAT', 'AUTRE')),
    CONSTRAINT ck_univ_formation_semestres CHECK (nombre_semestres BETWEEN 1 AND 12),
    CONSTRAINT fk_univ_formation_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_formation_unite FOREIGN KEY (unite_id) REFERENCES univ_unite (id)
);

CREATE TABLE univ_maquette (
    id                        UUID          NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id          UUID          NOT NULL,
    formation_id              UUID          NOT NULL,
    version                   INTEGER       NOT NULL,
    promotion                 VARCHAR(40)   NOT NULL,
    statut                    VARCHAR(12)   NOT NULL DEFAULT 'BROUILLON',
    credits_par_semestre      INTEGER       NOT NULL DEFAULT 30,
    poids_controle_continu    INTEGER       NOT NULL DEFAULT 40,
    poids_examen              INTEGER       NOT NULL DEFAULT 60,
    seuil_validation          NUMERIC(4, 2) NOT NULL DEFAULT 10,
    note_eliminatoire         NUMERIC(4, 2),
    compensation_entre_ue     BOOLEAN       NOT NULL DEFAULT FALSE,
    soumise_par_id            UUID,
    soumise_le                TIMESTAMP,
    validee_par_id            UUID,
    validee_le                TIMESTAMP,
    motif_retour              VARCHAR(500),
    CONSTRAINT pk_univ_maquette PRIMARY KEY (id),
    CONSTRAINT uq_univ_maquette_version UNIQUE (formation_id, version),
    CONSTRAINT ck_univ_maquette_statut CHECK (statut IN ('BROUILLON', 'SOUMISE', 'VALIDEE', 'ARCHIVEE')),
    CONSTRAINT ck_univ_maquette_credits CHECK (credits_par_semestre BETWEEN 1 AND 60),
    CONSTRAINT ck_univ_maquette_poids CHECK (poids_controle_continu >= 0 AND poids_examen >= 0
                                             AND poids_controle_continu + poids_examen = 100),
    CONSTRAINT ck_univ_maquette_seuil CHECK (seuil_validation BETWEEN 0 AND 20),
    CONSTRAINT ck_univ_maquette_eliminatoire CHECK (note_eliminatoire BETWEEN 0 AND 20),
    CONSTRAINT fk_univ_maquette_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_maquette_formation FOREIGN KEY (formation_id) REFERENCES univ_formation (id),
    CONSTRAINT fk_univ_maquette_soumise_par FOREIGN KEY (soumise_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL,
    CONSTRAINT fk_univ_maquette_validee_par FOREIGN KEY (validee_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);

CREATE TABLE univ_ue (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    maquette_id      UUID         NOT NULL,
    semestre         INTEGER      NOT NULL,
    code             VARCHAR(20)  NOT NULL,
    intitule         VARCHAR(150) NOT NULL,
    nature           VARCHAR(20)  NOT NULL DEFAULT 'FONDAMENTALE',
    credits          INTEGER      NOT NULL,
    -- UE optionnelles d'un même groupe : l'étudiant en choisit une seule.
    groupe_option    VARCHAR(40),
    CONSTRAINT pk_univ_ue PRIMARY KEY (id),
    CONSTRAINT uq_univ_ue_code UNIQUE (maquette_id, code),
    CONSTRAINT ck_univ_ue_semestre CHECK (semestre BETWEEN 1 AND 12),
    CONSTRAINT ck_univ_ue_credits CHECK (credits > 0),
    CONSTRAINT ck_univ_ue_nature CHECK (nature IN ('FONDAMENTALE', 'TRANSVERSALE', 'OPTIONNELLE', 'LIBRE')),
    CONSTRAINT ck_univ_ue_option CHECK ((nature = 'OPTIONNELLE') = (groupe_option IS NOT NULL)),
    CONSTRAINT fk_univ_ue_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_ue_maquette FOREIGN KEY (maquette_id) REFERENCES univ_maquette (id) ON DELETE CASCADE
);

CREATE TABLE univ_ec (
    id               UUID          NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID          NOT NULL,
    maquette_id      UUID          NOT NULL,
    ue_id            UUID          NOT NULL,
    code             VARCHAR(20)   NOT NULL,
    intitule         VARCHAR(150)  NOT NULL,
    coefficient      NUMERIC(5, 2) NOT NULL DEFAULT 1,
    heures_cm        INTEGER       NOT NULL DEFAULT 0,
    heures_td        INTEGER       NOT NULL DEFAULT 0,
    heures_tp        INTEGER       NOT NULL DEFAULT 0,
    heures_tpe       INTEGER       NOT NULL DEFAULT 0,
    CONSTRAINT pk_univ_ec PRIMARY KEY (id),
    CONSTRAINT uq_univ_ec_code UNIQUE (maquette_id, code),
    CONSTRAINT ck_univ_ec_coefficient CHECK (coefficient > 0),
    CONSTRAINT ck_univ_ec_heures CHECK (heures_cm >= 0 AND heures_td >= 0 AND heures_tp >= 0 AND heures_tpe >= 0),
    CONSTRAINT fk_univ_ec_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_ec_maquette FOREIGN KEY (maquette_id) REFERENCES univ_maquette (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_ec_ue FOREIGN KEY (ue_id) REFERENCES univ_ue (id) ON DELETE CASCADE
);

CREATE INDEX idx_univ_unite_parent ON univ_unite (parent_id);
CREATE INDEX idx_univ_formation_unite ON univ_formation (unite_id);
CREATE INDEX idx_univ_maquette_etablissement ON univ_maquette (etablissement_id, statut);
CREATE INDEX idx_univ_ue_maquette ON univ_ue (maquette_id, semestre);
CREATE INDEX idx_univ_ec_ue ON univ_ec (ue_id);
