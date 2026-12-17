-- Suivi des dépenses de l'établissement (salaires, factures, fournitures, entretien...) - cf.
-- signalement "pas de partie dédiée aux dépenses, seulement les paiements reçus des élèves".
CREATE TABLE depense (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL REFERENCES etablissement(id),
    annee_scolaire_id UUID NOT NULL REFERENCES annee_scolaire(id),
    categorie VARCHAR(20) NOT NULL,
    libelle VARCHAR(200) NOT NULL,
    montant NUMERIC(12,2) NOT NULL CHECK (montant > 0),
    date_depense DATE NOT NULL,
    beneficiaire VARCHAR(150),
    chemin_justificatif VARCHAR(255),
    nom_fichier_justificatif VARCHAR(255),
    CONSTRAINT ck_depense_categorie CHECK (categorie IN ('SALAIRE', 'FACTURE', 'FOURNITURE', 'ENTRETIEN', 'AUTRE'))
);
CREATE INDEX idx_depense_annee_etablissement ON depense(annee_scolaire_id, etablissement_id);
