-- ----------------------------------------------------------------------------
-- Barème et coefficient par défaut d'un type d'évaluation (devoir/composition/
-- examen), paramétrés par niveau et matière - cf. NOT-02. Pré-remplissent le
-- formulaire de création d'évaluation (NOT-01) sans contraindre l'enseignant,
-- qui peut toujours les ajuster au cas par cas.
-- ----------------------------------------------------------------------------
CREATE TABLE parametrage_evaluation (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    niveau_id       UUID NOT NULL,
    matiere_id      UUID NOT NULL,
    type_evaluation VARCHAR(20) NOT NULL,
    bareme          NUMERIC(5,2) NOT NULL DEFAULT 20.00,
    coefficient     NUMERIC(3,1) NOT NULL DEFAULT 1.0,
    CONSTRAINT ck_parametrage_evaluation_type CHECK (type_evaluation IN ('DEVOIR', 'COMPOSITION', 'EXAMEN')),
    CONSTRAINT uk_parametrage_evaluation UNIQUE (niveau_id, matiere_id, type_evaluation),
    CONSTRAINT fk_parametrage_evaluation_niveau FOREIGN KEY (niveau_id)
        REFERENCES niveau (id) ON DELETE CASCADE,
    CONSTRAINT fk_parametrage_evaluation_matiere FOREIGN KEY (matiere_id)
        REFERENCES matiere (id) ON DELETE CASCADE
);

CREATE INDEX idx_parametrage_evaluation_niveau_matiere ON parametrage_evaluation (niveau_id, matiere_id);
