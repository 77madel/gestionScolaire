-- Espace université : organisation des examens, convocations et anonymat des copies (EF-EVA-02 à 04).

CREATE TABLE univ_examen (
    evaluation_id    UUID      NOT NULL,
    etablissement_id UUID      NOT NULL,
    debut            TIMESTAMP NOT NULL,
    fin              TIMESTAMP NOT NULL,
    -- Le correcteur ne voit que des numéros de copie, jusqu'à la levée.
    anonyme          BOOLEAN   NOT NULL,
    leve_le          TIMESTAMP,
    -- Convocations envoyées : les étudiants voient l'heure, la salle et leur place.
    publie_le        TIMESTAMP,
    CONSTRAINT pk_univ_examen PRIMARY KEY (evaluation_id),
    CONSTRAINT ck_univ_examen_heures CHECK (fin > debut AND CAST(debut AS DATE) = CAST(fin AS DATE)),
    CONSTRAINT ck_univ_examen_levee CHECK (anonyme OR leve_le IS NULL),
    CONSTRAINT fk_univ_examen_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_examen_evaluation FOREIGN KEY (evaluation_id) REFERENCES univ_evaluation (id) ON DELETE CASCADE
);
CREATE INDEX idx_univ_examen_debut ON univ_examen (etablissement_id, debut);

CREATE TABLE univ_examen_salle (
    id               UUID    NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID    NOT NULL,
    evaluation_id    UUID    NOT NULL,
    salle_id         UUID    NOT NULL,
    -- Places utilisées : moins que la salle n'en compte, pour espacer les étudiants.
    places           INTEGER NOT NULL,
    CONSTRAINT pk_univ_examen_salle PRIMARY KEY (id),
    CONSTRAINT uq_univ_examen_salle UNIQUE (evaluation_id, salle_id),
    CONSTRAINT ck_univ_examen_salle_places CHECK (places > 0),
    CONSTRAINT fk_univ_examen_salle_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_examen_salle_examen FOREIGN KEY (evaluation_id) REFERENCES univ_examen (evaluation_id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_examen_salle_salle FOREIGN KEY (salle_id) REFERENCES salle (id)
);

CREATE TABLE univ_examen_surveillant (
    id               UUID NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL,
    evaluation_id    UUID NOT NULL,
    salle_id         UUID NOT NULL,
    enseignant_id    UUID NOT NULL,
    CONSTRAINT pk_univ_examen_surveillant PRIMARY KEY (id),
    CONSTRAINT uq_univ_examen_surveillant UNIQUE (evaluation_id, enseignant_id),
    CONSTRAINT fk_univ_examen_surveillant_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_examen_surveillant_salle FOREIGN KEY (evaluation_id, salle_id) REFERENCES univ_examen_salle (evaluation_id, salle_id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_examen_surveillant_enseignant FOREIGN KEY (enseignant_id) REFERENCES enseignant (id)
);
CREATE INDEX idx_univ_examen_surveillant_enseignant ON univ_examen_surveillant (enseignant_id);

-- id sert de référence neutre au correcteur : il ne dit rien de l'étudiant.
CREATE TABLE univ_examen_place (
    id               UUID       NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID       NOT NULL,
    evaluation_id    UUID       NOT NULL,
    inscription_id   UUID       NOT NULL,
    salle_id         UUID       NOT NULL,
    numero           INTEGER    NOT NULL,
    copie            VARCHAR(6) NOT NULL,
    CONSTRAINT pk_univ_examen_place PRIMARY KEY (id),
    CONSTRAINT uq_univ_examen_place_etudiant UNIQUE (evaluation_id, inscription_id),
    CONSTRAINT uq_univ_examen_place_numero UNIQUE (evaluation_id, salle_id, numero) DEFERRABLE INITIALLY DEFERRED,
    CONSTRAINT uq_univ_examen_place_copie UNIQUE (evaluation_id, copie),
    CONSTRAINT ck_univ_examen_place_numero CHECK (numero > 0),
    CONSTRAINT fk_univ_examen_place_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_examen_place_salle FOREIGN KEY (evaluation_id, salle_id) REFERENCES univ_examen_salle (evaluation_id, salle_id) DEFERRABLE INITIALLY DEFERRED,
    CONSTRAINT fk_univ_examen_place_inscription FOREIGN KEY (inscription_id) REFERENCES univ_inscription (id)
);
CREATE INDEX idx_univ_examen_place_inscription ON univ_examen_place (inscription_id);
