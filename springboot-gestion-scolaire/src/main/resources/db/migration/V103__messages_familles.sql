-- Messages de l'école aux familles : une seule file pour WhatsApp, SMS et e-mail, avec modèles, budget, accord WhatsApp et rendez-vous.

ALTER TABLE tuteur
    ADD COLUMN whatsapp_demande_le TIMESTAMP,
    -- Le numéro est vérifié et l'accord donné par une réponse « OUI » venue de ce numéro.
    ADD COLUMN whatsapp_accord_le TIMESTAMP,
    ADD COLUMN whatsapp_arret_le TIMESTAMP,
    ADD COLUMN injoignable_le TIMESTAMP,
    ADD COLUMN injoignable_motif VARCHAR(255);

CREATE TABLE reglage_message_ecole (
    etablissement_id UUID PRIMARY KEY REFERENCES etablissement (id) ON DELETE CASCADE,
    -- Mode d'essai : tout est préparé et montré, rien ne sort.
    essai BOOLEAN NOT NULL,
    whatsapp_numero_id VARCHAR(40),
    sms_secours_minutes INTEGER NOT NULL,
    cout_whatsapp NUMERIC(8, 2) NOT NULL,
    cout_sms NUMERIC(8, 2) NOT NULL,
    plafond INTEGER,
    alerte_pct INTEGER NOT NULL,
    alerte_le DATE,
    CONSTRAINT ck_reglage_message_ecole CHECK (sms_secours_minutes BETWEEN 5 AND 1440 AND cout_whatsapp >= 0 AND cout_sms >= 0 AND (plafond IS NULL OR plafond > 0) AND alerte_pct BETWEEN 10 AND 100)
);
CREATE UNIQUE INDEX uq_reglage_message_ecole_whatsapp ON reglage_message_ecole (whatsapp_numero_id) WHERE whatsapp_numero_id IS NOT NULL;

CREATE TABLE modele_message_ecole (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    type VARCHAR(20) NOT NULL,
    -- Vide : le texte proposé par l'application.
    texte VARCHAR(160),
    -- Nom du modèle accepté par WhatsApp ; vide : ce message ne part pas par WhatsApp.
    whatsapp_nom VARCHAR(100),
    CONSTRAINT uq_modele_message_ecole UNIQUE (etablissement_id, type)
);

-- Le même message, dit dans la langue de la famille.
CREATE TABLE message_vocal (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    type VARCHAR(20) NOT NULL,
    langue VARCHAR(30) NOT NULL,
    format VARCHAR(30) NOT NULL,
    contenu BYTEA NOT NULL,
    CONSTRAINT uq_message_vocal UNIQUE (etablissement_id, type, langue)
);

ALTER TABLE annonce
    ADD COLUMN titre VARCHAR(100),
    ADD COLUMN cycle VARCHAR(20),
    ADD COLUMN cout_estime NUMERIC(12, 2),
    DROP CONSTRAINT ck_annonce_portee,
    ADD CONSTRAINT ck_annonce_portee CHECK (portee IN ('CLASSE', 'NIVEAU', 'CYCLE', 'ETABLISSEMENT', 'PERSONNEL'));

CREATE TABLE message_famille (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    tuteur_id UUID REFERENCES tuteur (id) ON DELETE CASCADE,
    utilisateur_id UUID REFERENCES utilisateur (id) ON DELETE CASCADE,
    eleve_id UUID REFERENCES eleve (id) ON DELETE CASCADE,
    annonce_id UUID REFERENCES annonce (id) ON DELETE CASCADE,
    type VARCHAR(20) NOT NULL,
    canal VARCHAR(12) NOT NULL,
    adresse VARCHAR(150),
    objet VARCHAR(150) NOT NULL,
    contenu TEXT NOT NULL,
    -- Valeurs du modèle accepté par WhatsApp, une par ligne ; vide : texte libre, en réponse à la famille.
    variables TEXT,
    statut VARCHAR(12) NOT NULL,
    cree_le TIMESTAMP NOT NULL,
    prevu_le TIMESTAMP NOT NULL,
    envoye_le TIMESTAMP,
    delivre_le TIMESTAMP,
    tentatives INTEGER NOT NULL DEFAULT 0,
    erreur VARCHAR(255),
    reference VARCHAR(150),
    cout NUMERIC(8, 2) NOT NULL DEFAULT 0,
    -- Message WhatsApp que ce SMS remplace.
    origine_id UUID REFERENCES message_famille (id) ON DELETE SET NULL,
    CONSTRAINT ck_message_famille_canal CHECK (canal IN ('APPLICATION', 'WHATSAPP', 'SMS', 'EMAIL')),
    CONSTRAINT ck_message_famille_statut CHECK (statut IN ('EN_ATTENTE', 'ENVOYE', 'DELIVRE', 'LU', 'ECHEC', 'PLAFOND', 'ESSAI')),
    CONSTRAINT ck_message_famille_qui CHECK (tuteur_id IS NOT NULL OR utilisateur_id IS NOT NULL)
);
CREATE INDEX idx_message_famille_attente ON message_famille (prevu_le) WHERE statut = 'EN_ATTENTE';
CREATE INDEX idx_message_famille_ecole ON message_famille (etablissement_id, cree_le DESC);
CREATE INDEX idx_message_famille_tuteur ON message_famille (tuteur_id, cree_le DESC);
CREATE INDEX idx_message_famille_annonce ON message_famille (annonce_id);
CREATE UNIQUE INDEX uq_message_famille_reference ON message_famille (reference) WHERE reference IS NOT NULL;
CREATE UNIQUE INDEX uq_message_famille_origine ON message_famille (origine_id) WHERE origine_id IS NOT NULL;

-- L'ancien historique reste visible.
INSERT INTO message_famille (id, etablissement_id, utilisateur_id, annonce_id, type, canal, objet, contenu, statut, cree_le, prevu_le, envoye_le)
SELECT id, etablissement_id, destinataire_utilisateur_id, annonce_id, CASE type WHEN 'ABSENCE' THEN 'ABSENCE' WHEN 'RETARD' THEN 'RETARD' WHEN 'BULLETIN_PUBLIE' THEN 'BULLETIN' ELSE 'ANNONCE' END,
       canal, 'Message de l''école', contenu, CASE statut_remise WHEN 'ENVOYE' THEN 'ENVOYE' ELSE 'ECHEC' END, date_envoi, date_envoi, date_envoi
FROM notification WHERE etablissement_id IS NOT NULL;

CREATE TABLE rendez_vous (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    tuteur_id UUID NOT NULL REFERENCES tuteur (id) ON DELETE CASCADE,
    eleve_id UUID NOT NULL REFERENCES eleve (id) ON DELETE CASCADE,
    type VARCHAR(12) NOT NULL,
    date_heure TIMESTAMP NOT NULL,
    objet VARCHAR(255) NOT NULL,
    demande_par VARCHAR(8) NOT NULL,
    statut VARCHAR(10) NOT NULL,
    reponse VARCHAR(255),
    repondu_le TIMESTAMP,
    cree_par_id UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    cree_le TIMESTAMP NOT NULL,
    CONSTRAINT ck_rendez_vous_type CHECK (type IN ('RENDEZ_VOUS', 'CONVOCATION', 'REUNION')),
    CONSTRAINT ck_rendez_vous_qui CHECK (demande_par IN ('ECOLE', 'PARENT')),
    CONSTRAINT ck_rendez_vous_statut CHECK (statut IN ('PROPOSE', 'CONFIRME', 'REPORTE', 'HONORE', 'ABSENT', 'ANNULE'))
);
CREATE INDEX idx_rendez_vous_ecole ON rendez_vous (etablissement_id, date_heure);
CREATE INDEX idx_rendez_vous_tuteur ON rendez_vous (tuteur_id, date_heure);
