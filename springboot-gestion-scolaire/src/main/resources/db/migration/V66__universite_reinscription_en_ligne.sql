-- Espace université : réinscription en ligne d'un étudiant déjà connu (EF-INS-05).

-- Coordonnées tenues à jour par l'étudiant ; son adresse reste dans son dossier commun (eleve).
CREATE TABLE univ_coordonnees (
    eleve_id         UUID        NOT NULL,
    etablissement_id UUID        NOT NULL,
    telephone        VARCHAR(20) NOT NULL,
    email            VARCHAR(150),
    garant_nom       VARCHAR(150),
    garant_lien      VARCHAR(15),
    garant_telephone VARCHAR(20),
    mise_a_jour_le   TIMESTAMP   NOT NULL,
    CONSTRAINT pk_univ_coordonnees PRIMARY KEY (eleve_id),
    CONSTRAINT fk_univ_coordonnees_eleve FOREIGN KEY (eleve_id) REFERENCES eleve (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_coordonnees_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);

-- Décision de passage ou de redoublement, que l'étudiant confirme ensuite lui-même.
CREATE TABLE univ_reinscription (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    annee_id         UUID         NOT NULL,
    eleve_id         UUID         NOT NULL,
    formation_id     UUID         NOT NULL,
    niveau           INTEGER      NOT NULL,
    decision         VARCHAR(500) NOT NULL,
    limite           DATE         NOT NULL,
    -- Seule l'empreinte du code est gardée ; null tant qu'aucun code n'a été remis.
    code_empreinte   VARCHAR(64),
    confirmee_le     TIMESTAMP,
    inscription_id   UUID,
    CONSTRAINT pk_univ_reinscription PRIMARY KEY (id),
    CONSTRAINT uq_univ_reinscription UNIQUE (annee_id, eleve_id, formation_id),
    CONSTRAINT fk_univ_reinscription_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_reinscription_annee FOREIGN KEY (annee_id) REFERENCES annee_scolaire (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_reinscription_eleve FOREIGN KEY (eleve_id) REFERENCES eleve (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_reinscription_formation FOREIGN KEY (formation_id) REFERENCES univ_formation (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_reinscription_inscription FOREIGN KEY (inscription_id) REFERENCES univ_inscription (id) ON DELETE SET NULL
);
CREATE INDEX idx_univ_reinscription_eleve ON univ_reinscription (eleve_id);
