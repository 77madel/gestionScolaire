-- Écoles : changements de classe, double vacation, versions de l'emploi du temps, horaires, disponibilités, documents numérotés.

-- --- Classes ---
ALTER TABLE classe
    ADD COLUMN vacation VARCHAR(10) NOT NULL DEFAULT 'JOURNEE',
    -- Salle où la classe a cours d'habitude.
    ADD COLUMN salle_id UUID REFERENCES salle (id) ON DELETE SET NULL,
    ADD CONSTRAINT ck_classe_vacation CHECK (vacation IN ('JOURNEE', 'MATIN', 'APRES_MIDI'));

CREATE TABLE changement_classe (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    inscription_id UUID NOT NULL REFERENCES inscription (id) ON DELETE CASCADE,
    ancienne_classe_id UUID NOT NULL REFERENCES classe (id),
    nouvelle_classe_id UUID NOT NULL REFERENCES classe (id),
    date_effet DATE NOT NULL,
    motif VARCHAR(255),
    decide_par_id UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    enregistre_le TIMESTAMP NOT NULL,
    CONSTRAINT ck_changement_classe CHECK (ancienne_classe_id <> nouvelle_classe_id)
);
CREATE INDEX idx_changement_classe_inscription ON changement_classe (inscription_id);

-- Type de salle qu'il faut à la matière (laboratoire, terrain...), comparé à salle.type_equipement.
ALTER TABLE matiere ADD COLUMN type_salle VARCHAR(100);

-- Même code : un seul cours pour plusieurs classes réunies.
ALTER TABLE affectation_enseignant ADD COLUMN code_regroupement VARCHAR(40);

-- --- Horaires de cours : pour toute l'école, ou pour un cycle ---
CREATE TABLE grille_horaire (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    cycle VARCHAR(20),
    vacation VARCHAR(10) NOT NULL,
    duree_minutes INTEGER NOT NULL,
    CONSTRAINT ck_grille_horaire_vacation CHECK (vacation IN ('JOURNEE', 'MATIN', 'APRES_MIDI')),
    CONSTRAINT ck_grille_horaire_duree CHECK (duree_minutes BETWEEN 20 AND 240)
);
CREATE UNIQUE INDEX uq_grille_horaire ON grille_horaire (etablissement_id, coalesce(cycle, ''), vacation);
CREATE TABLE plage_horaire (
    grille_id UUID NOT NULL REFERENCES grille_horaire (id) ON DELETE CASCADE,
    jour VARCHAR(10) NOT NULL,
    debut TIME NOT NULL,
    fin TIME NOT NULL,
    PRIMARY KEY (grille_id, jour, debut),
    CONSTRAINT ck_plage_horaire CHECK (fin > debut),
    CONSTRAINT ck_plage_horaire_jour CHECK (jour IN ('LUNDI', 'MARDI', 'MERCREDI', 'JEUDI', 'VENDREDI', 'SAMEDI'))
);

-- Dès qu'une plage « disponible » existe, l'enseignant ne vient que dans ces plages.
CREATE TABLE disponibilite_enseignant (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    enseignant_id UUID NOT NULL REFERENCES enseignant (id) ON DELETE CASCADE,
    annee_scolaire_id UUID NOT NULL REFERENCES annee_scolaire (id) ON DELETE CASCADE,
    jour VARCHAR(10) NOT NULL,
    debut TIME NOT NULL,
    fin TIME NOT NULL,
    disponible BOOLEAN NOT NULL,
    CONSTRAINT ck_disponibilite_heures CHECK (fin > debut),
    CONSTRAINT ck_disponibilite_jour CHECK (jour IN ('LUNDI', 'MARDI', 'MERCREDI', 'JEUDI', 'VENDREDI', 'SAMEDI'))
);
CREATE INDEX idx_disponibilite_annee ON disponibilite_enseignant (annee_scolaire_id, enseignant_id);

-- --- Versions de l'emploi du temps ---
CREATE TABLE emploi_du_temps (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    annee_scolaire_id UUID NOT NULL REFERENCES annee_scolaire (id) ON DELETE CASCADE,
    version INTEGER NOT NULL,
    statut VARCHAR(10) NOT NULL,
    date_effet DATE,
    -- Veille de la version suivante ; vide pour la dernière publiée.
    fin_effet DATE,
    cree_le TIMESTAMP NOT NULL,
    publie_le TIMESTAMP,
    publie_par_id UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    CONSTRAINT uq_emploi_du_temps_version UNIQUE (annee_scolaire_id, version),
    CONSTRAINT ck_emploi_du_temps_statut CHECK (statut IN ('PROJET', 'PUBLIE', 'REMPLACE')),
    CONSTRAINT ck_emploi_du_temps_publie CHECK (statut = 'PROJET' OR (date_effet IS NOT NULL AND publie_le IS NOT NULL))
);
CREATE UNIQUE INDEX uq_emploi_du_temps_projet ON emploi_du_temps (annee_scolaire_id) WHERE statut = 'PROJET';
CREATE UNIQUE INDEX uq_emploi_du_temps_publie ON emploi_du_temps (annee_scolaire_id) WHERE statut = 'PUBLIE';

-- Les cours déjà saisis étaient déjà appliqués : ils deviennent la première version publiée.
INSERT INTO emploi_du_temps (id, etablissement_id, annee_scolaire_id, version, statut, date_effet, cree_le, publie_le)
SELECT gen_random_uuid(), a.etablissement_id, a.id, 1, 'PUBLIE', a.date_debut, now(), now()
FROM annee_scolaire a WHERE EXISTS (SELECT 1 FROM creneau_edt c WHERE c.annee_scolaire_id = a.id);

ALTER TABLE creneau_edt
    ADD COLUMN emploi_du_temps_id UUID REFERENCES emploi_du_temps (id) ON DELETE CASCADE,
    ADD COLUMN code_regroupement VARCHAR(40);
UPDATE creneau_edt c SET emploi_du_temps_id = e.id FROM emploi_du_temps e WHERE e.annee_scolaire_id = c.annee_scolaire_id;
ALTER TABLE creneau_edt ALTER COLUMN emploi_du_temps_id SET NOT NULL;
CREATE INDEX idx_creneau_edt_version ON creneau_edt (emploi_du_temps_id);

-- --- Documents délivrés ---
CREATE TABLE reglage_document (
    etablissement_id UUID PRIMARY KEY REFERENCES etablissement (id) ON DELETE CASCADE,
    -- Une ligne par mention : ministère, académie, centre d'animation pédagogique.
    en_tete VARCHAR(600),
    ville VARCHAR(100),
    signataire VARCHAR(150),
    fonction_signataire VARCHAR(100),
    -- En base et non sur le disque du serveur, qui est effacé à chaque mise en ligne.
    signature BYTEA,
    cachet BYTEA,
    visible_familles BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE modele_document (
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    type VARCHAR(30) NOT NULL,
    titre VARCHAR(100) NOT NULL,
    texte VARCHAR(3000) NOT NULL,
    PRIMARY KEY (etablissement_id, type)
);

CREATE TABLE compteur_document (
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    prefixe VARCHAR(10) NOT NULL,
    annee INTEGER NOT NULL,
    dernier BIGINT NOT NULL,
    PRIMARY KEY (etablissement_id, prefixe, annee)
);

CREATE TABLE document_emis (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    type VARCHAR(30) NOT NULL,
    numero VARCHAR(30) NOT NULL,
    code_verification VARCHAR(40) NOT NULL UNIQUE,
    eleve_id UUID REFERENCES eleve (id) ON DELETE CASCADE,
    classe_id UUID REFERENCES classe (id) ON DELETE SET NULL,
    annee_scolaire_id UUID REFERENCES annee_scolaire (id) ON DELETE CASCADE,
    -- Nom de l'élève ou de la classe, et texte imprimé, tels qu'au jour de la délivrance.
    objet VARCHAR(220) NOT NULL,
    contenu TEXT NOT NULL,
    impressions INTEGER NOT NULL DEFAULT 0,
    emis_le TIMESTAMP NOT NULL,
    emis_par_id UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    annule_le TIMESTAMP,
    annule_par_id UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    annule_motif VARCHAR(255),
    CONSTRAINT uq_document_emis_numero UNIQUE (etablissement_id, numero),
    CONSTRAINT ck_document_emis_type CHECK (type IN ('CERTIFICAT_SCOLARITE', 'CERTIFICAT_TRANSFERT', 'ATTESTATION_FREQUENTATION', 'RELEVE_NOTES', 'LISTE_CLASSE')),
    CONSTRAINT ck_document_emis_objet CHECK ((type = 'LISTE_CLASSE') = (eleve_id IS NULL)),
    CONSTRAINT ck_document_emis_annule CHECK (annule_le IS NULL OR annule_motif IS NOT NULL)
);
CREATE INDEX idx_document_emis_eleve ON document_emis (eleve_id);
CREATE INDEX idx_document_emis_date ON document_emis (etablissement_id, emis_le DESC);
