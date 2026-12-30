-- Écoles : tous les frais, réductions et prises en charge, échéancier de chaque élève, reçus vérifiables, caisse du jour et rappels.

-- --- Tarifs : par niveau, ou pour une seule série, ou pour une seule classe ---
ALTER TABLE grille_tarifaire ADD COLUMN filiere_id UUID REFERENCES filiere (id);
DROP INDEX uq_grille_tarifaire_niveau_annee;
CREATE UNIQUE INDEX uq_grille_tarifaire_niveau_annee ON grille_tarifaire (niveau_id, annee_scolaire_id) WHERE classe_id IS NULL AND filiere_id IS NULL;
CREATE UNIQUE INDEX uq_grille_tarifaire_filiere_annee ON grille_tarifaire (niveau_id, filiere_id, annee_scolaire_id) WHERE classe_id IS NULL AND filiere_id IS NOT NULL;
ALTER TABLE echeance_scolarite ADD COLUMN filiere_id UUID REFERENCES filiere (id);

-- Tenue, examens, cotisation APE et autres frais ; sans date, ils sont dus à l'inscription.
CREATE TABLE frais_annexe (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    grille_id UUID NOT NULL REFERENCES grille_tarifaire (id) ON DELETE CASCADE,
    type VARCHAR(30) NOT NULL,
    libelle VARCHAR(100) NOT NULL,
    montant NUMERIC(10,2) NOT NULL,
    date_echeance DATE,
    CONSTRAINT ck_frais_annexe_type CHECK (type IN ('TENUE', 'EXAMEN', 'COTISATION_APE', 'AUTRE')),
    CONSTRAINT ck_frais_annexe_montant CHECK (montant > 0)
);
CREATE INDEX idx_frais_annexe_grille ON frais_annexe (grille_id);

-- --- Élèves ---
-- Échéancier convenu avec une famille : il remplace celui de la classe pour la scolarité.
CREATE TABLE echeance_eleve (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    inscription_id UUID NOT NULL REFERENCES inscription (id) ON DELETE CASCADE,
    libelle VARCHAR(100) NOT NULL,
    date_echeance DATE NOT NULL,
    montant NUMERIC(10,2) NOT NULL,
    CONSTRAINT ck_echeance_eleve_montant CHECK (montant > 0)
);
CREATE INDEX idx_echeance_eleve_inscription ON echeance_eleve (inscription_id);

-- Remise, bourse, fratrie : la somme n'est plus due. État, ONG, parrain : elle est due par l'organisme, plus par la famille.
CREATE TABLE remise_scolarite (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    inscription_id UUID NOT NULL REFERENCES inscription (id) ON DELETE CASCADE,
    type VARCHAR(20) NOT NULL,
    frais VARCHAR(30) NOT NULL,
    montant NUMERIC(10,2) NOT NULL,
    organisme VARCHAR(150),
    motif VARCHAR(300) NOT NULL,
    statut VARCHAR(20) NOT NULL,
    demande_par_id UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    demande_le TIMESTAMP NOT NULL,
    decide_par_id UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    decide_le TIMESTAMP,
    reponse VARCHAR(300),
    CONSTRAINT ck_remise_scolarite_type CHECK (type IN ('REMISE', 'BOURSE', 'FRATRIE', 'ETAT', 'ONG', 'PARRAIN')),
    CONSTRAINT ck_remise_scolarite_statut CHECK (statut IN ('DEMANDEE', 'ACCORDEE', 'REFUSEE', 'RETIREE')),
    CONSTRAINT ck_remise_scolarite_montant CHECK (montant > 0),
    CONSTRAINT ck_remise_scolarite_decision CHECK (statut = 'DEMANDEE' OR decide_le IS NOT NULL),
    CONSTRAINT ck_remise_scolarite_organisme CHECK (type NOT IN ('ETAT', 'ONG', 'PARRAIN') OR organisme IS NOT NULL)
);
CREATE INDEX idx_remise_scolarite_inscription ON remise_scolarite (inscription_id);
CREATE INDEX idx_remise_scolarite_etablissement ON remise_scolarite (etablissement_id, statut);

ALTER TABLE inscription
    ADD COLUMN rappels_paiement_suspendus BOOLEAN NOT NULL DEFAULT FALSE;

-- --- Caisse : une par personne et par jour ---
CREATE TABLE caisse_journee (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    caissier_id UUID NOT NULL REFERENCES utilisateur (id),
    jour DATE NOT NULL,
    statut VARCHAR(10) NOT NULL,
    attendu NUMERIC(12,2),
    compte NUMERIC(12,2),
    justification VARCHAR(300),
    comptee_le TIMESTAMP,
    validee_par_id UUID REFERENCES utilisateur (id),
    validee_le TIMESTAMP,
    motif_renvoi VARCHAR(300),
    CONSTRAINT uq_caisse_journee UNIQUE (etablissement_id, caissier_id, jour),
    CONSTRAINT ck_caisse_journee_statut CHECK (statut IN ('OUVERTE', 'COMPTEE', 'VALIDEE')),
    CONSTRAINT ck_caisse_journee_compte CHECK (statut = 'OUVERTE' OR (attendu IS NOT NULL AND compte IS NOT NULL AND comptee_le IS NOT NULL)),
    CONSTRAINT ck_caisse_journee_ecart CHECK (statut = 'OUVERTE' OR attendu = compte OR justification IS NOT NULL),
    CONSTRAINT ck_caisse_journee_validation CHECK (statut <> 'VALIDEE' OR (validee_par_id IS NOT NULL AND validee_le IS NOT NULL AND validee_par_id <> caissier_id))
);
CREATE INDEX idx_caisse_journee_jour ON caisse_journee (etablissement_id, jour);

-- --- Paiements ---
ALTER TABLE paiement_scolarite
    -- Vide quand un même reçu règle plusieurs frais : le détail est dans paiement_imputation.
    ALTER COLUMN type DROP NOT NULL,
    -- Vide pour les paiements d'avant.
    ADD COLUMN mode VARCHAR(20),
    ADD COLUMN reference VARCHAR(100),
    ADD COLUMN enregistre_le TIMESTAMP,
    ADD COLUMN code_verification VARCHAR(40),
    ADD COLUMN inscription_en_attente BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN impressions INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN caisse_id UUID REFERENCES caisse_journee (id),
    -- Versement d'un organisme, pour cette prise en charge.
    ADD COLUMN prise_en_charge_id UUID REFERENCES remise_scolarite (id),
    -- Inscription refusée : la direction rend l'argent ou le garde.
    ADD COLUMN remboursement VARCHAR(10),
    ADD COLUMN remboursement_mode VARCHAR(20),
    ADD COLUMN remboursement_motif VARCHAR(300),
    ADD COLUMN remboursement_par_id UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    ADD COLUMN remboursement_le TIMESTAMP,
    DROP CONSTRAINT ck_paiement_type,
    ADD CONSTRAINT ck_paiement_type CHECK (type IN ('FRAIS_INSCRIPTION', 'TRANCHE_SCOLARITE', 'TENUE', 'EXAMEN', 'COTISATION_APE', 'AUTRE')),
    ADD CONSTRAINT ck_paiement_mode CHECK (mode IN ('ESPECES', 'CHEQUE', 'VIREMENT', 'ORANGE_MONEY', 'MOOV_MONEY', 'WAVE', 'AUTRE_MOBILE')),
    ADD CONSTRAINT ck_paiement_remboursement CHECK (remboursement IS NULL OR (remboursement IN ('RENDU', 'GARDE') AND remboursement_le IS NOT NULL AND remboursement_motif IS NOT NULL));
UPDATE paiement_scolarite SET code_verification = replace(gen_random_uuid()::text, '-', '');
CREATE UNIQUE INDEX uq_paiement_code_verification ON paiement_scolarite (code_verification);
CREATE INDEX idx_paiement_scolarite_caisse ON paiement_scolarite (caisse_id);
CREATE INDEX idx_paiement_scolarite_date ON paiement_scolarite (etablissement_id, date_paiement);

-- Part de chaque paiement pour chaque frais.
CREATE TABLE paiement_imputation (
    paiement_id UUID NOT NULL REFERENCES paiement_scolarite (id) ON DELETE CASCADE,
    type VARCHAR(30) NOT NULL,
    montant NUMERIC(10,2) NOT NULL,
    PRIMARY KEY (paiement_id, type)
);
INSERT INTO paiement_imputation (paiement_id, type, montant) SELECT id, type, montant FROM paiement_scolarite;

-- Dernier numéro de reçu de chaque école : un numéro n'est jamais sauté ni donné deux fois.
CREATE TABLE compteur_recu (
    etablissement_id UUID PRIMARY KEY REFERENCES etablissement (id) ON DELETE CASCADE,
    dernier BIGINT NOT NULL
);
INSERT INTO compteur_recu (etablissement_id, dernier)
SELECT etablissement_id, GREATEST(COUNT(*), MAX(COALESCE(SUBSTRING(numero_recu FROM '^RECU-[0-9]{4}-([0-9]{1,9})$')::BIGINT, 0)))
FROM paiement_scolarite GROUP BY etablissement_id;

-- --- Réglages et rappels ---
CREATE TABLE reglage_frais (
    etablissement_id UUID PRIMARY KEY REFERENCES etablissement (id) ON DELETE CASCADE,
    rappels_actifs BOOLEAN NOT NULL DEFAULT FALSE,
    rappel_avant_jours INTEGER NOT NULL DEFAULT 5,
    rappel_apres_jours INTEGER NOT NULL DEFAULT 7,
    confirmer_paiement BOOLEAN NOT NULL DEFAULT FALSE,
    comptage_exige BOOLEAN NOT NULL DEFAULT TRUE,
    fratrie_pourcentage INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_reglage_frais_jours CHECK (rappel_avant_jours BETWEEN 1 AND 30 AND rappel_apres_jours BETWEEN 1 AND 60),
    CONSTRAINT ck_reglage_frais_fratrie CHECK (fratrie_pourcentage BETWEEN 0 AND 100)
);

-- Un rappel par échéance et par étape.
CREATE TABLE rappel_echeance (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    inscription_id UUID NOT NULL REFERENCES inscription (id) ON DELETE CASCADE,
    date_echeance DATE NOT NULL,
    etape VARCHAR(10) NOT NULL,
    montant NUMERIC(10,2) NOT NULL,
    envoye_le TIMESTAMP NOT NULL,
    CONSTRAINT uq_rappel_echeance UNIQUE (inscription_id, date_echeance, etape),
    CONSTRAINT ck_rappel_echeance_etape CHECK (etape IN ('AVANT', 'JOUR', 'APRES'))
);
