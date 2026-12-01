-- ----------------------------------------------------------------------------
-- Supports de cours (PDF/Word) déposés par un enseignant pour une affectation
-- (sa classe/matière/année) - cf. demande "les profs peuvent ajouter des cours
-- liés à leur programme, l'élève voit tous les programmes liés à sa classe".
-- ----------------------------------------------------------------------------
CREATE TABLE support_cours (
    id                          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    affectation_enseignant_id   UUID NOT NULL,
    titre                       VARCHAR(255) NOT NULL,
    nom_fichier_original        VARCHAR(255) NOT NULL,
    chemin_fichier              VARCHAR(255) NOT NULL,
    date_ajout                  TIMESTAMP NOT NULL,
    CONSTRAINT fk_support_cours_affectation FOREIGN KEY (affectation_enseignant_id)
        REFERENCES affectation_enseignant (id) ON DELETE CASCADE
);

CREATE INDEX idx_support_cours_affectation ON support_cours (affectation_enseignant_id);
