-- Espace université, lot 2 : années académiques, calendrier, tarifs, groupes, admissions, inscriptions.
--
-- Une année académique reste une ligne de annee_scolaire (partagée avec les écrans communs) ; son
-- état universitaire est tenu à part, car plusieurs années peuvent être ouvertes en même temps.
-- Les montants sont en francs CFA, sans décimale.

CREATE TABLE univ_annee (
    annee_id         UUID        NOT NULL,
    etablissement_id UUID        NOT NULL,
    etat             VARCHAR(12) NOT NULL,
    CONSTRAINT pk_univ_annee PRIMARY KEY (annee_id),
    CONSTRAINT ck_univ_annee_etat CHECK (etat IN ('PREPARATION', 'OUVERTE', 'CLOTUREE')),
    CONSTRAINT fk_univ_annee_annee FOREIGN KEY (annee_id) REFERENCES annee_scolaire (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_annee_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);

-- formation_id absent : calendrier commun. Présent : calendrier propre à la formation, qui remplace le commun.
CREATE TABLE univ_periode (
    id               UUID        NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID        NOT NULL,
    annee_id         UUID        NOT NULL,
    formation_id     UUID,
    semestre         INTEGER     NOT NULL,
    type             VARCHAR(20) NOT NULL,
    debut            DATE        NOT NULL,
    fin              DATE        NOT NULL,
    CONSTRAINT pk_univ_periode PRIMARY KEY (id),
    CONSTRAINT ck_univ_periode_semestre CHECK (semestre IN (1, 2)),
    CONSTRAINT ck_univ_periode_type CHECK (type IN ('COURS', 'SESSION_NORMALE', 'RATTRAPAGE')),
    CONSTRAINT ck_univ_periode_dates CHECK (fin >= debut),
    CONSTRAINT fk_univ_periode_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_periode_annee FOREIGN KEY (annee_id) REFERENCES annee_scolaire (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_periode_formation FOREIGN KEY (formation_id) REFERENCES univ_formation (id) ON DELETE CASCADE
);
CREATE UNIQUE INDEX uq_univ_periode_commune ON univ_periode (annee_id, semestre, type) WHERE formation_id IS NULL;
CREATE UNIQUE INDEX uq_univ_periode_formation ON univ_periode (annee_id, formation_id, semestre, type) WHERE formation_id IS NOT NULL;

CREATE TABLE univ_tarif (
    id               UUID    NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID    NOT NULL,
    annee_id         UUID    NOT NULL,
    formation_id     UUID    NOT NULL,
    niveau           INTEGER NOT NULL,
    montant          BIGINT  NOT NULL,
    -- À verser avant la validation de l'inscription.
    minimum          BIGINT  NOT NULL,
    CONSTRAINT pk_univ_tarif PRIMARY KEY (id),
    CONSTRAINT uq_univ_tarif UNIQUE (annee_id, formation_id, niveau),
    CONSTRAINT ck_univ_tarif_montants CHECK (minimum >= 0 AND montant >= minimum),
    CONSTRAINT fk_univ_tarif_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_tarif_annee FOREIGN KEY (annee_id) REFERENCES annee_scolaire (id),
    CONSTRAINT fk_univ_tarif_formation FOREIGN KEY (formation_id) REFERENCES univ_formation (id)
);

CREATE TABLE univ_groupe (
    id               UUID        NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID        NOT NULL,
    annee_id         UUID        NOT NULL,
    formation_id     UUID        NOT NULL,
    semestre         INTEGER     NOT NULL,
    type             VARCHAR(2)  NOT NULL,
    code             VARCHAR(20) NOT NULL,
    capacite         INTEGER     NOT NULL,
    CONSTRAINT pk_univ_groupe PRIMARY KEY (id),
    CONSTRAINT uq_univ_groupe UNIQUE (annee_id, formation_id, semestre, type, code),
    CONSTRAINT ck_univ_groupe_semestre CHECK (semestre BETWEEN 1 AND 12),
    CONSTRAINT ck_univ_groupe_type CHECK (type IN ('CM', 'TD', 'TP')),
    CONSTRAINT ck_univ_groupe_capacite CHECK (capacite > 0),
    CONSTRAINT fk_univ_groupe_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_groupe_annee FOREIGN KEY (annee_id) REFERENCES annee_scolaire (id),
    CONSTRAINT fk_univ_groupe_formation FOREIGN KEY (formation_id) REFERENCES univ_formation (id)
);

CREATE TABLE univ_campagne (
    id               UUID    NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID    NOT NULL,
    annee_id         UUID    NOT NULL,
    formation_id     UUID    NOT NULL,
    niveau           INTEGER NOT NULL,
    debut            DATE    NOT NULL,
    fin              DATE    NOT NULL,
    capacite         INTEGER NOT NULL,
    CONSTRAINT pk_univ_campagne PRIMARY KEY (id),
    CONSTRAINT uq_univ_campagne UNIQUE (annee_id, formation_id, niveau),
    CONSTRAINT ck_univ_campagne_dates CHECK (fin >= debut),
    CONSTRAINT ck_univ_campagne_capacite CHECK (capacite > 0),
    CONSTRAINT fk_univ_campagne_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_campagne_annee FOREIGN KEY (annee_id) REFERENCES annee_scolaire (id),
    CONSTRAINT fk_univ_campagne_formation FOREIGN KEY (formation_id) REFERENCES univ_formation (id)
);

CREATE TABLE univ_campagne_piece (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    campagne_id      UUID         NOT NULL,
    intitule         VARCHAR(120) NOT NULL,
    obligatoire      BOOLEAN      NOT NULL DEFAULT TRUE,
    CONSTRAINT pk_univ_campagne_piece PRIMARY KEY (id),
    CONSTRAINT uq_univ_campagne_piece UNIQUE (campagne_id, intitule),
    CONSTRAINT fk_univ_campagne_piece_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_campagne_piece_campagne FOREIGN KEY (campagne_id) REFERENCES univ_campagne (id) ON DELETE CASCADE
);

-- Un brouillon peut être incomplet : seuls le nom et le prénom sont exigés avant l'envoi.
CREATE TABLE univ_candidature (
    id                  UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id    UUID         NOT NULL,
    campagne_id         UUID         NOT NULL,
    numero              VARCHAR(20)  NOT NULL,
    statut              VARCHAR(15)  NOT NULL DEFAULT 'BROUILLON',
    -- Renseigné si le candidat est déjà étudiant, ou à son inscription.
    eleve_id            UUID,
    nom                 VARCHAR(100) NOT NULL,
    prenom              VARCHAR(100) NOT NULL,
    date_naissance      DATE,
    lieu_naissance      VARCHAR(100),
    sexe                VARCHAR(5),
    nationalite         VARCHAR(60),
    telephone           VARCHAR(20),
    email               VARCHAR(150),
    adresse             VARCHAR(255),
    garant_nom          VARCHAR(150),
    garant_lien         VARCHAR(20),
    garant_telephone    VARCHAR(20),
    diplome             VARCHAR(80),
    diplome_numero      VARCHAR(60),
    diplome_serie       VARCHAR(80),
    diplome_annee       INTEGER,
    diplome_mention     VARCHAR(40),
    diplome_moyenne     NUMERIC(4, 2),
    motif_decision      VARCHAR(500),
    equivalence         VARCHAR(500),
    credits_reconnus    INTEGER,
    creee_par_id        UUID,
    decidee_par_id      UUID,
    decidee_le          TIMESTAMP,
    notifiee_le         TIMESTAMP,
    CONSTRAINT pk_univ_candidature PRIMARY KEY (id),
    CONSTRAINT uq_univ_candidature_numero UNIQUE (etablissement_id, numero),
    CONSTRAINT ck_univ_candidature_statut CHECK (statut IN ('BROUILLON', 'SOUMISE', 'ADMISE', 'LISTE_ATTENTE', 'REFUSEE')),
    CONSTRAINT ck_univ_candidature_sexe CHECK (sexe IN ('M', 'F')),
    CONSTRAINT ck_univ_candidature_lien CHECK (garant_lien IN ('PERE', 'MERE', 'TUTEUR_LEGAL', 'CONJOINT', 'AUTRE')),
    CONSTRAINT ck_univ_candidature_moyenne CHECK (diplome_moyenne BETWEEN 0 AND 20),
    CONSTRAINT fk_univ_candidature_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_candidature_campagne FOREIGN KEY (campagne_id) REFERENCES univ_campagne (id),
    CONSTRAINT fk_univ_candidature_eleve FOREIGN KEY (eleve_id) REFERENCES eleve (id),
    CONSTRAINT fk_univ_candidature_creee_par FOREIGN KEY (creee_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL,
    CONSTRAINT fk_univ_candidature_decidee_par FOREIGN KEY (decidee_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);

CREATE TABLE univ_candidature_piece (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    candidature_id   UUID         NOT NULL,
    piece_id         UUID         NOT NULL,
    fichier          VARCHAR(255) NOT NULL,
    nom_fichier      VARCHAR(255) NOT NULL,
    etat             VARCHAR(10)  NOT NULL DEFAULT 'DEPOSEE',
    motif            VARCHAR(500),
    CONSTRAINT pk_univ_candidature_piece PRIMARY KEY (id),
    CONSTRAINT uq_univ_candidature_piece UNIQUE (candidature_id, piece_id),
    CONSTRAINT ck_univ_candidature_piece_etat CHECK (etat IN ('DEPOSEE', 'CONFORME', 'REJETEE')),
    CONSTRAINT ck_univ_candidature_piece_motif CHECK (etat <> 'REJETEE' OR motif IS NOT NULL),
    CONSTRAINT fk_univ_candidature_piece_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_candidature_piece_candidature FOREIGN KEY (candidature_id) REFERENCES univ_candidature (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_candidature_piece_piece FOREIGN KEY (piece_id) REFERENCES univ_campagne_piece (id)
);

CREATE TABLE univ_inscription (
    id                     UUID        NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id       UUID        NOT NULL,
    annee_id               UUID        NOT NULL,
    formation_id           UUID        NOT NULL,
    maquette_id            UUID        NOT NULL,
    eleve_id               UUID        NOT NULL,
    candidature_id         UUID,
    niveau                 INTEGER     NOT NULL,
    type                   VARCHAR(15) NOT NULL,
    statut                 VARCHAR(12) NOT NULL DEFAULT 'EN_ATTENTE',
    date_inscription       DATE        NOT NULL,
    -- Décision qui autorise le passage, le redoublement, l'équivalence ou la reprise.
    justification          VARCHAR(500),
    -- Recopiés de la grille à l'inscription : une grille modifiée ensuite ne change pas un dossier.
    montant                BIGINT      NOT NULL,
    minimum                BIGINT      NOT NULL,
    derogation_motif       VARCHAR(500),
    derogation_echeance    DATE,
    derogation_par_id      UUID,
    validee_par_id         UUID,
    validee_le             TIMESTAMP,
    motif_annulation       VARCHAR(500),
    CONSTRAINT pk_univ_inscription PRIMARY KEY (id),
    CONSTRAINT ck_univ_inscription_type CHECK (type IN ('ADMISSION', 'PASSAGE', 'REDOUBLEMENT', 'EQUIVALENCE', 'REPRISE')),
    CONSTRAINT ck_univ_inscription_statut CHECK (statut IN ('EN_ATTENTE', 'VALIDEE', 'ANNULEE')),
    CONSTRAINT ck_univ_inscription_niveau CHECK (niveau BETWEEN 1 AND 6),
    CONSTRAINT ck_univ_inscription_derogation CHECK ((derogation_motif IS NULL) = (derogation_echeance IS NULL)),
    CONSTRAINT fk_univ_inscription_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_inscription_annee FOREIGN KEY (annee_id) REFERENCES annee_scolaire (id),
    CONSTRAINT fk_univ_inscription_formation FOREIGN KEY (formation_id) REFERENCES univ_formation (id),
    CONSTRAINT fk_univ_inscription_maquette FOREIGN KEY (maquette_id) REFERENCES univ_maquette (id),
    CONSTRAINT fk_univ_inscription_eleve FOREIGN KEY (eleve_id) REFERENCES eleve (id),
    CONSTRAINT fk_univ_inscription_candidature FOREIGN KEY (candidature_id) REFERENCES univ_candidature (id),
    CONSTRAINT fk_univ_inscription_derogation_par FOREIGN KEY (derogation_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL,
    CONSTRAINT fk_univ_inscription_validee_par FOREIGN KEY (validee_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE UNIQUE INDEX uq_univ_inscription_active ON univ_inscription (annee_id, formation_id, eleve_id) WHERE statut <> 'ANNULEE';

CREATE TABLE univ_versement (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    inscription_id   UUID         NOT NULL,
    numero           VARCHAR(20)  NOT NULL,
    montant          BIGINT       NOT NULL,
    mode             VARCHAR(15)  NOT NULL,
    reference        VARCHAR(80),
    date_versement   TIMESTAMP    NOT NULL,
    recu_par_id      UUID,
    -- Un versement ne s'efface pas : une erreur s'annule avec un motif.
    motif_annulation VARCHAR(500),
    CONSTRAINT pk_univ_versement PRIMARY KEY (id),
    CONSTRAINT uq_univ_versement_numero UNIQUE (etablissement_id, numero),
    CONSTRAINT ck_univ_versement_montant CHECK (montant > 0),
    CONSTRAINT ck_univ_versement_mode CHECK (mode IN ('ESPECES', 'MOBILE_MONEY', 'VIREMENT', 'CHEQUE')),
    CONSTRAINT fk_univ_versement_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_versement_inscription FOREIGN KEY (inscription_id) REFERENCES univ_inscription (id),
    CONSTRAINT fk_univ_versement_recu_par FOREIGN KEY (recu_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);

CREATE TABLE univ_inscription_ue (
    id               UUID NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL,
    inscription_id   UUID NOT NULL,
    ue_id            UUID NOT NULL,
    CONSTRAINT pk_univ_inscription_ue PRIMARY KEY (id),
    CONSTRAINT uq_univ_inscription_ue UNIQUE (inscription_id, ue_id),
    CONSTRAINT fk_univ_inscription_ue_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_inscription_ue_inscription FOREIGN KEY (inscription_id) REFERENCES univ_inscription (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_inscription_ue_ue FOREIGN KEY (ue_id) REFERENCES univ_ue (id)
);

CREATE TABLE univ_groupe_membre (
    id               UUID NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL,
    groupe_id        UUID NOT NULL,
    inscription_id   UUID NOT NULL,
    -- Présente si l'étudiant a été ajouté au-delà de l'effectif maximal.
    derogation       VARCHAR(500),
    CONSTRAINT pk_univ_groupe_membre PRIMARY KEY (id),
    CONSTRAINT uq_univ_groupe_membre UNIQUE (groupe_id, inscription_id),
    CONSTRAINT fk_univ_groupe_membre_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_groupe_membre_groupe FOREIGN KEY (groupe_id) REFERENCES univ_groupe (id),
    CONSTRAINT fk_univ_groupe_membre_inscription FOREIGN KEY (inscription_id) REFERENCES univ_inscription (id) ON DELETE CASCADE
);

CREATE INDEX idx_univ_candidature_campagne ON univ_candidature (campagne_id, statut);
CREATE INDEX idx_univ_candidature_identite ON univ_candidature (etablissement_id, UPPER(nom), UPPER(prenom));
CREATE INDEX idx_univ_inscription_annee ON univ_inscription (annee_id, formation_id, niveau);
CREATE INDEX idx_univ_inscription_eleve ON univ_inscription (eleve_id);
CREATE INDEX idx_univ_versement_inscription ON univ_versement (inscription_id);
CREATE INDEX idx_univ_groupe_membre_inscription ON univ_groupe_membre (inscription_id);
