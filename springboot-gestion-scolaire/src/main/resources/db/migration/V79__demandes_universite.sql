-- Espace université : demandes et réclamations des étudiants (EF-REC-01 à 06, PR-21).

-- Sans ligne, les délais proposés au départ s'appliquent.
CREATE TABLE univ_reglage_demande (
    etablissement_id   UUID    NOT NULL,
    -- Jours laissés après la publication des résultats pour contester une note.
    contestation_jours INTEGER NOT NULL,
    -- Jours laissés à un service avant que la demande remonte à son responsable.
    remontee_jours     INTEGER NOT NULL,
    CONSTRAINT pk_univ_reglage_demande PRIMARY KEY (etablissement_id),
    CONSTRAINT ck_univ_reglage_demande_jours CHECK (contestation_jours BETWEEN 1 AND 365 AND remontee_jours BETWEEN 1 AND 90),
    CONSTRAINT fk_univ_reglage_demande_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);

CREATE TABLE univ_type_demande (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    position         INTEGER      NOT NULL,
    intitule         VARCHAR(100) NOT NULL,
    nature           VARCHAR(20)  NOT NULL,
    -- Délai annoncé à l'étudiant.
    delai_jours      INTEGER      NOT NULL,
    -- Services dans l'ordre, séparés par des virgules : chacun donne son avis, le dernier décide.
    circuit          VARCHAR(60)  NOT NULL,
    -- Document à joindre ; absent si rien n'est exigé.
    piece            VARCHAR(150),
    actif            BOOLEAN      NOT NULL,
    CONSTRAINT pk_univ_type_demande PRIMARY KEY (id),
    CONSTRAINT ck_univ_type_demande_nature CHECK (nature IN ('SIMPLE', 'CONTESTATION', 'CHANGEMENT_FILIERE', 'TRANSFERT')),
    CONSTRAINT ck_univ_type_demande_delai CHECK (delai_jours BETWEEN 1 AND 180),
    CONSTRAINT fk_univ_type_demande_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);
CREATE UNIQUE INDEX uq_univ_type_demande_intitule ON univ_type_demande (etablissement_id, LOWER(intitule));

CREATE TABLE univ_demande (
    id               UUID          NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID          NOT NULL,
    numero           VARCHAR(30)   NOT NULL,
    type_id          UUID          NOT NULL,
    eleve_id         UUID          NOT NULL,
    message          VARCHAR(2000) NOT NULL,
    -- Note contestée, formation voulue ou établissement d'accueil, tels que l'étudiant les a lus.
    cible            VARCHAR(500),
    pv_id            UUID,
    ec_id            UUID,
    formation_id     UUID,
    fichier          VARCHAR(255),
    nom_fichier      VARCHAR(255),
    statut           VARCHAR(10)   NOT NULL,
    deposee_le       TIMESTAMP     NOT NULL,
    echeance         DATE          NOT NULL,
    -- Copie du circuit au dépôt : un réglage changé ensuite ne déroute pas la demande.
    circuit          VARCHAR(60)   NOT NULL,
    etape            INTEGER       NOT NULL,
    etape_depuis     TIMESTAMP     NOT NULL,
    remontee_le      TIMESTAMP,
    reponse          VARCHAR(1000),
    reponse_fichier  VARCHAR(255),
    reponse_nom      VARCHAR(255),
    close_le         TIMESTAMP,
    close_par_id     UUID,
    CONSTRAINT pk_univ_demande PRIMARY KEY (id),
    CONSTRAINT uq_univ_demande_numero UNIQUE (etablissement_id, numero),
    CONSTRAINT ck_univ_demande_statut CHECK (statut IN ('RECUE', 'EN_COURS', 'ACCEPTEE', 'REFUSEE', 'RETIREE')),
    CONSTRAINT ck_univ_demande_close CHECK ((statut IN ('RECUE', 'EN_COURS')) = (close_le IS NULL)),
    CONSTRAINT ck_univ_demande_refus CHECK (statut <> 'REFUSEE' OR reponse IS NOT NULL),
    CONSTRAINT ck_univ_demande_note CHECK ((pv_id IS NULL) = (ec_id IS NULL)),
    CONSTRAINT fk_univ_demande_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_demande_type FOREIGN KEY (type_id) REFERENCES univ_type_demande (id),
    CONSTRAINT fk_univ_demande_eleve FOREIGN KEY (eleve_id) REFERENCES eleve (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_demande_pv FOREIGN KEY (pv_id) REFERENCES univ_pv (id),
    CONSTRAINT fk_univ_demande_ec FOREIGN KEY (ec_id) REFERENCES univ_ec (id),
    CONSTRAINT fk_univ_demande_formation FOREIGN KEY (formation_id) REFERENCES univ_formation (id),
    CONSTRAINT fk_univ_demande_close FOREIGN KEY (close_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_univ_demande_eleve ON univ_demande (eleve_id);
CREATE INDEX idx_univ_demande_statut ON univ_demande (etablissement_id, statut);
CREATE INDEX idx_univ_demande_type ON univ_demande (type_id);

CREATE TABLE univ_demande_avis (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    demande_id       UUID         NOT NULL,
    etape            INTEGER      NOT NULL,
    favorable        BOOLEAN      NOT NULL,
    commentaire      VARCHAR(1000),
    donne_le         TIMESTAMP    NOT NULL,
    donne_par_id     UUID,
    CONSTRAINT pk_univ_demande_avis PRIMARY KEY (id),
    CONSTRAINT uq_univ_demande_avis_etape UNIQUE (demande_id, etape),
    CONSTRAINT ck_univ_demande_avis_motif CHECK (favorable OR commentaire IS NOT NULL),
    CONSTRAINT fk_univ_demande_avis_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_demande_avis_demande FOREIGN KEY (demande_id) REFERENCES univ_demande (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_demande_avis_auteur FOREIGN KEY (donne_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
