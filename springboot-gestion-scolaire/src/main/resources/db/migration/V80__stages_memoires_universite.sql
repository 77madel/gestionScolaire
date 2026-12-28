-- Espace université : stages, mémoires et soutenances (EF-STG-01 à 09).

-- Sans ligne, les règles proposées au départ s'appliquent.
CREATE TABLE univ_reglage_stage (
    etablissement_id    UUID          NOT NULL,
    -- Étudiants qu'un enseignant peut encadrer dans une année.
    plafond             INTEGER       NOT NULL,
    -- Part de mots communs, en %, à partir de laquelle deux thèmes sont signalés comme proches.
    ressemblance        INTEGER       NOT NULL,
    avis_exige          BOOLEAN       NOT NULL,
    credits_exiges      BOOLEAN       NOT NULL,
    -- Crédits des semestres précédents qui peuvent encore manquer pour soutenir.
    credits_manquants   INTEGER       NOT NULL,
    frais_exiges        BOOLEAN       NOT NULL,
    jury_minimum        INTEGER       NOT NULL,
    convention          VARCHAR(6000) NOT NULL,
    CONSTRAINT pk_univ_reglage_stage PRIMARY KEY (etablissement_id),
    CONSTRAINT ck_univ_reglage_stage_plafond CHECK (plafond BETWEEN 1 AND 100),
    CONSTRAINT ck_univ_reglage_stage_ressemblance CHECK (ressemblance BETWEEN 30 AND 100),
    CONSTRAINT ck_univ_reglage_stage_credits CHECK (credits_manquants BETWEEN 0 AND 60),
    CONSTRAINT ck_univ_reglage_stage_jury CHECK (jury_minimum BETWEEN 1 AND 7),
    CONSTRAINT fk_univ_reglage_stage_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);

CREATE TABLE univ_entreprise (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    nom              VARCHAR(150) NOT NULL,
    secteur          VARCHAR(100),
    adresse          VARCHAR(255) NOT NULL,
    -- Personne qui signe pour l'entreprise.
    representant     VARCHAR(150) NOT NULL,
    telephone        VARCHAR(30),
    email            VARCHAR(150),
    archivee         BOOLEAN      NOT NULL,
    CONSTRAINT pk_univ_entreprise PRIMARY KEY (id),
    CONSTRAINT fk_univ_entreprise_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);
CREATE UNIQUE INDEX uq_univ_entreprise_nom ON univ_entreprise (etablissement_id, LOWER(nom));

CREATE TABLE univ_stage (
    id                 UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id   UUID         NOT NULL,
    numero             VARCHAR(30)  NOT NULL,
    inscription_id     UUID         NOT NULL,
    entreprise_id      UUID         NOT NULL,
    encadreur_id       UUID,
    sujet              VARCHAR(300) NOT NULL,
    debut              DATE         NOT NULL,
    fin                DATE         NOT NULL,
    maitre             VARCHAR(150) NOT NULL,
    maitre_telephone   VARCHAR(30),
    -- La convention est signée quand les trois dates y sont.
    signe_etudiant     DATE,
    signe_entreprise   DATE,
    signe_universite   DATE,
    fichier            VARCHAR(255),
    nom_fichier        VARCHAR(255),
    annule_le          TIMESTAMP,
    motif_annulation   VARCHAR(500),
    cree_le            TIMESTAMP    NOT NULL,
    cree_par_id        UUID,
    CONSTRAINT pk_univ_stage PRIMARY KEY (id),
    CONSTRAINT uq_univ_stage_numero UNIQUE (etablissement_id, numero),
    CONSTRAINT ck_univ_stage_dates CHECK (fin > debut),
    CONSTRAINT ck_univ_stage_annulation CHECK ((annule_le IS NULL) = (motif_annulation IS NULL)),
    CONSTRAINT fk_univ_stage_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_stage_inscription FOREIGN KEY (inscription_id) REFERENCES univ_inscription (id),
    CONSTRAINT fk_univ_stage_entreprise FOREIGN KEY (entreprise_id) REFERENCES univ_entreprise (id),
    CONSTRAINT fk_univ_stage_encadreur FOREIGN KEY (encadreur_id) REFERENCES enseignant (id),
    CONSTRAINT fk_univ_stage_auteur FOREIGN KEY (cree_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_univ_stage_inscription ON univ_stage (inscription_id);
CREATE INDEX idx_univ_stage_entreprise ON univ_stage (entreprise_id);

CREATE TABLE univ_memoire (
    id                   UUID          NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id     UUID          NOT NULL,
    inscription_id       UUID          NOT NULL,
    genre                VARCHAR(20)   NOT NULL,
    theme                VARCHAR(300)  NOT NULL,
    resume               VARCHAR(3000) NOT NULL,
    -- Enseignant que l'étudiant aimerait avoir ; le responsable choisit.
    directeur_souhaite_id UUID,
    statut               VARCHAR(10)   NOT NULL,
    propose_le           TIMESTAMP     NOT NULL,
    decision_motif       VARCHAR(500),
    decide_le            TIMESTAMP,
    decide_par_id        UUID,
    -- Cours qui reçoit la note de la soutenance.
    ec_id                UUID,
    directeur_id         UUID,
    -- L'avis du directeur vaut pour une version du manuscrit.
    avis_favorable       BOOLEAN,
    avis_commentaire     VARCHAR(1000),
    avis_version         INTEGER,
    avis_le              TIMESTAMP,
    autorise_le          TIMESTAMP,
    autorise_par_id      UUID,
    -- Motif de la direction quand une condition n'était pas remplie.
    derogation           VARCHAR(500),
    diffusion            VARCHAR(15),
    accord_le            TIMESTAMP,
    transmis_le          TIMESTAMP,
    transmis_par_id      UUID,
    CONSTRAINT pk_univ_memoire PRIMARY KEY (id),
    CONSTRAINT uq_univ_memoire_inscription UNIQUE (inscription_id),
    CONSTRAINT ck_univ_memoire_genre CHECK (genre IN ('MEMOIRE', 'PROJET', 'RAPPORT_STAGE')),
    CONSTRAINT ck_univ_memoire_statut CHECK (statut IN ('PROPOSE', 'REFUSE', 'VALIDE', 'AUTORISE', 'SOUTENU')),
    CONSTRAINT ck_univ_memoire_valide CHECK (statut IN ('PROPOSE', 'REFUSE') OR (ec_id IS NOT NULL AND directeur_id IS NOT NULL)),
    CONSTRAINT ck_univ_memoire_diffusion CHECK (diffusion IN ('LIBRE', 'SUR_PLACE', 'CONFIDENTIEL')),
    CONSTRAINT ck_univ_memoire_accord CHECK ((diffusion IS NULL) = (accord_le IS NULL) AND (transmis_le IS NULL OR diffusion IS NOT NULL)),
    CONSTRAINT fk_univ_memoire_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_memoire_inscription FOREIGN KEY (inscription_id) REFERENCES univ_inscription (id),
    CONSTRAINT fk_univ_memoire_souhaite FOREIGN KEY (directeur_souhaite_id) REFERENCES enseignant (id) ON DELETE SET NULL,
    CONSTRAINT fk_univ_memoire_directeur FOREIGN KEY (directeur_id) REFERENCES enseignant (id),
    CONSTRAINT fk_univ_memoire_ec FOREIGN KEY (ec_id) REFERENCES univ_ec (id),
    CONSTRAINT fk_univ_memoire_decision FOREIGN KEY (decide_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL,
    CONSTRAINT fk_univ_memoire_autorisation FOREIGN KEY (autorise_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL,
    CONSTRAINT fk_univ_memoire_transmission FOREIGN KEY (transmis_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_univ_memoire_directeur ON univ_memoire (directeur_id);
CREATE INDEX idx_univ_memoire_statut ON univ_memoire (etablissement_id, statut);

CREATE TABLE univ_memoire_rendez_vous (
    id               UUID          NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID          NOT NULL,
    memoire_id       UUID          NOT NULL,
    jour             DATE          NOT NULL,
    compte_rendu     VARCHAR(2000) NOT NULL,
    prochain         DATE,
    note_le          TIMESTAMP     NOT NULL,
    note_par_id      UUID,
    CONSTRAINT pk_univ_memoire_rendez_vous PRIMARY KEY (id),
    CONSTRAINT ck_univ_memoire_rendez_vous CHECK (prochain IS NULL OR prochain > jour),
    CONSTRAINT fk_univ_memoire_rendez_vous_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_memoire_rendez_vous_memoire FOREIGN KEY (memoire_id) REFERENCES univ_memoire (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_memoire_rendez_vous_auteur FOREIGN KEY (note_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_univ_memoire_rendez_vous ON univ_memoire_rendez_vous (memoire_id);

-- Une version déposée ne se remplace pas et ne s'efface pas.
CREATE TABLE univ_memoire_version (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    memoire_id       UUID         NOT NULL,
    numero           INTEGER      NOT NULL,
    fichier          VARCHAR(255) NOT NULL,
    nom_fichier      VARCHAR(255) NOT NULL,
    commentaire      VARCHAR(500),
    deposee_le       TIMESTAMP    NOT NULL,
    -- Déposée après la soutenance, avec les corrections du jury.
    finale           BOOLEAN      NOT NULL,
    CONSTRAINT pk_univ_memoire_version PRIMARY KEY (id),
    CONSTRAINT uq_univ_memoire_version UNIQUE (memoire_id, numero),
    CONSTRAINT fk_univ_memoire_version_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_memoire_version_memoire FOREIGN KEY (memoire_id) REFERENCES univ_memoire (id) ON DELETE CASCADE
);

CREATE TABLE univ_soutenance (
    memoire_id       UUID         NOT NULL,
    etablissement_id UUID         NOT NULL,
    salle_id         UUID         NOT NULL,
    debut            TIMESTAMP    NOT NULL,
    fin              TIMESTAMP    NOT NULL,
    -- Sur 20.
    note             NUMERIC(4, 2),
    observations     VARCHAR(2000),
    numero           VARCHAR(30),
    note_le          TIMESTAMP,
    note_par_id      UUID,
    -- Épreuve du cours où la note est reportée.
    evaluation_id    UUID,
    CONSTRAINT pk_univ_soutenance PRIMARY KEY (memoire_id),
    CONSTRAINT uq_univ_soutenance_numero UNIQUE (etablissement_id, numero),
    CONSTRAINT ck_univ_soutenance_heures CHECK (fin > debut AND CAST(debut AS DATE) = CAST(fin AS DATE)),
    CONSTRAINT ck_univ_soutenance_note CHECK (note BETWEEN 0 AND 20),
    CONSTRAINT ck_univ_soutenance_pv CHECK ((note IS NULL) = (numero IS NULL) AND (note IS NULL) = (evaluation_id IS NULL)),
    CONSTRAINT fk_univ_soutenance_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_soutenance_memoire FOREIGN KEY (memoire_id) REFERENCES univ_memoire (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_soutenance_salle FOREIGN KEY (salle_id) REFERENCES salle (id),
    CONSTRAINT fk_univ_soutenance_evaluation FOREIGN KEY (evaluation_id) REFERENCES univ_evaluation (id),
    CONSTRAINT fk_univ_soutenance_auteur FOREIGN KEY (note_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_univ_soutenance_debut ON univ_soutenance (etablissement_id, debut);
CREATE INDEX idx_univ_soutenance_evaluation ON univ_soutenance (evaluation_id);

CREATE TABLE univ_soutenance_membre (
    id               UUID        NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID        NOT NULL,
    memoire_id       UUID        NOT NULL,
    position         INTEGER     NOT NULL,
    fonction         VARCHAR(12) NOT NULL,
    -- Un enseignant de l'université, ou le nom d'une personne extérieure.
    enseignant_id    UUID,
    nom              VARCHAR(150),
    CONSTRAINT pk_univ_soutenance_membre PRIMARY KEY (id),
    CONSTRAINT uq_univ_soutenance_membre UNIQUE (memoire_id, enseignant_id),
    CONSTRAINT ck_univ_soutenance_membre_fonction CHECK (fonction IN ('PRESIDENT', 'RAPPORTEUR', 'EXAMINATEUR')),
    CONSTRAINT ck_univ_soutenance_membre_nom CHECK ((enseignant_id IS NULL) <> (nom IS NULL)),
    CONSTRAINT fk_univ_soutenance_membre_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_soutenance_membre_soutenance FOREIGN KEY (memoire_id) REFERENCES univ_soutenance (memoire_id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_soutenance_membre_enseignant FOREIGN KEY (enseignant_id) REFERENCES enseignant (id)
);
CREATE INDEX idx_univ_soutenance_membre_enseignant ON univ_soutenance_membre (enseignant_id);
