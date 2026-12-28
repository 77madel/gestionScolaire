-- Espace université : évaluation anonyme des enseignements par les étudiants (EF-ENS-09).
-- Rien ne relie un étudiant à ses réponses : qui a répondu et ce qui a été répondu sont dans des tables sans clé commune,
-- les notes ne sont que des nombres de réponses, et aucune de ces tables ne garde l'heure.

CREATE TABLE univ_reglage_enquete (
    etablissement_id UUID    NOT NULL,
    -- Une affirmation par ligne, notée de 1 à 5.
    questions        TEXT    NOT NULL,
    minimum          INTEGER NOT NULL,
    commentaires     BOOLEAN NOT NULL,
    CONSTRAINT pk_univ_reglage_enquete PRIMARY KEY (etablissement_id),
    CONSTRAINT ck_univ_reglage_enquete CHECK (minimum BETWEEN 3 AND 50 AND questions <> ''),
    CONSTRAINT fk_univ_reglage_enquete_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);

-- Questions, minimum et commentaires sont copiés du réglage : ils ne changent plus en cours de route.
CREATE TABLE univ_enquete (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    annee_id         UUID         NOT NULL,
    titre            VARCHAR(100) NOT NULL,
    -- Absente : toutes les formations. semestre : 1 ou 2 de l'année ; absent : les deux.
    formation_id     UUID,
    semestre         INTEGER,
    debut            DATE         NOT NULL,
    fin              DATE         NOT NULL,
    questions        TEXT         NOT NULL,
    minimum          INTEGER      NOT NULL,
    commentaires     BOOLEAN      NOT NULL,
    -- Arrêtée avant sa fin.
    arretee_le       TIMESTAMP,
    annoncee_le      TIMESTAMP,
    rappelee_le      TIMESTAMP,
    -- Terminée pour de bon : la liste de ceux qui ont répondu est effacée et les enseignants sont prévenus.
    conclue_le       TIMESTAMP,
    cree_le          TIMESTAMP    NOT NULL,
    CONSTRAINT pk_univ_enquete PRIMARY KEY (id),
    CONSTRAINT ck_univ_enquete CHECK (fin >= debut AND semestre IN (1, 2) AND minimum BETWEEN 3 AND 50),
    CONSTRAINT fk_univ_enquete_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_enquete_annee FOREIGN KEY (annee_id) REFERENCES annee_scolaire (id),
    CONSTRAINT fk_univ_enquete_formation FOREIGN KEY (formation_id) REFERENCES univ_formation (id)
);
CREATE INDEX idx_univ_enquete_annee ON univ_enquete (annee_id);

-- Qui a déjà répondu, pour qu'il ne réponde qu'une fois. Effacée à la fin.
CREATE TABLE univ_enquete_participation (
    id               UUID        NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID        NOT NULL,
    enquete_id       UUID        NOT NULL,
    ec_code          VARCHAR(20) NOT NULL,
    enseignant_id    UUID        NOT NULL,
    inscription_id   UUID        NOT NULL,
    CONSTRAINT pk_univ_enquete_participation PRIMARY KEY (id),
    CONSTRAINT uq_univ_enquete_participation UNIQUE (enquete_id, inscription_id, ec_code, enseignant_id),
    CONSTRAINT fk_univ_enquete_participation_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_enquete_participation_enquete FOREIGN KEY (enquete_id) REFERENCES univ_enquete (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_enquete_participation_enseignant FOREIGN KEY (enseignant_id) REFERENCES enseignant (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_enquete_participation_inscription FOREIGN KEY (inscription_id) REFERENCES univ_inscription (id) ON DELETE CASCADE
);

-- Combien d'étudiants ont donné cette note à cette question.
CREATE TABLE univ_enquete_compte (
    id               UUID        NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID        NOT NULL,
    enquete_id       UUID        NOT NULL,
    ec_code          VARCHAR(20) NOT NULL,
    enseignant_id    UUID        NOT NULL,
    question         INTEGER     NOT NULL,
    note             INTEGER     NOT NULL,
    nombre           INTEGER     NOT NULL,
    CONSTRAINT pk_univ_enquete_compte PRIMARY KEY (id),
    CONSTRAINT uq_univ_enquete_compte UNIQUE (enquete_id, ec_code, enseignant_id, question, note),
    CONSTRAINT ck_univ_enquete_compte CHECK (question >= 0 AND note BETWEEN 1 AND 5 AND nombre >= 0),
    CONSTRAINT fk_univ_enquete_compte_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_enquete_compte_enquete FOREIGN KEY (enquete_id) REFERENCES univ_enquete (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_enquete_compte_enseignant FOREIGN KEY (enseignant_id) REFERENCES enseignant (id) ON DELETE CASCADE
);

CREATE TABLE univ_enquete_commentaire (
    id               UUID          NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID          NOT NULL,
    enquete_id       UUID          NOT NULL,
    ec_code          VARCHAR(20)   NOT NULL,
    enseignant_id    UUID          NOT NULL,
    texte            VARCHAR(1000) NOT NULL,
    CONSTRAINT pk_univ_enquete_commentaire PRIMARY KEY (id),
    CONSTRAINT fk_univ_enquete_commentaire_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_enquete_commentaire_enquete FOREIGN KEY (enquete_id) REFERENCES univ_enquete (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_enquete_commentaire_enseignant FOREIGN KEY (enseignant_id) REFERENCES enseignant (id) ON DELETE CASCADE
);
CREATE INDEX idx_univ_enquete_commentaire ON univ_enquete_commentaire (enquete_id, enseignant_id);
