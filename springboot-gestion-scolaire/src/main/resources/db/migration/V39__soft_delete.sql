ALTER TABLE eleve ADD COLUMN supprime BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE eleve ADD COLUMN date_suppression TIMESTAMP;

ALTER TABLE utilisateur ADD COLUMN supprime BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE utilisateur ADD COLUMN date_suppression TIMESTAMP;

ALTER TABLE paiement_scolarite ADD COLUMN supprime BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE paiement_scolarite ADD COLUMN date_suppression TIMESTAMP;

ALTER TABLE note ADD COLUMN supprime BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE note ADD COLUMN date_suppression TIMESTAMP;

ALTER TABLE bulletin ADD COLUMN supprime BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE bulletin ADD COLUMN date_suppression TIMESTAMP;

-- Les contraintes UNIQUE existantes deviennent des index partiels : une ligne soft-supprimée ne
-- doit plus bloquer la création d'une nouvelle ligne portant la même clé naturelle.
ALTER TABLE eleve DROP CONSTRAINT uq_eleve_matricule;
CREATE UNIQUE INDEX uq_eleve_matricule ON eleve (matricule, etablissement_id) WHERE supprime = false;
ALTER TABLE eleve DROP CONSTRAINT uq_eleve_utilisateur;
CREATE UNIQUE INDEX uq_eleve_utilisateur ON eleve (utilisateur_id) WHERE supprime = false;

ALTER TABLE utilisateur DROP CONSTRAINT uq_utilisateur_login;
CREATE UNIQUE INDEX uq_utilisateur_login ON utilisateur (login) WHERE supprime = false;
ALTER TABLE utilisateur DROP CONSTRAINT uq_utilisateur_email;
CREATE UNIQUE INDEX uq_utilisateur_email ON utilisateur (email) WHERE supprime = false;

ALTER TABLE paiement_scolarite DROP CONSTRAINT uq_paiement_numero_recu;
CREATE UNIQUE INDEX uq_paiement_numero_recu ON paiement_scolarite (numero_recu, etablissement_id) WHERE supprime = false;

ALTER TABLE note DROP CONSTRAINT uq_note_evaluation_eleve;
CREATE UNIQUE INDEX uq_note_evaluation_eleve ON note (evaluation_id, eleve_id) WHERE supprime = false;
