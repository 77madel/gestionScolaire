-- Étape 8 du plan "profils d'établissement" : module université (système LMD).
--
-- Offre de formation : parcours (domaine, mention, parcours) -> semestres S1..S10, chacun
-- rattaché à un niveau universitaire (L1 = S1 et S2...) -> unités d'enseignement (UE, crédits)
-- -> éléments constitutifs (ECUE, coefficient). Les notes se saisissent par ECUE et par session
-- (normale puis rattrapage). Les résultats (UE acquises, compensation, crédits, passage) se
-- calculent à la demande à partir de ces notes et des réglages de l'établissement.

CREATE TABLE lmd_parcours (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    domaine          VARCHAR(120) NOT NULL,
    mention          VARCHAR(120) NOT NULL,
    libelle          VARCHAR(120) NOT NULL,
    CONSTRAINT pk_lmd_parcours PRIMARY KEY (id),
    CONSTRAINT uq_lmd_parcours UNIQUE (etablissement_id, domaine, mention, libelle),
    CONSTRAINT fk_lmd_parcours_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);

-- Groupes (classes) suivant un parcours. Un parcours sans groupe associé couvre tous les
-- groupes du niveau de ses semestres (cas d'un seul parcours par niveau).
CREATE TABLE lmd_parcours_classe (
    parcours_id UUID NOT NULL,
    classe_id   UUID NOT NULL,
    CONSTRAINT pk_lmd_parcours_classe PRIMARY KEY (parcours_id, classe_id),
    CONSTRAINT fk_lmd_parcours_classe_parcours FOREIGN KEY (parcours_id) REFERENCES lmd_parcours (id) ON DELETE CASCADE,
    CONSTRAINT fk_lmd_parcours_classe_classe FOREIGN KEY (classe_id) REFERENCES classe (id) ON DELETE CASCADE
);

CREATE TABLE lmd_semestre (
    id               UUID        NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID        NOT NULL,
    parcours_id      UUID        NOT NULL,
    niveau_id        UUID        NOT NULL,
    numero           INTEGER     NOT NULL,
    CONSTRAINT pk_lmd_semestre PRIMARY KEY (id),
    CONSTRAINT uq_lmd_semestre UNIQUE (parcours_id, numero),
    CONSTRAINT ck_lmd_semestre_numero CHECK (numero BETWEEN 1 AND 10),
    CONSTRAINT fk_lmd_semestre_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_lmd_semestre_parcours FOREIGN KEY (parcours_id) REFERENCES lmd_parcours (id) ON DELETE CASCADE,
    CONSTRAINT fk_lmd_semestre_niveau FOREIGN KEY (niveau_id) REFERENCES niveau (id)
);

CREATE TABLE lmd_ue (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    semestre_id      UUID         NOT NULL,
    code             VARCHAR(20)  NOT NULL,
    libelle          VARCHAR(150) NOT NULL,
    credits          INTEGER      NOT NULL,
    CONSTRAINT pk_lmd_ue PRIMARY KEY (id),
    CONSTRAINT uq_lmd_ue UNIQUE (semestre_id, code),
    CONSTRAINT ck_lmd_ue_credits CHECK (credits BETWEEN 1 AND 30),
    CONSTRAINT fk_lmd_ue_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_lmd_ue_semestre FOREIGN KEY (semestre_id) REFERENCES lmd_semestre (id) ON DELETE CASCADE
);

CREATE TABLE lmd_ecue (
    id               UUID          NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID          NOT NULL,
    ue_id            UUID          NOT NULL,
    libelle          VARCHAR(150)  NOT NULL,
    coefficient      NUMERIC(5, 2) NOT NULL DEFAULT 1,
    CONSTRAINT pk_lmd_ecue PRIMARY KEY (id),
    CONSTRAINT ck_lmd_ecue_coefficient CHECK (coefficient > 0),
    CONSTRAINT fk_lmd_ecue_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_lmd_ecue_ue FOREIGN KEY (ue_id) REFERENCES lmd_ue (id) ON DELETE CASCADE
);

CREATE TABLE lmd_note (
    id                UUID          NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id  UUID          NOT NULL,
    ecue_id           UUID          NOT NULL,
    eleve_id          UUID          NOT NULL,
    annee_scolaire_id UUID          NOT NULL,
    session           VARCHAR(12)   NOT NULL,
    valeur            NUMERIC(5, 2) NOT NULL,
    date_saisie       DATE          NOT NULL,
    CONSTRAINT pk_lmd_note PRIMARY KEY (id),
    CONSTRAINT uq_lmd_note UNIQUE (ecue_id, eleve_id, annee_scolaire_id, session),
    CONSTRAINT ck_lmd_note_session CHECK (session IN ('NORMALE', 'RATTRAPAGE')),
    CONSTRAINT ck_lmd_note_valeur CHECK (valeur BETWEEN 0 AND 20),
    CONSTRAINT fk_lmd_note_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_lmd_note_ecue FOREIGN KEY (ecue_id) REFERENCES lmd_ecue (id) ON DELETE CASCADE,
    CONSTRAINT fk_lmd_note_eleve FOREIGN KEY (eleve_id) REFERENCES eleve (id) ON DELETE CASCADE,
    CONSTRAINT fk_lmd_note_annee FOREIGN KEY (annee_scolaire_id) REFERENCES annee_scolaire (id) ON DELETE CASCADE
);

CREATE INDEX idx_lmd_note_eleve ON lmd_note (etablissement_id, eleve_id);

-- Réglages LMD propres à chaque établissement (une ligne au plus ; valeurs par défaut sinon).
CREATE TABLE lmd_parametres (
    etablissement_id  UUID          NOT NULL,
    seuil_validation  NUMERIC(4, 2) NOT NULL DEFAULT 10,
    compensation      BOOLEAN       NOT NULL DEFAULT TRUE,
    regle_rattrapage  VARCHAR(20)   NOT NULL DEFAULT 'MEILLEURE_NOTE',
    dette_credits_max INTEGER       NOT NULL DEFAULT 15,
    CONSTRAINT pk_lmd_parametres PRIMARY KEY (etablissement_id),
    CONSTRAINT ck_lmd_parametres_seuil CHECK (seuil_validation BETWEEN 0 AND 20),
    CONSTRAINT ck_lmd_parametres_rattrapage CHECK (regle_rattrapage IN ('MEILLEURE_NOTE', 'NOTE_RATTRAPAGE')),
    CONSTRAINT ck_lmd_parametres_dette CHECK (dette_credits_max BETWEEN 0 AND 60),
    CONSTRAINT fk_lmd_parametres_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);
