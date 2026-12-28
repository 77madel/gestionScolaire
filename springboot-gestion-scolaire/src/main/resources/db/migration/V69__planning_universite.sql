-- Espace université : affectations des enseignants, contraintes et emploi du temps (EF-EDT-01 à 10, RG-PLA-01 à 03, PR-14, PR-15).

-- Permet de refuser deux créneaux qui se chevauchent pour un même identifiant.
CREATE EXTENSION IF NOT EXISTS btree_gist;

-- Le groupe porte déjà l'année et le semestre : l'affectation enseignant, EC, groupe et période est unique.
CREATE TABLE univ_affectation (
    id               UUID NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL,
    enseignant_id    UUID NOT NULL,
    ec_id            UUID NOT NULL,
    groupe_id        UUID NOT NULL,
    CONSTRAINT pk_univ_affectation PRIMARY KEY (id),
    CONSTRAINT uq_univ_affectation UNIQUE (enseignant_id, ec_id, groupe_id),
    CONSTRAINT fk_univ_affectation_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_affectation_enseignant FOREIGN KEY (enseignant_id) REFERENCES enseignant (id),
    CONSTRAINT fk_univ_affectation_ec FOREIGN KEY (ec_id) REFERENCES univ_ec (id),
    CONSTRAINT fk_univ_affectation_groupe FOREIGN KEY (groupe_id) REFERENCES univ_groupe (id)
);
CREATE INDEX idx_univ_affectation_groupe ON univ_affectation (groupe_id);

CREATE TABLE univ_jour_ferie (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    libelle          VARCHAR(100) NOT NULL,
    debut            DATE         NOT NULL,
    fin              DATE         NOT NULL,
    CONSTRAINT pk_univ_jour_ferie PRIMARY KEY (id),
    CONSTRAINT ck_univ_jour_ferie_dates CHECK (fin >= debut),
    CONSTRAINT fk_univ_jour_ferie_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);
CREATE INDEX idx_univ_jour_ferie_etablissement ON univ_jour_ferie (etablissement_id);

CREATE TABLE univ_indisponibilite (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    enseignant_id    UUID         NOT NULL,
    debut            DATE         NOT NULL,
    fin              DATE         NOT NULL,
    -- 1 = lundi ... 7 = dimanche ; absent : tous les jours de la période.
    jour             INTEGER,
    -- Absentes : toute la journée.
    heure_debut      TIME,
    heure_fin        TIME,
    motif            VARCHAR(200),
    CONSTRAINT pk_univ_indisponibilite PRIMARY KEY (id),
    CONSTRAINT ck_univ_indisponibilite_dates CHECK (fin >= debut),
    CONSTRAINT ck_univ_indisponibilite_jour CHECK (jour BETWEEN 1 AND 7),
    CONSTRAINT ck_univ_indisponibilite_heures CHECK ((heure_debut IS NULL) = (heure_fin IS NULL) AND heure_fin > heure_debut),
    CONSTRAINT fk_univ_indisponibilite_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_indisponibilite_enseignant FOREIGN KEY (enseignant_id) REFERENCES enseignant (id) ON DELETE CASCADE
);
CREATE INDEX idx_univ_indisponibilite_enseignant ON univ_indisponibilite (enseignant_id);

CREATE TABLE univ_seance (
    id               UUID        NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID        NOT NULL,
    annee_id         UUID        NOT NULL,
    -- Commun aux séances répétées chaque semaine ; une séance déplacée seule quitte sa série.
    serie_id         UUID,
    ec_id            UUID        NOT NULL,
    enseignant_id    UUID        NOT NULL,
    salle_id         UUID        NOT NULL,
    type             VARCHAR(2)  NOT NULL,
    debut            TIMESTAMP   NOT NULL,
    fin              TIMESTAMP   NOT NULL,
    statut           VARCHAR(10) NOT NULL DEFAULT 'PLANIFIEE',
    -- Une séance reportée ou annulée reste au planning, mais libère l'enseignant, la salle et les groupes.
    occupe           BOOLEAN     NOT NULL DEFAULT TRUE,
    publiee          BOOLEAN     NOT NULL DEFAULT FALSE,
    -- Motif du remplacement, quand l'enseignant n'est pas affecté à l'EC.
    remplacement     VARCHAR(500),
    motif            VARCHAR(500),
    -- Séance reportée ou annulée que celle-ci rattrape.
    origine_id       UUID,
    CONSTRAINT pk_univ_seance PRIMARY KEY (id),
    CONSTRAINT uq_univ_seance_creneau UNIQUE (id, debut, fin, occupe),
    CONSTRAINT ck_univ_seance_type CHECK (type IN ('CM', 'TD', 'TP')),
    CONSTRAINT ck_univ_seance_horaire CHECK (fin > debut AND CAST(debut AS DATE) = CAST(fin AS DATE)),
    CONSTRAINT ck_univ_seance_statut CHECK (statut IN ('PLANIFIEE', 'FAITE', 'REPORTEE', 'ANNULEE')),
    CONSTRAINT ck_univ_seance_occupe CHECK (occupe = (statut IN ('PLANIFIEE', 'FAITE'))),
    CONSTRAINT ex_univ_seance_enseignant EXCLUDE USING gist (enseignant_id WITH =, tsrange(debut, fin) WITH &&) WHERE (occupe),
    CONSTRAINT ex_univ_seance_salle EXCLUDE USING gist (salle_id WITH =, tsrange(debut, fin) WITH &&) WHERE (occupe),
    CONSTRAINT fk_univ_seance_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_seance_annee FOREIGN KEY (annee_id) REFERENCES annee_scolaire (id),
    CONSTRAINT fk_univ_seance_ec FOREIGN KEY (ec_id) REFERENCES univ_ec (id),
    CONSTRAINT fk_univ_seance_enseignant FOREIGN KEY (enseignant_id) REFERENCES enseignant (id),
    CONSTRAINT fk_univ_seance_salle FOREIGN KEY (salle_id) REFERENCES salle (id),
    CONSTRAINT fk_univ_seance_origine FOREIGN KEY (origine_id) REFERENCES univ_seance (id)
);
CREATE INDEX idx_univ_seance_annee ON univ_seance (annee_id, debut);
CREATE INDEX idx_univ_seance_serie ON univ_seance (serie_id);
-- Une séance n'est rattrapée qu'une fois.
CREATE UNIQUE INDEX uq_univ_seance_rattrapage ON univ_seance (origine_id) WHERE occupe;

-- Plusieurs groupes : regroupement déclaré. Le créneau suit celui de la séance, pour refuser un groupe déjà pris.
CREATE TABLE univ_seance_groupe (
    id               UUID      NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID      NOT NULL,
    seance_id        UUID      NOT NULL,
    groupe_id        UUID      NOT NULL,
    debut            TIMESTAMP NOT NULL,
    fin              TIMESTAMP NOT NULL,
    occupe           BOOLEAN   NOT NULL,
    CONSTRAINT pk_univ_seance_groupe PRIMARY KEY (id),
    CONSTRAINT uq_univ_seance_groupe UNIQUE (seance_id, groupe_id),
    CONSTRAINT ex_univ_seance_groupe EXCLUDE USING gist (groupe_id WITH =, tsrange(debut, fin) WITH &&) WHERE (occupe),
    CONSTRAINT fk_univ_seance_groupe_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_seance_groupe_seance FOREIGN KEY (seance_id, debut, fin, occupe)
        REFERENCES univ_seance (id, debut, fin, occupe) ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT fk_univ_seance_groupe_groupe FOREIGN KEY (groupe_id) REFERENCES univ_groupe (id)
);
