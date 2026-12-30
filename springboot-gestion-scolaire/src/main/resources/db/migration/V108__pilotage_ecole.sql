-- Pilotage de l'école (cahier V2, § 4.8, automatismes 18 et 19). Les statistiques se calculent sur les données existantes :
-- seuls s'enregistrent les états demandés par l'administration et le jour de la synthèse.

-- Demandé par les états du CAP et de l'AE.
ALTER TABLE enseignant ADD COLUMN sexe VARCHAR(5) CHECK (sexe IN ('M', 'F'));

CREATE TABLE etat_demande (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    etablissement_id  UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    annee_scolaire_id UUID NOT NULL REFERENCES annee_scolaire (id) ON DELETE CASCADE,
    destinataire      VARCHAR(10) NOT NULL CHECK (destinataire IN ('CAP', 'AE', 'AUTRE')),
    objet             VARCHAR(150),
    date_situation    DATE NOT NULL,
    a_rendre_le       DATE,
    dernier_rappel    INTEGER,
    -- Chiffres figés au moment de l'envoi.
    contenu           TEXT,
    remarque          VARCHAR(500),
    transmis_le       TIMESTAMP,
    transmis_par_id   UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    CONSTRAINT ck_etat_demande_transmis CHECK ((transmis_le IS NULL) = (contenu IS NULL))
);
CREATE INDEX idx_etat_demande_ecole ON etat_demande (etablissement_id, a_rendre_le);

CREATE TABLE reglage_pilotage (
    etablissement_id  UUID PRIMARY KEY REFERENCES etablissement (id) ON DELETE CASCADE,
    -- 1 : lundi, 7 : dimanche, 0 : jamais.
    jour_synthese     INTEGER NOT NULL DEFAULT 1 CHECK (jour_synthese BETWEEN 0 AND 7),
    derniere_synthese DATE
);
