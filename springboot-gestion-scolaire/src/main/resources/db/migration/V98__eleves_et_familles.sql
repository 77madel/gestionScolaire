-- Écoles, cahier V2 : élèves et familles (INS-01 à INS-16).

-- 1. Une seule fiche par parent, reliée à chacun de ses enfants. L'ancienne table devient le lien : ses identifiants ne changent pas.
ALTER TABLE tuteur RENAME TO eleve_tuteur;
ALTER INDEX tuteur_pkey RENAME TO eleve_tuteur_pkey;
ALTER INDEX idx_tuteur_eleve RENAME TO idx_eleve_tuteur_eleve;
DROP INDEX idx_tuteur_utilisateur;
ALTER TABLE eleve_tuteur RENAME CONSTRAINT fk_tuteur_eleve TO fk_eleve_tuteur_eleve;
ALTER TABLE eleve_tuteur RENAME CONSTRAINT fk_tuteur_etablissement TO fk_eleve_tuteur_etablissement;
ALTER TABLE eleve_tuteur DROP CONSTRAINT fk_tuteur_utilisateur;

CREATE TABLE tuteur (
    id               UUID NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL,
    nom              VARCHAR(100) NOT NULL,
    prenom           VARCHAR(100) NOT NULL,
    telephone        VARCHAR(20) NOT NULL,
    numero_whatsapp  VARCHAR(20),
    canal_prefere    VARCHAR(10) NOT NULL DEFAULT 'SMS',
    langue           VARCHAR(30) NOT NULL DEFAULT 'Français',
    email            VARCHAR(150),
    adresse          VARCHAR(255),
    utilisateur_id   UUID,
    CONSTRAINT pk_tuteur PRIMARY KEY (id),
    CONSTRAINT ck_tuteur_canal CHECK (canal_prefere IN ('WHATSAPP', 'SMS', 'VOCAL', 'EMAIL', 'PAPIER')),
    CONSTRAINT fk_tuteur_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_tuteur_utilisateur FOREIGN KEY (utilisateur_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_tuteur_etablissement ON tuteur (etablissement_id);
CREATE INDEX idx_tuteur_telephone ON tuteur (telephone);
CREATE INDEX idx_tuteur_utilisateur ON tuteur (utilisateur_id);

-- Même personne : même école, même téléphone, même nom ; jamais deux fiches qui ouvrent des comptes différents.
CREATE TEMPORARY TABLE regroupement ON COMMIT DROP AS
SELECT id, etablissement_id, utilisateur_id,
       right(regexp_replace(telephone, '\D', '', 'g'), 8) || '/' ||
       regexp_replace(upper(translate(lower(nom || prenom), 'àâäáãçéèêëíìîïñóòôöõúùûüýÿ', 'aaaaaceeeeiiiinooooouuuuyy')), '[^A-Z]', '', 'g') AS cle,
       length(regexp_replace(telephone, '\D', '', 'g')) >= 8 AS joignable
FROM eleve_tuteur;
ALTER TABLE regroupement ADD COLUMN personne UUID;
UPDATE regroupement r SET personne = coalesce((
    SELECT (array_agg(x.id ORDER BY (x.utilisateur_id IS NULL), x.id))[1]
    FROM regroupement x
    WHERE r.joignable AND x.joignable AND x.etablissement_id = r.etablissement_id AND x.cle = r.cle
    HAVING count(DISTINCT x.utilisateur_id) <= 1), r.id);

INSERT INTO tuteur (id, etablissement_id, nom, prenom, telephone, email, adresse, utilisateur_id)
SELECT t.id, t.etablissement_id, t.nom, t.prenom, t.telephone,
       coalesce(nullif(t.email, ''), (SELECT max(nullif(o.email, '')) FROM eleve_tuteur o JOIN regroupement x ON x.id = o.id WHERE x.personne = t.id)),
       coalesce(nullif(t.adresse, ''), (SELECT max(nullif(o.adresse, '')) FROM eleve_tuteur o JOIN regroupement x ON x.id = o.id WHERE x.personne = t.id)),
       t.utilisateur_id
FROM eleve_tuteur t WHERE t.id IN (SELECT personne FROM regroupement);

ALTER TABLE eleve_tuteur
    ADD COLUMN tuteur_id UUID,
    ADD COLUMN recoit_bulletin BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN recoit_alertes BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN responsable_paiement BOOLEAN NOT NULL DEFAULT FALSE;
UPDATE eleve_tuteur t SET tuteur_id = r.personne, responsable_paiement = t.tuteur_principal FROM regroupement r WHERE r.id = t.id;

-- Le même parent saisi deux fois pour le même enfant : un seul lien, principal si l'un des deux l'était.
UPDATE eleve_tuteur t SET tuteur_principal = TRUE
WHERE EXISTS (SELECT 1 FROM eleve_tuteur o WHERE o.eleve_id = t.eleve_id AND o.tuteur_id = t.tuteur_id AND o.tuteur_principal);
DELETE FROM eleve_tuteur t USING eleve_tuteur o WHERE o.eleve_id = t.eleve_id AND o.tuteur_id = t.tuteur_id AND o.id < t.id;
UPDATE eleve_tuteur t SET tuteur_principal = FALSE
WHERE t.tuteur_principal AND EXISTS (SELECT 1 FROM eleve_tuteur o WHERE o.eleve_id = t.eleve_id AND o.tuteur_principal AND o.id < t.id);

ALTER TABLE eleve_tuteur
    ALTER COLUMN tuteur_id SET NOT NULL,
    DROP COLUMN nom, DROP COLUMN prenom, DROP COLUMN telephone, DROP COLUMN email, DROP COLUMN adresse, DROP COLUMN utilisateur_id,
    ADD CONSTRAINT fk_eleve_tuteur_tuteur FOREIGN KEY (tuteur_id) REFERENCES tuteur (id) ON DELETE CASCADE,
    ADD CONSTRAINT uq_eleve_tuteur UNIQUE (eleve_id, tuteur_id);
CREATE UNIQUE INDEX uq_eleve_tuteur_principal ON eleve_tuteur (eleve_id) WHERE tuteur_principal;
CREATE INDEX idx_eleve_tuteur_tuteur ON eleve_tuteur (tuteur_id);

-- 2. Dossier permanent de l'élève. nom_recherche : sans accents, le nom répété pour chercher dans les deux ordres.
ALTER TABLE eleve
    ADD COLUMN matricule_officiel VARCHAR(30),
    ADD COLUMN nina VARCHAR(20),
    ADD COLUMN naissance_approximative BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN nationalite VARCHAR(60),
    ADD COLUMN nom_pere VARCHAR(200),
    ADD COLUMN nom_mere VARCHAR(200),
    ADD COLUMN commune VARCHAR(100),
    ADD COLUMN accord_donnees BOOLEAN,
    ADD COLUMN accord_photo BOOLEAN,
    ADD COLUMN accord_date DATE,
    ADD COLUMN accord_par VARCHAR(200),
    ADD COLUMN nom_recherche VARCHAR(400) GENERATED ALWAYS AS (
        upper(translate(lower(nom || ' ' || prenom || ' ' || nom), 'àâäáãçéèêëíìîïñóòôöõúùûüýÿɛɔŋɲ', 'aaaaaceeeeiiiinooooouuuuyyeonn'))) STORED,
    ADD CONSTRAINT ck_eleve_accord CHECK ((accord_donnees IS NULL AND accord_photo IS NULL) OR accord_date IS NOT NULL);
CREATE INDEX idx_eleve_recherche ON eleve (etablissement_id, nom_recherche);
ALTER TABLE eleve DROP CONSTRAINT ck_eleve_statut_dossier;
ALTER TABLE eleve ADD CONSTRAINT ck_eleve_statut_dossier CHECK (statut_dossier IN
    ('EN_ATTENTE', 'INCOMPLET', 'PROVISOIRE', 'A_CORRIGER', 'VALIDE', 'REJETE', 'TRANSFERE', 'ABANDON'));
UPDATE eleve e SET statut_dossier = CASE s.motif WHEN 'TRANSFERT' THEN 'TRANSFERE' ELSE 'ABANDON' END
FROM sortie_eleve s JOIN etablissement t ON t.id = s.etablissement_id
WHERE s.eleve_id = e.id AND s.motif IN ('TRANSFERT', 'DEMISSION') AND e.statut_dossier = 'VALIDE' AND e.statut_scolarite = 'SORTI';

-- Santé et handicap : textes chiffrés, réservés à la direction.
CREATE TABLE sante_eleve (
    eleve_id             UUID NOT NULL,
    etablissement_id     UUID NOT NULL,
    informations_urgence TEXT,
    besoins_particuliers TEXT,
    contact_urgence      TEXT,
    modifie_le           TIMESTAMP NOT NULL,
    CONSTRAINT pk_sante_eleve PRIMARY KEY (eleve_id),
    CONSTRAINT fk_sante_eleve_eleve FOREIGN KEY (eleve_id) REFERENCES eleve (id) ON DELETE CASCADE,
    CONSTRAINT fk_sante_eleve_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);
CREATE INDEX idx_sante_eleve_etablissement ON sante_eleve (etablissement_id);

-- 3. Inscription : provenance, suivi de la validation et des rappels.
ALTER TABLE inscription
    ADD COLUMN origine VARCHAR(20) NOT NULL DEFAULT 'FAMILLE',
    ADD COLUMN canal_saisie VARCHAR(15) NOT NULL DEFAULT 'SECRETARIAT',
    ADD COLUMN etablissement_origine VARCHAR(150),
    ADD COLUMN saisi_par_id UUID,
    ADD COLUMN soumis_le TIMESTAMP,
    ADD COLUMN rappel_validation_le TIMESTAMP,
    ADD COLUMN decide_par_id UUID,
    ADD COLUMN decide_le TIMESTAMP,
    ADD COLUMN provisoire_jusqu_au DATE,
    ADD COLUMN nombre_relances INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN derniere_relance_le DATE,
    ADD CONSTRAINT ck_inscription_origine CHECK (origine IN ('FAMILLE', 'ORIENTE_ETAT', 'TRANSFERT', 'REDOUBLANT', 'CANDIDAT_LIBRE')),
    ADD CONSTRAINT ck_inscription_canal CHECK (canal_saisie IN ('SECRETARIAT', 'EN_LIGNE', 'IMPORT')),
    ADD CONSTRAINT fk_inscription_saisi_par FOREIGN KEY (saisi_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL,
    ADD CONSTRAINT fk_inscription_decide_par FOREIGN KEY (decide_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL;
UPDATE inscription SET soumis_le = date_inscription WHERE statut IN ('EN_ATTENTE', 'INCOMPLET');
UPDATE inscription SET origine = 'REDOUBLANT' WHERE type = 'REDOUBLEMENT';
ALTER TABLE inscription DROP CONSTRAINT ck_inscription_statut;
ALTER TABLE inscription
    ADD CONSTRAINT ck_inscription_statut CHECK (statut IN ('EN_ATTENTE', 'INCOMPLET', 'PROVISOIRE', 'A_CORRIGER', 'VALIDE', 'REJETE')),
    ADD CONSTRAINT ck_inscription_provisoire CHECK (statut <> 'PROVISOIRE' OR provisoire_jusqu_au IS NOT NULL);
CREATE INDEX idx_inscription_a_valider ON inscription (etablissement_id, statut, soumis_le);

ALTER TABLE piece_justificative
    ADD COLUMN statut VARCHAR(10) NOT NULL DEFAULT 'RECUE',
    ADD COLUMN motif_refus VARCHAR(255),
    ADD CONSTRAINT ck_piece_statut CHECK (statut IN ('RECUE', 'ACCEPTEE', 'REFUSEE') AND (statut <> 'REFUSEE' OR motif_refus IS NOT NULL));

-- 4. Réglages de l'école ; sans ligne, les valeurs de départ du programme s'appliquent.
CREATE TABLE reglage_inscription (
    etablissement_id        UUID NOT NULL,
    pieces                  VARCHAR(600) NOT NULL,
    relances_actives        BOOLEAN NOT NULL,
    premiere_relance_jours  INTEGER NOT NULL,
    intervalle_jours        INTEGER NOT NULL,
    relances_max            INTEGER NOT NULL,
    rappel_validation_heures INTEGER NOT NULL,
    duree_provisoire_jours  INTEGER NOT NULL,
    preinscription_ouverte  BOOLEAN NOT NULL,
    preinscription_message  VARCHAR(1000),
    CONSTRAINT pk_reglage_inscription PRIMARY KEY (etablissement_id),
    CONSTRAINT ck_reglage_inscription CHECK (premiere_relance_jours BETWEEN 1 AND 90 AND intervalle_jours BETWEEN 1 AND 90
        AND relances_max BETWEEN 1 AND 10 AND rappel_validation_heures BETWEEN 1 AND 240 AND duree_provisoire_jours BETWEEN 7 AND 365),
    CONSTRAINT fk_reglage_inscription_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);

-- 5. Préinscription en ligne : rien n'entre dans les dossiers avant la vérification du secrétariat.
CREATE TABLE preinscription (
    id                    UUID NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id      UUID NOT NULL,
    numero                VARCHAR(20) NOT NULL,
    code_empreinte        VARCHAR(64) NOT NULL,
    nom                   VARCHAR(100) NOT NULL,
    prenom                VARCHAR(100) NOT NULL,
    date_naissance        DATE NOT NULL,
    naissance_approximative BOOLEAN NOT NULL,
    lieu_naissance        VARCHAR(100),
    sexe                  VARCHAR(5) NOT NULL,
    nationalite           VARCHAR(60),
    nom_pere              VARCHAR(200),
    nom_mere              VARCHAR(200),
    adresse               VARCHAR(255),
    commune               VARCHAR(100),
    niveau_id             UUID NOT NULL,
    etablissement_origine VARCHAR(150),
    tuteur_nom            VARCHAR(100) NOT NULL,
    tuteur_prenom         VARCHAR(100) NOT NULL,
    tuteur_lien           VARCHAR(50) NOT NULL,
    tuteur_telephone      VARCHAR(20) NOT NULL,
    tuteur_whatsapp       VARCHAR(20),
    tuteur_email          VARCHAR(150),
    tuteur_langue         VARCHAR(30) NOT NULL,
    accord_photo          BOOLEAN NOT NULL,
    statut                VARCHAR(10) NOT NULL,
    motif                 VARCHAR(255),
    deposee_le            TIMESTAMP NOT NULL,
    traitee_le            TIMESTAMP,
    traitee_par_id        UUID,
    inscription_id        UUID,
    CONSTRAINT pk_preinscription PRIMARY KEY (id),
    CONSTRAINT uq_preinscription_numero UNIQUE (etablissement_id, numero),
    CONSTRAINT ck_preinscription_sexe CHECK (sexe IN ('M', 'F')),
    CONSTRAINT ck_preinscription_statut CHECK (statut IN ('DEPOSEE', 'ACCEPTEE', 'REFUSEE') AND (statut <> 'REFUSEE' OR motif IS NOT NULL)),
    CONSTRAINT fk_preinscription_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_preinscription_niveau FOREIGN KEY (niveau_id) REFERENCES niveau (id) ON DELETE CASCADE,
    CONSTRAINT fk_preinscription_traitee_par FOREIGN KEY (traitee_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL,
    CONSTRAINT fk_preinscription_inscription FOREIGN KEY (inscription_id) REFERENCES inscription (id) ON DELETE SET NULL
);
CREATE INDEX idx_preinscription_statut ON preinscription (etablissement_id, statut, deposee_le);

CREATE TABLE preinscription_piece (
    id                UUID NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id  UUID NOT NULL,
    preinscription_id UUID NOT NULL,
    type              VARCHAR(30) NOT NULL,
    nom_fichier       VARCHAR(255) NOT NULL,
    chemin_fichier    VARCHAR(255) NOT NULL,
    CONSTRAINT pk_preinscription_piece PRIMARY KEY (id),
    CONSTRAINT uq_preinscription_piece UNIQUE (preinscription_id, type),
    CONSTRAINT fk_preinscription_piece_preinscription FOREIGN KEY (preinscription_id) REFERENCES preinscription (id) ON DELETE CASCADE,
    CONSTRAINT fk_preinscription_piece_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);
CREATE INDEX idx_preinscription_piece_etablissement ON preinscription_piece (etablissement_id);
