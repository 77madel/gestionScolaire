-- ----------------------------------------------------------------------------
-- Filières (séries) permettant de distinguer, au sein d'un même niveau scolaire,
-- des classes avec des matières/coefficients/volumes horaires différents
-- (ex. Terminale D - Scientifique vs Terminale A - Littéraire) - cf. CLS-04.
-- ----------------------------------------------------------------------------
CREATE TABLE filiere (
    id      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    libelle VARCHAR(60) NOT NULL,
    code    VARCHAR(10),
    CONSTRAINT uq_filiere_code UNIQUE (code)
);

ALTER TABLE classe
    ADD COLUMN filiere_id UUID NULL,
    ADD CONSTRAINT fk_classe_filiere FOREIGN KEY (filiere_id)
        REFERENCES filiere (id) ON DELETE SET NULL;

ALTER TABLE matiere_niveau
    ADD COLUMN filiere_id UUID NULL,
    ADD CONSTRAINT fk_matiere_niveau_filiere FOREIGN KEY (filiere_id)
        REFERENCES filiere (id) ON DELETE CASCADE;

-- Une ligne sans filière (filiere_id NULL) s'applique à toutes les classes du niveau ;
-- une ligne avec filière ne s'applique qu'aux classes de cette filière précise.
ALTER TABLE matiere_niveau DROP CONSTRAINT uq_matiere_niveau;
ALTER TABLE matiere_niveau ADD CONSTRAINT uq_matiere_niveau UNIQUE (matiere_id, niveau_id, filiere_id);
