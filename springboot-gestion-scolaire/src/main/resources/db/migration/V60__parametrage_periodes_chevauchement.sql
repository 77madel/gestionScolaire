-- Paramétrage des périodes par établissement : par défaut, deux périodes d'une même année
-- scolaire ne peuvent plus se chevaucher (ex. une période du 01/11 au 01/02 acceptée alors que le
-- trimestre 1 va du 01/10 au 31/12). Un établissement qui en a besoin peut l'autoriser.
ALTER TABLE etablissement ADD COLUMN periodes_chevauchement_autorise BOOLEAN NOT NULL DEFAULT FALSE;
