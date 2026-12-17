-- Un paiement négatif ou nul ne doit pas pouvoir recevoir de numéro de reçu.
ALTER TABLE paiement_scolarite
    ADD CONSTRAINT ck_paiement_montant_positif CHECK (montant > 0);
