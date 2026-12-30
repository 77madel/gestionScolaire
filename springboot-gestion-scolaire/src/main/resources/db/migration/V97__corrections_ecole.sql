-- Corrections des écoles demandées par le cahier des charges V2.

-- Moyenne d'une matière : (note de classe + 2 x composition) / 3 ; au 1er cycle, la moyenne des compositions.
-- Les poids du 2nd cycle et du lycée restent dans bulletin_coef_devoir et bulletin_coef_examen.
ALTER TABLE etablissement
    ADD COLUMN bulletin_coef_classe_cycle1      NUMERIC(3, 1) NOT NULL DEFAULT 0,
    ADD COLUMN bulletin_coef_composition_cycle1 NUMERIC(3, 1) NOT NULL DEFAULT 1,
    ADD COLUMN seuil_examen_conseil             NUMERIC(4, 2) NOT NULL DEFAULT 9.00;

-- La moyenne d'une matière n'est plus arrondie avant le calcul de la moyenne générale.
ALTER TABLE bulletin_matiere ALTER COLUMN moyenne_matiere TYPE NUMERIC(9, 6);

-- Un dossier refusé n'empêche plus une nouvelle inscription la même année.
ALTER TABLE inscription DROP CONSTRAINT uq_inscription_eleve_annee;
CREATE UNIQUE INDEX uq_inscription_eleve_annee ON inscription (eleve_id, annee_scolaire_id) WHERE statut <> 'REJETE';

-- Passage : moyenne des trimestres suivis, cas laissés au conseil, élèves déjà redoublants.
ALTER TABLE decision_fin_annee
    ADD COLUMN moyenne_annuelle     NUMERIC(5, 2),
    ADD COLUMN a_examiner           BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN alerte_redoublements BOOLEAN NOT NULL DEFAULT FALSE;

-- Carte : un code tiré au hasard remplace le matricule. Les PDF déjà faits seront refaits à la demande.
UPDATE carte_eleve SET qr_code_valeur = replace(gen_random_uuid()::text, '-', ''), fichier_pdf = NULL;
CREATE UNIQUE INDEX uq_carte_eleve_code ON carte_eleve (qr_code_valeur);

-- Paiement : il s'annule avec un motif, par une autre personne que celle qui a encaissé.
ALTER TABLE paiement_scolarite
    ADD COLUMN encaisse_par_id             UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    ADD COLUMN annulation_motif            VARCHAR(300),
    ADD COLUMN annulation_demandee_par_id  UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    ADD COLUMN annulation_demandee_le      TIMESTAMP,
    ADD COLUMN annule_par_id               UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    ADD COLUMN annule_le                   TIMESTAMP,
    ADD CONSTRAINT ck_paiement_annulation_autre_personne CHECK (annule_par_id IS NULL OR encaisse_par_id IS NULL OR annule_par_id <> encaisse_par_id),
    ADD CONSTRAINT ck_paiement_annulation_motif CHECK (annule_le IS NULL OR annulation_motif IS NOT NULL);
