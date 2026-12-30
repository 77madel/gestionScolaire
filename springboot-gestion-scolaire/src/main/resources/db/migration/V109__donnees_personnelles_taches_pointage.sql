-- Protection des données (cahier V2, DCP-02, 04, 06, 09), suivi des tâches automatiques (§ 5.1) et pointage à l'entrée (CRT-10).

CREATE TABLE reglage_donnees (
    etablissement_id UUID PRIMARY KEY REFERENCES etablissement (id) ON DELETE CASCADE,
    responsable      VARCHAR(150),
    contact          VARCHAR(150),
    -- Récépissé de la déclaration à l'APDP.
    recepisse        VARCHAR(100),
    complement       VARCHAR(2000)
);

-- Sans ligne : la durée proposée par l'application pour les préinscriptions, et rien ne s'efface pour le reste. mois vide : gardé sans limite.
CREATE TABLE duree_conservation (
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    type             VARCHAR(20) NOT NULL CHECK (type IN ('PREINSCRIPTIONS', 'JUSTIFICATIFS', 'MESSAGES', 'ANCIENS_ELEVES', 'POINTAGES')),
    mois             INTEGER CHECK (mois BETWEEN 3 AND 120),
    PRIMARY KEY (etablissement_id, type)
);

CREATE TABLE demande_donnees (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    eleve_id         UUID NOT NULL REFERENCES eleve (id) ON DELETE CASCADE,
    -- Vide pour une demande faite sur papier.
    demandeur_id     UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    demandeur_nom    VARCHAR(150) NOT NULL,
    type             VARCHAR(15) NOT NULL CHECK (type IN ('ACCES', 'CORRECTION', 'OPPOSITION', 'EFFACEMENT')),
    message          VARCHAR(1000),
    recue_le         TIMESTAMP NOT NULL,
    statut           VARCHAR(10) NOT NULL CHECK (statut IN ('RECUE', 'ACCEPTEE', 'REFUSEE')),
    reponse          VARCHAR(1000),
    traitee_le       TIMESTAMP,
    traitee_par_id   UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    CONSTRAINT ck_demande_donnees_traitee CHECK ((statut = 'RECUE') = (traitee_le IS NULL))
);
CREATE INDEX idx_demande_donnees_ecole ON demande_donnees (etablissement_id, statut, recue_le);
CREATE INDEX idx_demande_donnees_eleve ON demande_donnees (eleve_id);

CREATE TABLE incident_donnees (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    etablissement_id   UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    detecte_le         DATE NOT NULL,
    description        VARCHAR(2000) NOT NULL,
    -- Quelles données, et de qui.
    concernes          VARCHAR(500),
    mesures            VARCHAR(2000),
    autorite_le        DATE,
    familles_le        DATE,
    clos_le            DATE,
    enregistre_le      TIMESTAMP NOT NULL,
    enregistre_par_id  UUID REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_incident_donnees_ecole ON incident_donnees (etablissement_id, detecte_le);

-- Une tâche sans ligne ici travaille.
CREATE TABLE tache_arretee (
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    code             VARCHAR(40) NOT NULL,
    arretee_le       TIMESTAMP NOT NULL,
    arretee_par_id   UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    PRIMARY KEY (etablissement_id, code)
);

-- Une ligne par tâche et par jour.
CREATE TABLE execution_tache (
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    code             VARCHAR(40) NOT NULL,
    jour             DATE NOT NULL,
    derniere_le      TIMESTAMP NOT NULL,
    reussie          BOOLEAN NOT NULL,
    echecs           INTEGER NOT NULL DEFAULT 0,
    erreur           VARCHAR(300),
    PRIMARY KEY (etablissement_id, code, jour)
);

CREATE TABLE pointage_entree (
    eleve_id         UUID NOT NULL REFERENCES eleve (id) ON DELETE CASCADE,
    jour             DATE NOT NULL,
    heure            TIME NOT NULL,
    fait_par_id      UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    PRIMARY KEY (eleve_id, jour)
);
CREATE INDEX idx_pointage_entree_ecole ON pointage_entree (etablissement_id, jour);
