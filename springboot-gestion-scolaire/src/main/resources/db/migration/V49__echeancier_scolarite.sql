-- Échéancier (dates limites + montants attendus pour chaque tranche de scolarité) par niveau et
-- année - permet de juger un retard de paiement par échéance dépassée plutôt que par un seuil
-- global en %, qui pénalisait injustement en début d'année (cf. V48).
CREATE TABLE echeance_scolarite (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL REFERENCES etablissement(id),
    niveau_id UUID NOT NULL REFERENCES niveau(id),
    annee_scolaire_id UUID NOT NULL REFERENCES annee_scolaire(id),
    libelle VARCHAR(100) NOT NULL,
    date_echeance DATE NOT NULL,
    montant NUMERIC(10,2) NOT NULL CHECK (montant >= 0)
);
CREATE INDEX idx_echeance_scolarite_niveau_annee ON echeance_scolarite(niveau_id, annee_scolaire_id);
CREATE INDEX idx_echeance_scolarite_etablissement ON echeance_scolarite(etablissement_id);

-- Le retard est désormais calculé par échéance dépassée (cf. PaiementScolariteService.situation),
-- ce seuil global en % n'a donc plus d'usage.
ALTER TABLE etablissement DROP COLUMN seuil_alerte_paiement_pourcentage;
