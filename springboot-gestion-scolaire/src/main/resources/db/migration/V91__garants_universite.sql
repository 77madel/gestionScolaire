-- Espace université : espace du garant (EF-POR-03).

-- Un compte garant (rôle PARENT) relié à un étudiant, et ce que cet étudiant accepte de lui montrer.
CREATE TABLE univ_garant (
    id               UUID NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL,
    eleve_id         UUID NOT NULL,
    utilisateur_id   UUID NOT NULL,
    lien             VARCHAR(15) NOT NULL,
    resultats        BOOLEAN NOT NULL,
    paiements        BOOLEAN NOT NULL,
    absences         BOOLEAN NOT NULL,
    accord_le        TIMESTAMP,
    accord_par_id    UUID,
    cree_le          TIMESTAMP NOT NULL,
    CONSTRAINT pk_univ_garant PRIMARY KEY (id),
    CONSTRAINT uq_univ_garant UNIQUE (eleve_id, utilisateur_id),
    CONSTRAINT fk_univ_garant_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_garant_eleve FOREIGN KEY (eleve_id) REFERENCES eleve (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_garant_utilisateur FOREIGN KEY (utilisateur_id) REFERENCES utilisateur (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_garant_accord_par FOREIGN KEY (accord_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_univ_garant_utilisateur ON univ_garant (utilisateur_id);
CREATE INDEX idx_univ_garant_etablissement ON univ_garant (etablissement_id);

-- Avant cet âge, le garant voit tout sans l'accord de l'étudiant. Une université sans ligne suit la valeur par défaut.
CREATE TABLE univ_reglage_garant (
    etablissement_id UUID NOT NULL,
    majorite         INTEGER NOT NULL,
    CONSTRAINT pk_univ_reglage_garant PRIMARY KEY (etablissement_id),
    CONSTRAINT ck_univ_reglage_garant CHECK (majorite BETWEEN 15 AND 25),
    CONSTRAINT fk_univ_reglage_garant_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);

-- Un compte limité à une formation ne tient que les garants des étudiants de celle-ci.
DO $$
BEGIN
    EXECUTE 'CREATE OR REPLACE VIEW univ_localisation AS ' || rtrim(pg_get_viewdef('univ_localisation'::regclass), '; ' || chr(10))
        || ' UNION ALL SELECT x.id, i.formation_id FROM univ_garant x JOIN univ_inscription i ON i.eleve_id = x.eleve_id';
END $$;
