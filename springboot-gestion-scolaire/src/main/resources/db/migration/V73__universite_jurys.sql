-- Espace université : jurys, délibérations, procès-verbaux et relevés de notes (EF-JUR-01 à 10, EF-DIP-01, 03 et 04).

-- Crédits qui peuvent manquer à un étudiant admis à passer quand même (RG-EVA-10). 0 : aucun passage avec dette.
ALTER TABLE univ_maquette
    ADD COLUMN credits_dette_max INTEGER NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_univ_maquette_dette CHECK (credits_dette_max BETWEEN 0 AND 120);
ALTER TABLE univ_reglage_evaluation
    ADD COLUMN credits_dette_max INTEGER NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_univ_reglage_evaluation_dette CHECK (credits_dette_max BETWEEN 0 AND 120);

CREATE TABLE univ_jury (
    id               UUID        NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID        NOT NULL,
    annee_id         UUID        NOT NULL,
    formation_id     UUID        NOT NULL,
    semestre         INTEGER     NOT NULL,
    session          INTEGER     NOT NULL,
    -- PREPARE : constitué, ou suspendu. OUVERT : le jury délibère. SIGNE : le dernier PV fait foi.
    statut           VARCHAR(10) NOT NULL,
    president_id     UUID        NOT NULL,
    ouvert_le        TIMESTAMP,
    -- Décision qui a rouvert la délibération ; le prochain PV la cite.
    motif_reouverture VARCHAR(500),
    CONSTRAINT pk_univ_jury PRIMARY KEY (id),
    CONSTRAINT uq_univ_jury UNIQUE (annee_id, formation_id, semestre, session),
    CONSTRAINT ck_univ_jury_session CHECK (session IN (1, 2)),
    CONSTRAINT ck_univ_jury_statut CHECK (statut IN ('PREPARE', 'OUVERT', 'SIGNE')),
    CONSTRAINT fk_univ_jury_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_jury_annee FOREIGN KEY (annee_id) REFERENCES annee_scolaire (id),
    CONSTRAINT fk_univ_jury_formation FOREIGN KEY (formation_id) REFERENCES univ_formation (id),
    CONSTRAINT fk_univ_jury_president FOREIGN KEY (president_id) REFERENCES utilisateur (id)
);

-- Le président n'y figure pas.
CREATE TABLE univ_jury_membre (
    id               UUID NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL,
    jury_id          UUID NOT NULL,
    utilisateur_id   UUID NOT NULL,
    CONSTRAINT pk_univ_jury_membre PRIMARY KEY (id),
    CONSTRAINT uq_univ_jury_membre UNIQUE (jury_id, utilisateur_id),
    CONSTRAINT fk_univ_jury_membre_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_jury_membre_jury FOREIGN KEY (jury_id) REFERENCES univ_jury (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_jury_membre_utilisateur FOREIGN KEY (utilisateur_id) REFERENCES utilisateur (id)
);

-- Points ajoutés à la moyenne d'une UE.
CREATE TABLE univ_jury_point (
    id               UUID          NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID          NOT NULL,
    jury_id          UUID          NOT NULL,
    inscription_id   UUID          NOT NULL,
    ue_id            UUID          NOT NULL,
    points           NUMERIC(4, 2) NOT NULL,
    motif            VARCHAR(500)  NOT NULL,
    accorde_par_id   UUID,
    accorde_le       TIMESTAMP     NOT NULL,
    CONSTRAINT pk_univ_jury_point PRIMARY KEY (id),
    CONSTRAINT uq_univ_jury_point UNIQUE (jury_id, inscription_id, ue_id),
    CONSTRAINT ck_univ_jury_point CHECK (points > 0 AND points <= 20),
    CONSTRAINT fk_univ_jury_point_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_jury_point_jury FOREIGN KEY (jury_id) REFERENCES univ_jury (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_jury_point_inscription FOREIGN KEY (inscription_id) REFERENCES univ_inscription (id),
    CONSTRAINT fk_univ_jury_point_ue FOREIGN KEY (ue_id) REFERENCES univ_ue (id),
    CONSTRAINT fk_univ_jury_point_par FOREIGN KEY (accorde_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_univ_jury_point_inscription ON univ_jury_point (inscription_id);

CREATE TABLE univ_jury_decision (
    id               UUID        NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID        NOT NULL,
    jury_id          UUID        NOT NULL,
    inscription_id   UUID        NOT NULL,
    -- Ce que donnaient les calculs au moment de décider.
    proposee         VARCHAR(12) NOT NULL,
    decision         VARCHAR(12) NOT NULL,
    motif            VARCHAR(500),
    decidee_par_id   UUID,
    decidee_le       TIMESTAMP   NOT NULL,
    CONSTRAINT pk_univ_jury_decision PRIMARY KEY (id),
    CONSTRAINT uq_univ_jury_decision UNIQUE (jury_id, inscription_id),
    CONSTRAINT ck_univ_jury_decision CHECK (decision IN ('VALIDE', 'RATTRAPAGE', 'AJOURNE', 'DETTE', 'EXCLUSION')),
    CONSTRAINT ck_univ_jury_decision_motif CHECK (decision = proposee OR motif IS NOT NULL),
    CONSTRAINT fk_univ_jury_decision_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_jury_decision_jury FOREIGN KEY (jury_id) REFERENCES univ_jury (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_jury_decision_inscription FOREIGN KEY (inscription_id) REFERENCES univ_inscription (id),
    CONSTRAINT fk_univ_jury_decision_par FOREIGN KEY (decidee_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);

-- Un PV signé ne change plus : il garde les textes et les nombres du jour de la signature.
CREATE TABLE univ_pv (
    id               UUID        NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID        NOT NULL,
    jury_id          UUID        NOT NULL,
    version          INTEGER     NOT NULL,
    numero           VARCHAR(30) NOT NULL,
    entete           TEXT        NOT NULL,
    motif            VARCHAR(500),
    signe_le         TIMESTAMP   NOT NULL,
    signe_par_id     UUID,
    -- Vrai pour le dernier PV d'un jury qui n'a pas été rouvert.
    en_vigueur       BOOLEAN     NOT NULL,
    -- Les étudiants voient leurs résultats à partir de ce moment (EF-JUR-09).
    publication_le   TIMESTAMP,
    prevenus         BOOLEAN     NOT NULL DEFAULT FALSE,
    CONSTRAINT pk_univ_pv PRIMARY KEY (id),
    CONSTRAINT uq_univ_pv_version UNIQUE (jury_id, version),
    CONSTRAINT uq_univ_pv_numero UNIQUE (etablissement_id, numero),
    CONSTRAINT fk_univ_pv_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_pv_jury FOREIGN KEY (jury_id) REFERENCES univ_jury (id),
    CONSTRAINT fk_univ_pv_signataire FOREIGN KEY (signe_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE UNIQUE INDEX uq_univ_pv_en_vigueur ON univ_pv (jury_id) WHERE en_vigueur;

CREATE TABLE univ_pv_ligne (
    id               UUID        NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID        NOT NULL,
    pv_id            UUID        NOT NULL,
    inscription_id   UUID        NOT NULL,
    eleve_id         UUID        NOT NULL,
    decision         VARCHAR(12) NOT NULL,
    detail           TEXT        NOT NULL,
    CONSTRAINT pk_univ_pv_ligne PRIMARY KEY (id),
    CONSTRAINT uq_univ_pv_ligne UNIQUE (pv_id, inscription_id),
    CONSTRAINT fk_univ_pv_ligne_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_pv_ligne_pv FOREIGN KEY (pv_id) REFERENCES univ_pv (id),
    CONSTRAINT fk_univ_pv_ligne_inscription FOREIGN KEY (inscription_id) REFERENCES univ_inscription (id),
    CONSTRAINT fk_univ_pv_ligne_eleve FOREIGN KEY (eleve_id) REFERENCES eleve (id)
);
CREATE INDEX idx_univ_pv_ligne_eleve ON univ_pv_ligne (eleve_id);

-- Relevés remis. Le contenu se relit dans le PV ; le code, tiré au hasard, est celui du QR code.
CREATE TABLE univ_releve (
    id               UUID        NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID        NOT NULL,
    numero           VARCHAR(30) NOT NULL,
    code             VARCHAR(14) NOT NULL,
    inscription_id   UUID        NOT NULL,
    pv_id            UUID        NOT NULL,
    -- Second semestre, pour un relevé de l'année.
    pv2_id           UUID,
    emis_le          TIMESTAMP   NOT NULL,
    emis_par_id      UUID,
    CONSTRAINT pk_univ_releve PRIMARY KEY (id),
    CONSTRAINT uq_univ_releve_numero UNIQUE (etablissement_id, numero),
    CONSTRAINT uq_univ_releve_code UNIQUE (code),
    CONSTRAINT fk_univ_releve_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_releve_inscription FOREIGN KEY (inscription_id) REFERENCES univ_inscription (id),
    CONSTRAINT fk_univ_releve_pv FOREIGN KEY (pv_id) REFERENCES univ_pv (id),
    CONSTRAINT fk_univ_releve_pv2 FOREIGN KEY (pv2_id) REFERENCES univ_pv (id),
    CONSTRAINT fk_univ_releve_par FOREIGN KEY (emis_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
-- Un seul relevé par étudiant et par PV ; pv2_id est vide pour un relevé de semestre.
CREATE UNIQUE INDEX uq_univ_releve ON univ_releve (inscription_id, pv_id, coalesce(pv2_id, pv_id));
