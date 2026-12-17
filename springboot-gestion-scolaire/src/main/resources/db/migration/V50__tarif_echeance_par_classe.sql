-- Permet de surcharger le tarif (et son échéancier) pour une classe spécifique (ex. section
-- bilingue, option payante) en plus du tarif par défaut du niveau - cf. signalement "les montants
-- ne sont pas forcément les mêmes selon les classes". classe_id NULL = s'applique à tout le niveau
-- (comportement inchangé) ; classe_id renseigné = ne s'applique qu'à cette classe précise.
ALTER TABLE grille_tarifaire ADD COLUMN classe_id UUID REFERENCES classe(id);
ALTER TABLE grille_tarifaire DROP CONSTRAINT uq_grille_tarifaire_niveau_annee;
CREATE UNIQUE INDEX uq_grille_tarifaire_niveau_annee ON grille_tarifaire(niveau_id, annee_scolaire_id) WHERE classe_id IS NULL;
CREATE UNIQUE INDEX uq_grille_tarifaire_classe_annee ON grille_tarifaire(classe_id, annee_scolaire_id) WHERE classe_id IS NOT NULL;

ALTER TABLE echeance_scolarite ADD COLUMN classe_id UUID REFERENCES classe(id);
CREATE INDEX idx_echeance_scolarite_classe_annee ON echeance_scolarite(classe_id, annee_scolaire_id);
