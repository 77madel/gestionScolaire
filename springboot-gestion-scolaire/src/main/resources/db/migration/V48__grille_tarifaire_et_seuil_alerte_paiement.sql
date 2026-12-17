-- Montants attendus par niveau/année : permet de calculer ce qu'un élève doit encore payer, tous
-- types de paiement confondus (jusqu'ici FRAIS_INSCRIPTION et TRANCHE_SCOLARITE n'avaient aucun
-- lien entre eux ni avec un quelconque montant de référence).
CREATE TABLE grille_tarifaire (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL REFERENCES etablissement(id),
    niveau_id UUID NOT NULL REFERENCES niveau(id),
    annee_scolaire_id UUID NOT NULL REFERENCES annee_scolaire(id),
    montant_frais_inscription NUMERIC(10,2) NOT NULL DEFAULT 0 CHECK (montant_frais_inscription >= 0),
    montant_scolarite_annuelle NUMERIC(10,2) NOT NULL DEFAULT 0 CHECK (montant_scolarite_annuelle >= 0),
    CONSTRAINT uq_grille_tarifaire_niveau_annee UNIQUE (niveau_id, annee_scolaire_id)
);
CREATE INDEX idx_grille_tarifaire_etablissement ON grille_tarifaire(etablissement_id);

-- Seuil (%) du montant dû en-dessous duquel un élève est signalé "en retard de paiement" - cf.
-- PaiementScolariteService.situation. Alerte visuelle uniquement, ne bloque aucune action.
ALTER TABLE etablissement ADD COLUMN seuil_alerte_paiement_pourcentage INTEGER NOT NULL DEFAULT 50;
