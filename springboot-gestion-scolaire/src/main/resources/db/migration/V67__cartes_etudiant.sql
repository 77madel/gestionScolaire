-- Espace université : cartes d'étudiant liées à une inscription validée (EF-DOS-03, EF-DOS-04, PR-11).

CREATE TABLE univ_carte (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    inscription_id   UUID         NOT NULL,
    version          INTEGER      NOT NULL,
    -- Tiré au hasard et imprimé dans le QR code ; chaque nouvelle carte a le sien.
    code             VARCHAR(20)  NOT NULL,
    etat             VARCHAR(10)  NOT NULL,
    -- Ce que la carte imprimée montre : une différence avec le dossier la rend à réimprimer.
    contenu          TEXT         NOT NULL,
    editee_le        TIMESTAMP    NOT NULL,
    editee_par_id    UUID,
    CONSTRAINT pk_univ_carte PRIMARY KEY (id),
    CONSTRAINT uq_univ_carte_code UNIQUE (code),
    CONSTRAINT uq_univ_carte_version UNIQUE (inscription_id, version),
    CONSTRAINT ck_univ_carte_etat CHECK (etat IN ('ACTIVE', 'PERDUE', 'REMPLACEE')),
    CONSTRAINT fk_univ_carte_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_carte_inscription FOREIGN KEY (inscription_id) REFERENCES univ_inscription (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_carte_editee_par FOREIGN KEY (editee_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);

-- Une seule carte valable à la fois par inscription.
CREATE UNIQUE INDEX uq_univ_carte_active ON univ_carte (inscription_id) WHERE etat = 'ACTIVE';
