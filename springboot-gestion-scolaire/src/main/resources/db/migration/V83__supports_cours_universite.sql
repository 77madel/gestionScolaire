-- Espace université : supports de cours, cahier de textes et devoirs (EF-CRS-01 à 06).
-- Un cours est un EC pour une année ; son code le désigne, comme pour les notes.

-- Sans ligne, les tailles proposées au départ s'appliquent.
CREATE TABLE univ_reglage_cours (
    etablissement_id UUID    NOT NULL,
    support_mo       INTEGER NOT NULL,
    depot_mo         INTEGER NOT NULL,
    CONSTRAINT pk_univ_reglage_cours PRIMARY KEY (etablissement_id),
    CONSTRAINT ck_univ_reglage_cours CHECK (support_mo BETWEEN 1 AND 20 AND depot_mo BETWEEN 1 AND 20),
    CONSTRAINT fk_univ_reglage_cours_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);

CREATE TABLE univ_support (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    annee_id         UUID         NOT NULL,
    ec_code          VARCHAR(20)  NOT NULL,
    -- Destinataires : ceux d'une séance, d'un groupe, ou tout le cours.
    groupe_id        UUID,
    seance_id        UUID,
    titre            VARCHAR(150) NOT NULL,
    description      VARCHAR(1000),
    lien             VARCHAR(500),
    fichier          VARCHAR(255),
    nom_fichier      VARCHAR(255),
    poids            INTEGER,
    publie_le        TIMESTAMP    NOT NULL,
    -- Les étudiants ont été prévenus.
    annonce_le       TIMESTAMP,
    auteur_id        UUID,
    cree_le          TIMESTAMP    NOT NULL,
    CONSTRAINT pk_univ_support PRIMARY KEY (id),
    CONSTRAINT ck_univ_support_contenu CHECK (lien IS NOT NULL OR fichier IS NOT NULL),
    CONSTRAINT ck_univ_support_fichier CHECK ((fichier IS NULL) = (nom_fichier IS NULL) AND (fichier IS NULL) = (poids IS NULL)),
    CONSTRAINT ck_univ_support_cible CHECK (groupe_id IS NULL OR seance_id IS NULL),
    CONSTRAINT fk_univ_support_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_support_annee FOREIGN KEY (annee_id) REFERENCES annee_scolaire (id),
    CONSTRAINT fk_univ_support_groupe FOREIGN KEY (groupe_id) REFERENCES univ_groupe (id),
    CONSTRAINT fk_univ_support_seance FOREIGN KEY (seance_id) REFERENCES univ_seance (id),
    CONSTRAINT fk_univ_support_auteur FOREIGN KEY (auteur_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_univ_support_cours ON univ_support (annee_id, ec_code);

CREATE TABLE univ_cahier_texte (
    id               UUID          NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID          NOT NULL,
    annee_id         UUID          NOT NULL,
    ec_code          VARCHAR(20)   NOT NULL,
    groupe_id        UUID,
    seance_id        UUID,
    jour             DATE          NOT NULL,
    contenu          VARCHAR(3000) NOT NULL,
    travail          VARCHAR(2000),
    travail_pour     DATE,
    auteur_id        UUID,
    cree_le          TIMESTAMP     NOT NULL,
    CONSTRAINT pk_univ_cahier_texte PRIMARY KEY (id),
    CONSTRAINT uq_univ_cahier_texte_seance UNIQUE (seance_id),
    CONSTRAINT ck_univ_cahier_texte_travail CHECK ((travail IS NULL) = (travail_pour IS NULL) AND travail_pour >= jour),
    CONSTRAINT ck_univ_cahier_texte_cible CHECK (groupe_id IS NULL OR seance_id IS NULL),
    CONSTRAINT fk_univ_cahier_texte_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_cahier_texte_annee FOREIGN KEY (annee_id) REFERENCES annee_scolaire (id),
    CONSTRAINT fk_univ_cahier_texte_groupe FOREIGN KEY (groupe_id) REFERENCES univ_groupe (id),
    CONSTRAINT fk_univ_cahier_texte_seance FOREIGN KEY (seance_id) REFERENCES univ_seance (id),
    CONSTRAINT fk_univ_cahier_texte_auteur FOREIGN KEY (auteur_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_univ_cahier_texte_cours ON univ_cahier_texte (annee_id, ec_code);

CREATE TABLE univ_devoir (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    annee_id         UUID         NOT NULL,
    ec_code          VARCHAR(20)  NOT NULL,
    groupe_id        UUID,
    titre            VARCHAR(150) NOT NULL,
    consigne         VARCHAR(3000),
    fichier          VARCHAR(255),
    nom_fichier      VARCHAR(255),
    poids            INTEGER,
    publie_le        TIMESTAMP    NOT NULL,
    limite           TIMESTAMP    NOT NULL,
    -- Après la date limite, un dépôt est refusé, ou accepté et marqué en retard.
    retard_accepte   BOOLEAN      NOT NULL,
    annonce_le       TIMESTAMP,
    rappele_le       TIMESTAMP,
    auteur_id        UUID,
    cree_le          TIMESTAMP    NOT NULL,
    CONSTRAINT pk_univ_devoir PRIMARY KEY (id),
    CONSTRAINT ck_univ_devoir_fichier CHECK ((fichier IS NULL) = (nom_fichier IS NULL) AND (fichier IS NULL) = (poids IS NULL)),
    CONSTRAINT ck_univ_devoir_limite CHECK (limite > publie_le),
    CONSTRAINT fk_univ_devoir_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_devoir_annee FOREIGN KEY (annee_id) REFERENCES annee_scolaire (id),
    CONSTRAINT fk_univ_devoir_groupe FOREIGN KEY (groupe_id) REFERENCES univ_groupe (id),
    CONSTRAINT fk_univ_devoir_auteur FOREIGN KEY (auteur_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_univ_devoir_cours ON univ_devoir (annee_id, ec_code);

-- Un dépôt par étudiant : tant que la date le permet, le nouveau remplace l'ancien et reçoit un nouveau numéro.
CREATE TABLE univ_devoir_depot (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    devoir_id        UUID         NOT NULL,
    inscription_id   UUID         NOT NULL,
    numero           VARCHAR(30)  NOT NULL,
    fichier          VARCHAR(255) NOT NULL,
    nom_fichier      VARCHAR(255) NOT NULL,
    poids            INTEGER      NOT NULL,
    -- SHA-256 du fichier gardé : il prouve ce qui a été remis.
    empreinte        VARCHAR(64)  NOT NULL,
    commentaire      VARCHAR(500),
    depose_le        TIMESTAMP    NOT NULL,
    en_retard        BOOLEAN      NOT NULL,
    retour           VARCHAR(2000),
    retour_le        TIMESTAMP,
    CONSTRAINT pk_univ_devoir_depot PRIMARY KEY (id),
    CONSTRAINT uq_univ_devoir_depot UNIQUE (devoir_id, inscription_id),
    CONSTRAINT uq_univ_devoir_depot_numero UNIQUE (etablissement_id, numero),
    CONSTRAINT ck_univ_devoir_depot_retour CHECK ((retour IS NULL) = (retour_le IS NULL)),
    CONSTRAINT fk_univ_devoir_depot_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_devoir_depot_devoir FOREIGN KEY (devoir_id) REFERENCES univ_devoir (id),
    CONSTRAINT fk_univ_devoir_depot_inscription FOREIGN KEY (inscription_id) REFERENCES univ_inscription (id)
);
CREATE INDEX idx_univ_devoir_depot_inscription ON univ_devoir_depot (inscription_id);
