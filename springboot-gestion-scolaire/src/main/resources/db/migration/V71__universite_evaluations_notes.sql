-- Espace université : règles d'évaluation réglables, évaluations et notes (EF-EVA-01, 05 à 09, 11, 12 ; RG-EVA-01 à 12).

-- Les règles d'une maquette ; les valeurs par défaut sont celles appliquées jusqu'ici et celles du cahier des charges.
ALTER TABLE univ_maquette
    ADD COLUMN compensation_dans_ue BOOLEAN       NOT NULL DEFAULT TRUE,
    -- Une UE sous cette moyenne n'est jamais compensée par les autres. Absente : pas de minimum.
    ADD COLUMN moyenne_ue_minimum   NUMERIC(4, 2),
    ADD COLUMN absence_justifiee    VARCHAR(12)   NOT NULL DEFAULT 'A_REMPLACER',
    ADD COLUMN ec_conserves         BOOLEAN       NOT NULL DEFAULT TRUE,
    ADD COLUMN rattrapage_remplace  VARCHAR(12)   NOT NULL DEFAULT 'EXAMEN',
    ADD COLUMN note_retenue         VARCHAR(12)   NOT NULL DEFAULT 'MEILLEURE',
    ADD COLUMN arrondi              VARCHAR(12)   NOT NULL DEFAULT 'CENTIEME',
    ADD CONSTRAINT ck_univ_maquette_absence_justifiee CHECK (absence_justifiee IN ('A_REMPLACER', 'NEUTRALISEE')),
    ADD CONSTRAINT ck_univ_maquette_rattrapage CHECK (rattrapage_remplace IN ('EXAMEN', 'MOYENNE_EC')),
    ADD CONSTRAINT ck_univ_maquette_note_retenue CHECK (note_retenue IN ('MEILLEURE', 'DERNIERE')),
    ADD CONSTRAINT ck_univ_maquette_arrondi CHECK (arrondi IN ('CENTIEME', 'DIXIEME', 'QUART', 'DEMI')),
    ADD CONSTRAINT ck_univ_maquette_ue_minimum CHECK (moyenne_ue_minimum BETWEEN 0 AND 20);

-- Part du contrôle continu propre à un EC (travaux pratiques sans examen, mémoire...). Absente : celle de la maquette.
ALTER TABLE univ_ec
    ADD COLUMN poids_controle_continu INTEGER,
    ADD CONSTRAINT ck_univ_ec_poids CHECK (poids_controle_continu BETWEEN 0 AND 100);

-- Règles de l'université, reprises par chaque nouvelle maquette.
CREATE TABLE univ_reglage_evaluation (
    etablissement_id       UUID          NOT NULL,
    credits_par_semestre   INTEGER       NOT NULL,
    poids_controle_continu INTEGER       NOT NULL,
    poids_examen           INTEGER       NOT NULL,
    seuil_validation       NUMERIC(4, 2) NOT NULL,
    note_eliminatoire      NUMERIC(4, 2),
    compensation_dans_ue   BOOLEAN       NOT NULL,
    compensation_entre_ue  BOOLEAN       NOT NULL,
    moyenne_ue_minimum     NUMERIC(4, 2),
    absence_justifiee      VARCHAR(12)   NOT NULL,
    ec_conserves           BOOLEAN       NOT NULL,
    rattrapage_remplace    VARCHAR(12)   NOT NULL,
    note_retenue           VARCHAR(12)   NOT NULL,
    arrondi                VARCHAR(12)   NOT NULL,
    -- Jours laissés après une épreuve pour saisir ses notes ; ensuite, l'EC est signalé en retard.
    delai_saisie_jours     INTEGER       NOT NULL,
    -- La scolarité, le responsable et la direction peuvent saisir à la place de l'enseignant.
    saisie_par_personnel   BOOLEAN       NOT NULL,
    CONSTRAINT pk_univ_reglage_evaluation PRIMARY KEY (etablissement_id),
    CONSTRAINT ck_univ_reglage_evaluation_credits CHECK (credits_par_semestre BETWEEN 1 AND 60),
    CONSTRAINT ck_univ_reglage_evaluation_poids CHECK (poids_controle_continu >= 0 AND poids_examen >= 0 AND poids_controle_continu + poids_examen = 100),
    CONSTRAINT ck_univ_reglage_evaluation_seuils CHECK (seuil_validation BETWEEN 0 AND 20 AND note_eliminatoire BETWEEN 0 AND 20 AND moyenne_ue_minimum BETWEEN 0 AND 20),
    CONSTRAINT ck_univ_reglage_evaluation_absence CHECK (absence_justifiee IN ('A_REMPLACER', 'NEUTRALISEE')),
    CONSTRAINT ck_univ_reglage_evaluation_rattrapage CHECK (rattrapage_remplace IN ('EXAMEN', 'MOYENNE_EC')),
    CONSTRAINT ck_univ_reglage_evaluation_note_retenue CHECK (note_retenue IN ('MEILLEURE', 'DERNIERE')),
    CONSTRAINT ck_univ_reglage_evaluation_arrondi CHECK (arrondi IN ('CENTIEME', 'DIXIEME', 'QUART', 'DEMI')),
    CONSTRAINT ck_univ_reglage_evaluation_delai CHECK (delai_saisie_jours BETWEEN 1 AND 120),
    CONSTRAINT fk_univ_reglage_evaluation_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);

-- Un EC garde son code d'une version de maquette à l'autre : c'est lui qui relie une épreuve aux étudiants de toutes les versions.
CREATE TABLE univ_evaluation (
    id               UUID          NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID          NOT NULL,
    annee_id         UUID          NOT NULL,
    ec_id            UUID          NOT NULL,
    ec_code          VARCHAR(20)   NOT NULL,
    type             VARCHAR(15)   NOT NULL,
    intitule         VARCHAR(100)  NOT NULL,
    date_epreuve     DATE          NOT NULL,
    -- En % du contrôle continu, ou de l'examen. Absent pour un remplacement et un rattrapage.
    poids            INTEGER,
    bareme           NUMERIC(5, 2) NOT NULL,
    remplace_id      UUID,
    CONSTRAINT pk_univ_evaluation PRIMARY KEY (id),
    CONSTRAINT ck_univ_evaluation_type CHECK (type IN ('DEVOIR', 'INTERROGATION', 'TP', 'EXPOSE', 'PROJET', 'EXAMEN', 'REMPLACEMENT', 'RATTRAPAGE')),
    CONSTRAINT ck_univ_evaluation_poids CHECK ((type IN ('REMPLACEMENT', 'RATTRAPAGE')) = (poids IS NULL) AND poids BETWEEN 1 AND 100),
    CONSTRAINT ck_univ_evaluation_bareme CHECK (bareme > 0 AND bareme <= 100),
    CONSTRAINT ck_univ_evaluation_remplace CHECK ((type = 'REMPLACEMENT') = (remplace_id IS NOT NULL)),
    CONSTRAINT fk_univ_evaluation_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_evaluation_annee FOREIGN KEY (annee_id) REFERENCES annee_scolaire (id),
    CONSTRAINT fk_univ_evaluation_ec FOREIGN KEY (ec_id) REFERENCES univ_ec (id),
    CONSTRAINT fk_univ_evaluation_remplace FOREIGN KEY (remplace_id) REFERENCES univ_evaluation (id)
);
CREATE INDEX idx_univ_evaluation_annee ON univ_evaluation (annee_id, ec_code);
CREATE UNIQUE INDEX uq_univ_evaluation_rattrapage ON univ_evaluation (etablissement_id, annee_id, ec_code) WHERE type = 'RATTRAPAGE';
CREATE UNIQUE INDEX uq_univ_evaluation_remplace ON univ_evaluation (remplace_id) WHERE remplace_id IS NOT NULL;

-- Une case vide n'a pas de ligne : elle n'est jamais un zéro (EF-EVA-06).
CREATE TABLE univ_note (
    id               UUID        NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID        NOT NULL,
    evaluation_id    UUID        NOT NULL,
    inscription_id   UUID        NOT NULL,
    etat             VARCHAR(16) NOT NULL,
    valeur           NUMERIC(5, 2),
    -- Augmente à chaque modification : une saisie restée hors connexion n'efface pas une note plus récente.
    version          INTEGER     NOT NULL,
    saisie_le        TIMESTAMP   NOT NULL,
    saisie_par_id    UUID,
    CONSTRAINT pk_univ_note PRIMARY KEY (id),
    CONSTRAINT uq_univ_note UNIQUE (evaluation_id, inscription_id),
    CONSTRAINT ck_univ_note_etat CHECK (etat IN ('NOTE', 'ABSENT', 'ABSENT_JUSTIFIE', 'NON_REMISE')),
    CONSTRAINT ck_univ_note_valeur CHECK ((etat = 'NOTE') = (valeur IS NOT NULL) AND valeur >= 0),
    CONSTRAINT fk_univ_note_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_note_evaluation FOREIGN KEY (evaluation_id) REFERENCES univ_evaluation (id),
    CONSTRAINT fk_univ_note_inscription FOREIGN KEY (inscription_id) REFERENCES univ_inscription (id),
    CONSTRAINT fk_univ_note_auteur FOREIGN KEY (saisie_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_univ_note_inscription ON univ_note (inscription_id);

-- Contrôle des notes d'un EC, par session : 1 (contrôle continu et examen) puis 2 (rattrapage). Sans ligne : saisie en cours.
CREATE TABLE univ_controle_notes (
    id                UUID        NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id  UUID        NOT NULL,
    annee_id          UUID        NOT NULL,
    ec_code           VARCHAR(20) NOT NULL,
    session           INTEGER     NOT NULL,
    statut            VARCHAR(12) NOT NULL,
    transmis_par_id   UUID,
    transmis_le       TIMESTAMP,
    verrouille_par_id UUID,
    verrouille_le     TIMESTAMP,
    motif_renvoi      VARCHAR(500),
    CONSTRAINT pk_univ_controle_notes PRIMARY KEY (id),
    CONSTRAINT uq_univ_controle_notes UNIQUE (etablissement_id, annee_id, ec_code, session),
    CONSTRAINT ck_univ_controle_notes_session CHECK (session IN (1, 2)),
    CONSTRAINT ck_univ_controle_notes_statut CHECK (statut IN ('SAISIE', 'TRANSMIS', 'VERROUILLE')),
    CONSTRAINT fk_univ_controle_notes_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_controle_notes_annee FOREIGN KEY (annee_id) REFERENCES annee_scolaire (id),
    CONSTRAINT fk_univ_controle_notes_transmis FOREIGN KEY (transmis_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL,
    CONSTRAINT fk_univ_controle_notes_verrouille FOREIGN KEY (verrouille_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);

-- Correction demandée après le verrouillage : motif, ancienne note, nouvelle note et valideur restent (EF-EVA-09).
CREATE TABLE univ_correction_note (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    evaluation_id    UUID         NOT NULL,
    inscription_id   UUID         NOT NULL,
    ancien_etat      VARCHAR(16),
    ancienne_valeur  NUMERIC(5, 2),
    nouvel_etat      VARCHAR(16)  NOT NULL,
    nouvelle_valeur  NUMERIC(5, 2),
    motif            VARCHAR(500) NOT NULL,
    statut           VARCHAR(10)  NOT NULL,
    demandee_par_id  UUID,
    demandee_le      TIMESTAMP    NOT NULL,
    decidee_par_id   UUID,
    decidee_le       TIMESTAMP,
    decision_motif   VARCHAR(500),
    CONSTRAINT pk_univ_correction_note PRIMARY KEY (id),
    CONSTRAINT ck_univ_correction_note_statut CHECK (statut IN ('DEMANDEE', 'ACCEPTEE', 'REFUSEE')),
    CONSTRAINT ck_univ_correction_note_refus CHECK (statut <> 'REFUSEE' OR decision_motif IS NOT NULL),
    CONSTRAINT ck_univ_correction_note_valeur CHECK ((nouvel_etat = 'NOTE') = (nouvelle_valeur IS NOT NULL)),
    CONSTRAINT fk_univ_correction_note_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_correction_note_evaluation FOREIGN KEY (evaluation_id) REFERENCES univ_evaluation (id),
    CONSTRAINT fk_univ_correction_note_inscription FOREIGN KEY (inscription_id) REFERENCES univ_inscription (id),
    CONSTRAINT fk_univ_correction_note_demande FOREIGN KEY (demandee_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL,
    CONSTRAINT fk_univ_correction_note_decision FOREIGN KEY (decidee_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
-- Une seule demande en attente par note.
CREATE UNIQUE INDEX uq_univ_correction_note_attente ON univ_correction_note (evaluation_id, inscription_id) WHERE statut = 'DEMANDEE';
