-- Espace université : appel, assiduité et justificatifs d'absence (EF-PRE-01 à 08).

CREATE TABLE univ_reglage_presence (
    etablissement_id UUID    NOT NULL,
    -- Heures laissées après la fin de la séance ; ensuite, l'appel exige un motif.
    delai_heures     INTEGER NOT NULL,
    -- En % des heures prévues d'un EC, absences non justifiées. Absents : le règlement ne prévoit pas d'exclusion.
    seuil_alerte     INTEGER,
    seuil_exclusion  INTEGER,
    CONSTRAINT pk_univ_reglage_presence PRIMARY KEY (etablissement_id),
    CONSTRAINT ck_univ_reglage_presence_delai CHECK (delai_heures BETWEEN 1 AND 720),
    CONSTRAINT ck_univ_reglage_presence_seuils CHECK ((seuil_alerte IS NULL) = (seuil_exclusion IS NULL)
        AND seuil_alerte >= 1 AND seuil_alerte < seuil_exclusion AND seuil_exclusion <= 100),
    CONSTRAINT fk_univ_reglage_presence_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);

CREATE TABLE univ_appel (
    seance_id        UUID      NOT NULL,
    etablissement_id UUID      NOT NULL,
    -- Augmente à chaque enregistrement : un appel resté hors connexion n'efface pas une correction plus récente.
    version          INTEGER   NOT NULL,
    fait_le          TIMESTAMP NOT NULL,
    fait_par_id      UUID,
    CONSTRAINT pk_univ_appel PRIMARY KEY (seance_id),
    CONSTRAINT fk_univ_appel_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_appel_seance FOREIGN KEY (seance_id) REFERENCES univ_seance (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_appel_auteur FOREIGN KEY (fait_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);

CREATE TABLE univ_presence (
    id               UUID        NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID        NOT NULL,
    seance_id        UUID        NOT NULL,
    inscription_id   UUID        NOT NULL,
    statut           VARCHAR(10) NOT NULL,
    minutes_retard   INTEGER,
    saisie_le        TIMESTAMP   NOT NULL,
    CONSTRAINT pk_univ_presence PRIMARY KEY (id),
    CONSTRAINT uq_univ_presence UNIQUE (seance_id, inscription_id),
    CONSTRAINT ck_univ_presence_statut CHECK (statut IN ('PRESENT', 'ABSENT', 'RETARD', 'DISPENSE')),
    CONSTRAINT ck_univ_presence_retard CHECK (minutes_retard IS NULL OR (statut = 'RETARD' AND minutes_retard > 0)),
    CONSTRAINT fk_univ_presence_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_presence_appel FOREIGN KEY (seance_id) REFERENCES univ_appel (seance_id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_presence_inscription FOREIGN KEY (inscription_id) REFERENCES univ_inscription (id)
);
CREATE INDEX idx_univ_presence_inscription ON univ_presence (inscription_id);

-- Un justificatif accepté couvre toutes les séances de l'étudiant entre ses deux dates.
CREATE TABLE univ_justificatif (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    eleve_id         UUID         NOT NULL,
    debut            DATE         NOT NULL,
    fin              DATE         NOT NULL,
    motif            VARCHAR(500) NOT NULL,
    fichier          VARCHAR(255),
    nom_fichier      VARCHAR(255),
    statut           VARCHAR(10)  NOT NULL,
    depose_le        TIMESTAMP    NOT NULL,
    depose_par_id    UUID,
    decision_motif   VARCHAR(500),
    decide_le        TIMESTAMP,
    decide_par_id    UUID,
    CONSTRAINT pk_univ_justificatif PRIMARY KEY (id),
    CONSTRAINT ck_univ_justificatif_dates CHECK (fin >= debut),
    CONSTRAINT ck_univ_justificatif_statut CHECK (statut IN ('DEPOSE', 'ACCEPTE', 'REFUSE')),
    CONSTRAINT ck_univ_justificatif_refus CHECK (statut <> 'REFUSE' OR decision_motif IS NOT NULL),
    CONSTRAINT fk_univ_justificatif_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_justificatif_eleve FOREIGN KEY (eleve_id) REFERENCES eleve (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_justificatif_depot FOREIGN KEY (depose_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL,
    CONSTRAINT fk_univ_justificatif_decision FOREIGN KEY (decide_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_univ_justificatif_eleve ON univ_justificatif (eleve_id);
CREATE INDEX idx_univ_justificatif_statut ON univ_justificatif (etablissement_id, statut);
