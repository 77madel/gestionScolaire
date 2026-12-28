-- Espace université : rôles composés par la direction et droits temporaires (EF-SEC-05).

-- Sans nom : droits propres à l'université pour un rôle de base, à la place de ceux par défaut.
CREATE TABLE univ_role (
    id               UUID        NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID        NOT NULL,
    base             VARCHAR(30) NOT NULL,
    nom              VARCHAR(60),
    -- Codes séparés par des virgules.
    droits           TEXT        NOT NULL,
    CONSTRAINT pk_univ_role PRIMARY KEY (id),
    CONSTRAINT ck_univ_role_base CHECK (base IN ('SECRETARIAT', 'RESPONSABLE_PEDAGOGIQUE')),
    CONSTRAINT fk_univ_role_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);
CREATE UNIQUE INDEX uq_univ_role_base ON univ_role (etablissement_id, base) WHERE nom IS NULL;
CREATE UNIQUE INDEX uq_univ_role_nom ON univ_role (etablissement_id, lower(nom)) WHERE nom IS NOT NULL;

CREATE TABLE univ_role_compte (
    utilisateur_id   UUID NOT NULL,
    etablissement_id UUID NOT NULL,
    role_id          UUID NOT NULL,
    CONSTRAINT pk_univ_role_compte PRIMARY KEY (utilisateur_id),
    CONSTRAINT fk_univ_role_compte_utilisateur FOREIGN KEY (utilisateur_id) REFERENCES utilisateur (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_role_compte_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_role_compte_role FOREIGN KEY (role_id) REFERENCES univ_role (id)
);
CREATE INDEX idx_univ_role_compte_role ON univ_role_compte (role_id);

-- S'éteint seul après son dernier jour ; la ligne reste comme trace jusqu'à son retrait.
CREATE TABLE univ_droit_temporaire (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    utilisateur_id   UUID         NOT NULL,
    droit            VARCHAR(40)  NOT NULL,
    jusqu_au         DATE         NOT NULL,
    motif            VARCHAR(200) NOT NULL,
    CONSTRAINT pk_univ_droit_temporaire PRIMARY KEY (id),
    CONSTRAINT uq_univ_droit_temporaire UNIQUE (utilisateur_id, droit),
    CONSTRAINT fk_univ_droit_temporaire_utilisateur FOREIGN KEY (utilisateur_id) REFERENCES utilisateur (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_droit_temporaire_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);
CREATE INDEX idx_univ_droit_temporaire ON univ_droit_temporaire (etablissement_id);
