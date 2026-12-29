-- Notes et bulletins des écoles (cahier V2, § 4.6) : une case vide n'est jamais un zéro, un bulletin publié ne change plus,
-- et sa remise suit le paiement des échéances si l'école le veut.

-- Barème choisi par niveau ; vide : celui du cycle.
ALTER TABLE niveau ADD COLUMN bareme INTEGER CONSTRAINT ck_niveau_bareme CHECK (bareme IN (10, 20));

ALTER TABLE evaluation DROP CONSTRAINT ck_evaluation_type;
ALTER TABLE evaluation ADD CONSTRAINT ck_evaluation_type CHECK (type_evaluation IN ('DEVOIR', 'INTERROGATION', 'COMPOSITION', 'EXAMEN'));
ALTER TABLE evaluation ADD COLUMN libelle VARCHAR(100);
ALTER TABLE parametrage_evaluation DROP CONSTRAINT ck_parametrage_evaluation_type;
ALTER TABLE parametrage_evaluation ADD CONSTRAINT ck_parametrage_evaluation_type CHECK (type_evaluation IN ('DEVOIR', 'INTERROGATION', 'COMPOSITION', 'EXAMEN'));

ALTER TABLE note ADD COLUMN statut VARCHAR(20) NOT NULL DEFAULT 'NOTE';
ALTER TABLE note ALTER COLUMN valeur DROP NOT NULL;
ALTER TABLE note ADD CONSTRAINT ck_note_statut CHECK (statut IN ('NOTE', 'ABSENT_JUSTIFIE', 'ABSENT_NON_JUSTIFIE', 'NON_NOTE'));
ALTER TABLE note ADD CONSTRAINT ck_note_valeur CHECK ((statut = 'NOTE') = (valeur IS NOT NULL));

CREATE TABLE reglage_bulletin (
    etablissement_id             UUID PRIMARY KEY REFERENCES etablissement (id) ON DELETE CASCADE,
    zero_absence_non_justifiee   BOOLEAN NOT NULL DEFAULT FALSE,
    ecart_inhabituel             NUMERIC(4, 2) NOT NULL DEFAULT 5 CHECK (ecart_inhabituel > 0),
    relances_enseignants         BOOLEAN NOT NULL DEFAULT TRUE,
    seuil_tableau_honneur        NUMERIC(4, 2),
    afficher_rang_matiere        BOOLEAN NOT NULL DEFAULT TRUE,
    retenue_impayes              BOOLEAN NOT NULL DEFAULT FALSE,
    lien_jours                   INTEGER NOT NULL DEFAULT 30 CHECK (lien_jours BETWEEN 1 AND 90)
);

-- Rappels déjà envoyés aux enseignants avant la date limite d'une période.
CREATE TABLE relance_notes (
    periode_id       UUID NOT NULL REFERENCES periode (id) ON DELETE CASCADE,
    date_limite      DATE NOT NULL,
    jours            INTEGER NOT NULL,
    PRIMARY KEY (periode_id, date_limite, jours)
);

ALTER TABLE bulletin DROP CONSTRAINT ck_bulletin_statut;
ALTER TABLE bulletin ADD CONSTRAINT ck_bulletin_statut CHECK (statut IN ('BROUILLON', 'CONTROLE', 'PUBLIE', 'REMPLACE'));
ALTER TABLE bulletin
    ADD COLUMN total_points        NUMERIC(10, 4),
    ADD COLUMN total_coefficients  NUMERIC(5, 1),
    ADD COLUMN moyenne_classe      NUMERIC(5, 2),
    ADD COLUMN moyenne_max         NUMERIC(5, 2),
    ADD COLUMN moyenne_min         NUMERIC(5, 2),
    ADD COLUMN moyenne_annuelle    NUMERIC(5, 2),
    ADD COLUMN ex_aequo            BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN effectif_classe     INTEGER,
    ADD COLUMN heures_absence      NUMERIC(6, 1),
    ADD COLUMN nombre_retards      INTEGER,
    ADD COLUMN mention_choisie     BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN publie_par_id       UUID REFERENCES utilisateur (id),
    ADD COLUMN publie_le           TIMESTAMP,
    ADD COLUMN motif_incomplet     VARCHAR(255),
    ADD COLUMN contenu             TEXT,
    ADD COLUMN impressions         INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN code_verification   VARCHAR(40) UNIQUE,
    ADD COLUMN etat_remise         VARCHAR(12) NOT NULL DEFAULT 'NON_PUBLIE' CHECK (etat_remise IN ('NON_PUBLIE', 'RETENU', 'LIBERE')),
    ADD COLUMN montant_du          NUMERIC(12, 0),
    ADD COLUMN exception_par_id    UUID REFERENCES utilisateur (id),
    ADD COLUMN exception_motif     VARCHAR(255),
    ADD COLUMN libere_le           TIMESTAMP,
    ADD CONSTRAINT ck_bulletin_exception CHECK (exception_par_id IS NULL OR exception_motif IS NOT NULL);

UPDATE bulletin b SET statut = 'REMPLACE' WHERE statut = 'PUBLIE' AND EXISTS
    (SELECT 1 FROM bulletin n WHERE n.eleve_id = b.eleve_id AND n.periode_id = b.periode_id AND n.statut = 'PUBLIE' AND NOT n.supprime
        AND (n.version > b.version OR n.version = b.version AND (n.date_generation, n.id) > (b.date_generation, b.id)));
UPDATE bulletin SET etat_remise = 'LIBERE', publie_le = date_generation, libere_le = date_generation WHERE statut IN ('PUBLIE', 'REMPLACE');
CREATE UNIQUE INDEX uq_bulletin_publie ON bulletin (eleve_id, periode_id) WHERE statut = 'PUBLIE' AND NOT supprime;
CREATE INDEX idx_bulletin_classe_periode ON bulletin (classe_id, periode_id);
CREATE INDEX idx_bulletin_retenu ON bulletin (etablissement_id) WHERE etat_remise = 'RETENU';

ALTER TABLE bulletin_matiere
    ADD COLUMN note_classe       NUMERIC(9, 6),
    ADD COLUMN note_composition  NUMERIC(9, 6),
    ADD COLUMN total_points      NUMERIC(10, 4),
    ADD COLUMN rang              INTEGER,
    ADD COLUMN enseignant        VARCHAR(200);

-- Envoi ou remise du bulletin à chaque responsable autorisé.
CREATE TABLE diffusion_bulletin (
    id                UUID PRIMARY KEY,
    etablissement_id  UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    bulletin_id       UUID NOT NULL REFERENCES bulletin (id) ON DELETE CASCADE,
    tuteur_id         UUID NOT NULL REFERENCES tuteur (id) ON DELETE CASCADE,
    jeton_hash        VARCHAR(64) UNIQUE,
    expire_le         TIMESTAMP,
    code_hash         VARCHAR(100),
    code_expire_le    TIMESTAMP,
    code_essais       INTEGER NOT NULL DEFAULT 0,
    codes_envoyes     INTEGER NOT NULL DEFAULT 0,
    code_envoye_le    TIMESTAMP,
    ouvert_le         TIMESTAMP,
    confirme_le       TIMESTAMP,
    papier_le         TIMESTAMP,
    papier_par_id     UUID REFERENCES utilisateur (id),
    CONSTRAINT uq_diffusion_bulletin UNIQUE (bulletin_id, tuteur_id),
    CONSTRAINT ck_diffusion_lien CHECK (jeton_hash IS NULL OR expire_le IS NOT NULL)
);

ALTER TABLE message_famille ADD COLUMN bulletin_id UUID REFERENCES bulletin (id) ON DELETE SET NULL;
CREATE INDEX idx_message_famille_bulletin ON message_famille (bulletin_id) WHERE bulletin_id IS NOT NULL;
