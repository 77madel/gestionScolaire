-- Espace université : dossiers des enseignants, contrats, validation des heures et états de vacation (EF-ENS-01 à 08).

-- Poids d'une heure de cours, de TD ou de TP dans le service, en %. Sans ligne, une heure compte pour une heure.
CREATE TABLE univ_reglage_vacation (
    etablissement_id UUID    NOT NULL,
    poids_cm         INTEGER NOT NULL,
    poids_td         INTEGER NOT NULL,
    poids_tp         INTEGER NOT NULL,
    alerte_jours     INTEGER NOT NULL,
    CONSTRAINT pk_univ_reglage_vacation PRIMARY KEY (etablissement_id),
    CONSTRAINT ck_univ_reglage_vacation CHECK (poids_cm BETWEEN 1 AND 300 AND poids_td BETWEEN 1 AND 300 AND poids_tp BETWEEN 1 AND 300 AND alerte_jours BETWEEN 1 AND 365),
    CONSTRAINT fk_univ_reglage_vacation_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);

-- Règles d'un statut. heures_dues : service de l'année, non payé en plus ; heures_max : charge à ne pas dépasser sans motif.
CREATE TABLE univ_regle_service (
    id               UUID          NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID          NOT NULL,
    statut           VARCHAR(15)   NOT NULL,
    heures_dues      INTEGER,
    heures_max       INTEGER,
    contrat_exige    BOOLEAN       NOT NULL,
    retenue          NUMERIC(5, 2) NOT NULL,
    pieces           VARCHAR(200)  NOT NULL,
    CONSTRAINT pk_univ_regle_service PRIMARY KEY (id),
    CONSTRAINT uq_univ_regle_service UNIQUE (etablissement_id, statut),
    CONSTRAINT ck_univ_regle_service_statut CHECK (statut IN ('PERMANENT', 'VACATAIRE', 'MISSIONNAIRE')),
    CONSTRAINT ck_univ_regle_service_valeurs CHECK (heures_dues BETWEEN 0 AND 2000 AND heures_max BETWEEN 1 AND 2000 AND retenue BETWEEN 0 AND 99),
    CONSTRAINT fk_univ_regle_service_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);

-- Prix d'une heure à partir d'une date. Sans grade ou sans type, il vaut pour tous.
CREATE TABLE univ_taux_vacation (
    id               UUID    NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID    NOT NULL,
    grade            VARCHAR(100),
    type             VARCHAR(2),
    montant          INTEGER NOT NULL,
    depuis           DATE    NOT NULL,
    CONSTRAINT pk_univ_taux_vacation PRIMARY KEY (id),
    CONSTRAINT ck_univ_taux_vacation CHECK (montant > 0 AND type IN ('CM', 'TD', 'TP')),
    CONSTRAINT fk_univ_taux_vacation_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);
CREATE UNIQUE INDEX uq_univ_taux_vacation ON univ_taux_vacation (etablissement_id, lower(coalesce(grade, '')), coalesce(type, ''), depuis);

-- Ce que la fiche commune de l'enseignant ne dit pas. heures_dues et heures_max remplacent celles du statut.
CREATE TABLE univ_dossier_enseignant (
    enseignant_id    UUID        NOT NULL,
    etablissement_id UUID        NOT NULL,
    statut           VARCHAR(15) NOT NULL,
    grade            VARCHAR(100),
    diplome          VARCHAR(200),
    organisme        VARCHAR(150),
    adresse          VARCHAR(200),
    paiement         VARCHAR(200),
    heures_dues      INTEGER,
    heures_max       INTEGER,
    CONSTRAINT pk_univ_dossier_enseignant PRIMARY KEY (enseignant_id),
    CONSTRAINT ck_univ_dossier_enseignant_statut CHECK (statut IN ('PERMANENT', 'VACATAIRE', 'MISSIONNAIRE')),
    CONSTRAINT ck_univ_dossier_enseignant_heures CHECK (heures_dues BETWEEN 0 AND 2000 AND heures_max BETWEEN 1 AND 2000),
    CONSTRAINT fk_univ_dossier_enseignant_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_dossier_enseignant_enseignant FOREIGN KEY (enseignant_id) REFERENCES enseignant (id) ON DELETE CASCADE
);

CREATE TABLE univ_piece_enseignant (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    enseignant_id    UUID         NOT NULL,
    type             VARCHAR(15)  NOT NULL,
    fichier          VARCHAR(255) NOT NULL,
    nom_fichier      VARCHAR(255) NOT NULL,
    deposee_le       TIMESTAMP    NOT NULL,
    CONSTRAINT pk_univ_piece_enseignant PRIMARY KEY (id),
    CONSTRAINT ck_univ_piece_enseignant_type CHECK (type IN ('IDENTITE', 'DIPLOME', 'CV', 'AUTORISATION', 'BANQUE', 'AUTRE')),
    CONSTRAINT fk_univ_piece_enseignant_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_piece_enseignant_enseignant FOREIGN KEY (enseignant_id) REFERENCES enseignant (id)
);
CREATE INDEX idx_univ_piece_enseignant ON univ_piece_enseignant (enseignant_id);

-- taux : prix d'une heure propre à ce contrat ; sinon celui du grade s'applique.
CREATE TABLE univ_contrat (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    enseignant_id    UUID         NOT NULL,
    numero           VARCHAR(30)  NOT NULL,
    objet            VARCHAR(300) NOT NULL,
    debut            DATE         NOT NULL,
    fin              DATE,
    heures           INTEGER,
    taux             INTEGER,
    fichier          VARCHAR(255),
    nom_fichier      VARCHAR(255),
    -- Dernier jour couvert, quand le contrat s'arrête avant sa fin.
    arrete_le        DATE,
    motif            VARCHAR(500),
    alerte_le        TIMESTAMP,
    cree_le          TIMESTAMP    NOT NULL,
    CONSTRAINT pk_univ_contrat PRIMARY KEY (id),
    CONSTRAINT uq_univ_contrat_numero UNIQUE (etablissement_id, numero),
    CONSTRAINT ck_univ_contrat_dates CHECK (fin >= debut AND arrete_le >= debut),
    CONSTRAINT ck_univ_contrat_valeurs CHECK (heures > 0 AND taux > 0),
    CONSTRAINT ck_univ_contrat_arret CHECK ((arrete_le IS NULL) = (motif IS NULL)),
    CONSTRAINT ck_univ_contrat_fichier CHECK ((fichier IS NULL) = (nom_fichier IS NULL)),
    CONSTRAINT fk_univ_contrat_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_contrat_enseignant FOREIGN KEY (enseignant_id) REFERENCES enseignant (id)
);
CREATE INDEX idx_univ_contrat_enseignant ON univ_contrat (enseignant_id);

-- Une séance faite : le responsable la valide, puis une autre personne de la direction l'approuve.
CREATE TABLE univ_heure_validee (
    seance_id        UUID      NOT NULL,
    etablissement_id UUID      NOT NULL,
    annee_id         UUID      NOT NULL,
    enseignant_id    UUID      NOT NULL,
    validee_le       TIMESTAMP NOT NULL,
    validee_par_id   UUID,
    approuvee_le     TIMESTAMP,
    approuvee_par_id UUID,
    CONSTRAINT pk_univ_heure_validee PRIMARY KEY (seance_id),
    CONSTRAINT ck_univ_heure_validee_personnes CHECK (approuvee_par_id <> validee_par_id),
    CONSTRAINT fk_univ_heure_validee_seance FOREIGN KEY (seance_id) REFERENCES univ_seance (id),
    CONSTRAINT fk_univ_heure_validee_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_heure_validee_annee FOREIGN KEY (annee_id) REFERENCES annee_scolaire (id),
    CONSTRAINT fk_univ_heure_validee_enseignant FOREIGN KEY (enseignant_id) REFERENCES enseignant (id),
    CONSTRAINT fk_univ_heure_validee_validee_par FOREIGN KEY (validee_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL,
    CONSTRAINT fk_univ_heure_validee_approuvee_par FOREIGN KEY (approuvee_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_univ_heure_validee_annee ON univ_heure_validee (annee_id, enseignant_id);

CREATE TABLE univ_etat_vacation (
    id               UUID          NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID          NOT NULL,
    annee_id         UUID          NOT NULL,
    enseignant_id    UUID          NOT NULL,
    numero           VARCHAR(30)   NOT NULL,
    jusqu_au         DATE          NOT NULL,
    statut           VARCHAR(10)   NOT NULL,
    brut             BIGINT        NOT NULL,
    taux_retenue     NUMERIC(5, 2) NOT NULL,
    retenue          BIGINT        NOT NULL,
    cree_le          TIMESTAMP     NOT NULL,
    cree_par_id      UUID,
    paye_le          DATE,
    paye_par_id      UUID,
    mode             VARCHAR(15),
    reference        VARCHAR(100),
    motif            VARCHAR(500),
    CONSTRAINT pk_univ_etat_vacation PRIMARY KEY (id),
    CONSTRAINT uq_univ_etat_vacation_numero UNIQUE (etablissement_id, numero),
    CONSTRAINT ck_univ_etat_vacation_statut CHECK (statut IN ('A_PAYER', 'PAYE', 'ANNULE')),
    CONSTRAINT ck_univ_etat_vacation_montants CHECK (brut > 0 AND retenue >= 0 AND retenue < brut),
    CONSTRAINT ck_univ_etat_vacation_paye CHECK (statut <> 'PAYE' OR (paye_le IS NOT NULL AND mode IS NOT NULL)),
    CONSTRAINT ck_univ_etat_vacation_annule CHECK (statut <> 'ANNULE' OR motif IS NOT NULL),
    CONSTRAINT fk_univ_etat_vacation_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_etat_vacation_annee FOREIGN KEY (annee_id) REFERENCES annee_scolaire (id),
    CONSTRAINT fk_univ_etat_vacation_enseignant FOREIGN KEY (enseignant_id) REFERENCES enseignant (id),
    CONSTRAINT fk_univ_etat_vacation_cree_par FOREIGN KEY (cree_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL,
    CONSTRAINT fk_univ_etat_vacation_paye_par FOREIGN KEY (paye_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_univ_etat_vacation_annee ON univ_etat_vacation (annee_id);

-- service : minutes comptées dans le service ; payees : minutes au-delà du service, au prix de l'heure en vigueur ce jour-là.
CREATE TABLE univ_etat_ligne (
    id               UUID    NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID    NOT NULL,
    etat_id          UUID    NOT NULL,
    seance_id        UUID    NOT NULL,
    contrat_id       UUID,
    service          INTEGER NOT NULL,
    payees           INTEGER NOT NULL,
    taux             INTEGER NOT NULL,
    montant          BIGINT  NOT NULL,
    -- Faux quand l'état est annulé : la séance peut alors entrer dans un autre.
    active           BOOLEAN NOT NULL,
    CONSTRAINT pk_univ_etat_ligne PRIMARY KEY (id),
    CONSTRAINT fk_univ_etat_ligne_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_etat_ligne_etat FOREIGN KEY (etat_id) REFERENCES univ_etat_vacation (id),
    CONSTRAINT fk_univ_etat_ligne_seance FOREIGN KEY (seance_id) REFERENCES univ_seance (id),
    CONSTRAINT fk_univ_etat_ligne_contrat FOREIGN KEY (contrat_id) REFERENCES univ_contrat (id)
);
-- Une heure ne se paie qu'une fois.
CREATE UNIQUE INDEX uq_univ_etat_ligne_seance ON univ_etat_ligne (seance_id) WHERE active;
CREATE INDEX idx_univ_etat_ligne_etat ON univ_etat_ligne (etat_id);

-- Motif d'une affectation qui dépasse la charge maximale de l'enseignant.
ALTER TABLE univ_affectation ADD COLUMN derogation VARCHAR(500);
