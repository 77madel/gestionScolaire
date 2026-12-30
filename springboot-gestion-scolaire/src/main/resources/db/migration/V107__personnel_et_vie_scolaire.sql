-- Personnel enseignant et vie scolaire (cahier V2, § 4.11 et 4.12, automatisme 17).

ALTER TABLE enseignant
    ADD COLUMN diplome        VARCHAR(100),
    ADD COLUMN type_personnel VARCHAR(12) NOT NULL DEFAULT 'PERMANENT' CHECK (type_personnel IN ('PERMANENT', 'VACATAIRE', 'FONCTIONNAIRE'));

CREATE TABLE contrat_personnel (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    enseignant_id    UUID NOT NULL REFERENCES enseignant (id) ON DELETE CASCADE,
    type             VARCHAR(20) NOT NULL CHECK (type IN ('CDI', 'CDD', 'VACATION', 'MISE_A_DISPOSITION')),
    date_debut       DATE NOT NULL,
    date_fin         DATE,
    fichier          VARCHAR(255),
    nom_fichier      VARCHAR(255),
    dernier_rappel   INTEGER,
    CONSTRAINT ck_contrat_personnel_dates CHECK (date_fin >= date_debut)
);
CREATE INDEX idx_contrat_personnel_enseignant ON contrat_personnel (enseignant_id);
CREATE INDEX idx_contrat_personnel_fin ON contrat_personnel (etablissement_id, date_fin);

-- Diplôme, pièce d'identité, autorisation d'enseigner…
CREATE TABLE piece_personnel (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    enseignant_id    UUID NOT NULL REFERENCES enseignant (id) ON DELETE CASCADE,
    libelle          VARCHAR(100) NOT NULL,
    expire_le        DATE,
    fichier          VARCHAR(255),
    nom_fichier      VARCHAR(255),
    dernier_rappel   INTEGER
);
CREATE INDEX idx_piece_personnel_enseignant ON piece_personnel (enseignant_id);

-- Une heure de cours prouvée par un appel, ou ajoutée à la main avec son motif. Des classes réunies ne comptent qu'une fois.
CREATE TABLE heure_effectuee (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    enseignant_id    UUID NOT NULL REFERENCES enseignant (id) ON DELETE CASCADE,
    appel_id         UUID REFERENCES appel_classe (id) ON DELETE SET NULL,
    date_cours       DATE NOT NULL,
    heure_debut      TIME NOT NULL,
    heure_fin        TIME NOT NULL,
    duree_heures     NUMERIC(4, 2) NOT NULL CHECK (duree_heures > 0),
    cours            VARCHAR(255) NOT NULL,
    remplacement     BOOLEAN NOT NULL DEFAULT FALSE,
    statut           VARCHAR(12) NOT NULL DEFAULT 'A_VALIDER' CHECK (statut IN ('A_VALIDER', 'VALIDEE', 'CONTESTEE', 'ECARTEE')),
    motif            VARCHAR(255),
    ajoutee          BOOLEAN NOT NULL DEFAULT FALSE,
    decidee_par_id   UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    decidee_le       TIMESTAMP,
    CONSTRAINT uq_heure_effectuee UNIQUE (enseignant_id, date_cours, heure_debut),
    CONSTRAINT ck_heure_effectuee CHECK (heure_fin > heure_debut),
    CONSTRAINT ck_heure_ajoutee CHECK (NOT ajoutee OR motif IS NOT NULL)
);
CREATE INDEX idx_heure_effectuee_date ON heure_effectuee (etablissement_id, date_cours);

CREATE TABLE absence_personnel (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    enseignant_id    UUID NOT NULL REFERENCES enseignant (id) ON DELETE CASCADE,
    date_debut       DATE NOT NULL,
    date_fin         DATE NOT NULL,
    motif            VARCHAR(12) NOT NULL CHECK (motif IN ('MALADIE', 'PERMISSION', 'MISSION', 'AUTRE')),
    detail           VARCHAR(255),
    statut           VARCHAR(10) NOT NULL CHECK (statut IN ('DECLAREE', 'ACCEPTEE', 'REFUSEE')),
    reponse          VARCHAR(255),
    declaree_le      TIMESTAMP NOT NULL,
    decidee_par_id   UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    CONSTRAINT ck_absence_personnel_dates CHECK (date_fin >= date_debut)
);
CREATE INDEX idx_absence_personnel_dates ON absence_personnel (etablissement_id, date_debut, date_fin);

-- Cahier de textes : une ligne par cours et par jour.
CREATE TABLE lecon (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    classe_id        UUID NOT NULL REFERENCES classe (id) ON DELETE CASCADE,
    matiere_id       UUID NOT NULL REFERENCES matiere (id) ON DELETE CASCADE,
    enseignant_id    UUID NOT NULL REFERENCES enseignant (id) ON DELETE CASCADE,
    date_lecon       DATE NOT NULL,
    contenu          TEXT NOT NULL,
    devoirs          TEXT,
    devoirs_pour_le  DATE,
    avancement       INTEGER CHECK (avancement BETWEEN 0 AND 100),
    saisie_le        TIMESTAMP NOT NULL,
    CONSTRAINT uq_lecon UNIQUE (classe_id, matiere_id, enseignant_id, date_lecon),
    CONSTRAINT ck_lecon_devoirs CHECK (devoirs_pour_le >= date_lecon)
);
CREATE INDEX idx_lecon_date ON lecon (etablissement_id, date_lecon);

-- Part du programme attendue à la fin d'une période ; sans réglage, le programme avance avec le calendrier.
CREATE TABLE progression_prevue (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    niveau_id        UUID NOT NULL REFERENCES niveau (id) ON DELETE CASCADE,
    matiere_id       UUID NOT NULL REFERENCES matiere (id) ON DELETE CASCADE,
    periode_id       UUID NOT NULL REFERENCES periode (id) ON DELETE CASCADE,
    pourcentage      INTEGER NOT NULL CHECK (pourcentage BETWEEN 0 AND 100),
    CONSTRAINT uq_progression_prevue UNIQUE (niveau_id, matiere_id, periode_id)
);

-- Un fait compte dans la conduite une fois examiné. Ceux d'avant étaient saisis par la surveillance : ils sont déjà traités.
ALTER TABLE incident_discipline
    ALTER COLUMN periode_id DROP NOT NULL,
    ADD COLUMN type         VARCHAR(12) NOT NULL DEFAULT 'INCIDENT' CHECK (type IN ('INCIDENT', 'FELICITATION')),
    ADD COLUMN statut       VARCHAR(12) NOT NULL DEFAULT 'TRAITE' CHECK (statut IN ('A_EXAMINER', 'TRAITE', 'CLASSE')),
    ADD COLUMN description  TEXT,
    ADD COLUMN traite_par_id UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    ADD COLUMN traite_le    TIMESTAMP,
    ADD COLUMN famille_informee_le TIMESTAMP;
CREATE INDEX idx_incident_discipline_date ON incident_discipline (etablissement_id, date);

CREATE TABLE sanction_eleve (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    etablissement_id    UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    incident_id         UUID NOT NULL REFERENCES incident_discipline (id) ON DELETE CASCADE,
    type                VARCHAR(20) NOT NULL CHECK (type IN ('AVERTISSEMENT', 'RETENUE', 'EXCLUSION_TEMPORAIRE', 'CONSEIL_DISCIPLINE')),
    date_debut          DATE NOT NULL,
    date_fin            DATE,
    detail              VARCHAR(255),
    proposee_par_id     UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    decidee_par_id      UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    decidee_le          TIMESTAMP,
    famille_informee_le TIMESTAMP,
    CONSTRAINT ck_sanction_eleve_dates CHECK (date_fin >= date_debut)
);
CREATE INDEX idx_sanction_eleve_incident ON sanction_eleve (incident_id);

CREATE TABLE billet_eleve (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    eleve_id         UUID NOT NULL REFERENCES eleve (id) ON DELETE CASCADE,
    type             VARCHAR(8) NOT NULL CHECK (type IN ('ENTREE', 'SORTIE', 'RETARD')),
    date_heure       TIMESTAMP NOT NULL,
    motif            VARCHAR(255),
    emis_par_id      UUID REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_billet_eleve_date ON billet_eleve (etablissement_id, date_heure);
CREATE INDEX idx_billet_eleve_eleve ON billet_eleve (eleve_id);

-- contenu et suivi sont chiffrés. Le nom de l'auteur n'est écrit que dans le texte chiffré, et seulement s'il l'a voulu.
CREATE TABLE signalement (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    recu_le          DATE NOT NULL,
    contenu          TEXT NOT NULL,
    suivi            TEXT,
    destinataire_id  UUID NOT NULL REFERENCES utilisateur (id),
    statut           VARCHAR(8) NOT NULL DEFAULT 'RECU' CHECK (statut IN ('RECU', 'EN_COURS', 'CLOS'))
);
CREATE INDEX idx_signalement_destinataire ON signalement (destinataire_id);

CREATE TABLE pret_manuel (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    etablissement_id  UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    eleve_id          UUID NOT NULL REFERENCES eleve (id) ON DELETE CASCADE,
    titre             VARCHAR(150) NOT NULL,
    numero_exemplaire VARCHAR(30) NOT NULL,
    date_pret         DATE NOT NULL,
    retour_prevu      DATE,
    date_retour       DATE,
    etat_retour       VARCHAR(100),
    CONSTRAINT ck_pret_manuel_dates CHECK (date_retour >= date_pret)
);
CREATE UNIQUE INDEX uq_pret_manuel_en_cours ON pret_manuel (etablissement_id, lower(titre), lower(numero_exemplaire)) WHERE date_retour IS NULL;
CREATE INDEX idx_pret_manuel_eleve ON pret_manuel (eleve_id);

CREATE TABLE reglage_vie_scolaire (
    etablissement_id        UUID PRIMARY KEY REFERENCES etablissement (id) ON DELETE CASCADE,
    referent_id             UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    incidents_conseil       INTEGER NOT NULL DEFAULT 3 CHECK (incidents_conseil BETWEEN 1 AND 50),
    sanctions_par_direction BOOLEAN NOT NULL DEFAULT FALSE,
    alerte_contrat_jours    INTEGER NOT NULL DEFAULT 30 CHECK (alerte_contrat_jours BETWEEN 1 AND 365)
);
