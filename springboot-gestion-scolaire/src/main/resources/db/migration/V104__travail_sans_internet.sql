-- Caisse et inscriptions sans internet (cahier V2, section 2.4, règle 28).

ALTER TABLE reglage_frais ADD COLUMN caisse_sans_internet BOOLEAN NOT NULL DEFAULT TRUE;

-- Un appareil qui encaisse sans réseau a sa propre série de reçus : A, B, C…
CREATE TABLE poste_caisse (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    appareil UUID NOT NULL,
    serie VARCHAR(3) NOT NULL,
    nom VARCHAR(100) NOT NULL,
    dernier INTEGER NOT NULL DEFAULT 0,
    cree_par_id UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    cree_le TIMESTAMP NOT NULL,
    CONSTRAINT uq_poste_caisse_appareil UNIQUE (etablissement_id, appareil),
    CONSTRAINT uq_poste_caisse_serie UNIQUE (etablissement_id, serie)
);

-- L'identifiant vient de l'appareil : un reçu envoyé deux fois n'est enregistré qu'une fois.
CREATE TABLE recu_sans_internet (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    poste_id UUID NOT NULL REFERENCES poste_caisse (id) ON DELETE CASCADE,
    numero INTEGER NOT NULL CHECK (numero > 0),
    eleve_id UUID REFERENCES eleve (id) ON DELETE CASCADE,
    inscription_attendue UUID,
    eleve_nom VARCHAR(210) NOT NULL,
    annee_scolaire_id UUID NOT NULL REFERENCES annee_scolaire (id) ON DELETE CASCADE,
    type VARCHAR(30),
    montant NUMERIC(10, 2) NOT NULL CHECK (montant > 0),
    saisi_le TIMESTAMP NOT NULL,
    saisi_par_id UUID NOT NULL REFERENCES utilisateur (id),
    recu_le TIMESTAMP NOT NULL,
    statut VARCHAR(12) NOT NULL,
    motif VARCHAR(400),
    paiement_id UUID REFERENCES paiement_scolarite (id) ON DELETE SET NULL,
    tranche_par_id UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    tranche_le TIMESTAMP,
    CONSTRAINT uq_recu_sans_internet_numero UNIQUE (poste_id, numero),
    CONSTRAINT ck_recu_sans_internet_statut CHECK (statut IN ('A_VERIFIER', 'ENREGISTRE', 'ANNULE')),
    CONSTRAINT ck_recu_sans_internet_eleve CHECK (eleve_id IS NOT NULL OR inscription_attendue IS NOT NULL)
);
CREATE INDEX idx_recu_sans_internet_attente ON recu_sans_internet (etablissement_id) WHERE statut = 'A_VERIFIER';

-- Même principe pour une inscription saisie sans réseau.
CREATE TABLE inscription_sans_internet (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    eleve_id UUID NOT NULL REFERENCES eleve (id) ON DELETE CASCADE,
    inscription_id UUID NOT NULL REFERENCES inscription (id) ON DELETE CASCADE,
    saisi_le TIMESTAMP NOT NULL,
    recu_le TIMESTAMP NOT NULL
);
