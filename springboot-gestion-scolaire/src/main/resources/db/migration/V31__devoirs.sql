-- ----------------------------------------------------------------------------
-- Devoirs : un enseignant dépose un devoir (par matière/classe/année), avec des
-- consignes et un fichier de consignes optionnel. Chaque élève de la classe peut
-- y soumettre un fichier réponse ; l'enseignant corrige ensuite (note,
-- appréciation, fichier corrigé optionnel).
-- ----------------------------------------------------------------------------
CREATE TABLE devoir (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    titre                   VARCHAR(255) NOT NULL,
    consignes               TEXT,
    matiere_id              UUID NOT NULL,
    classe_id               UUID NOT NULL,
    enseignant_id           UUID NOT NULL,
    annee_scolaire_id       UUID NOT NULL,
    date_creation           TIMESTAMP NOT NULL,
    date_limite             TIMESTAMP,
    fichier_consigne        VARCHAR(500),
    nom_fichier_consigne    VARCHAR(255),
    CONSTRAINT fk_devoir_matiere FOREIGN KEY (matiere_id) REFERENCES matiere (id),
    CONSTRAINT fk_devoir_classe FOREIGN KEY (classe_id) REFERENCES classe (id),
    CONSTRAINT fk_devoir_enseignant FOREIGN KEY (enseignant_id) REFERENCES enseignant (id),
    CONSTRAINT fk_devoir_annee_scolaire FOREIGN KEY (annee_scolaire_id) REFERENCES annee_scolaire (id)
);

CREATE INDEX idx_devoir_classe_annee ON devoir (classe_id, annee_scolaire_id);
CREATE INDEX idx_devoir_enseignant ON devoir (enseignant_id);

CREATE TABLE devoir_soumission (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    devoir_id               UUID NOT NULL,
    eleve_id                UUID NOT NULL,
    date_soumission         TIMESTAMP NOT NULL,
    fichier_reponse         VARCHAR(500) NOT NULL,
    nom_fichier_reponse     VARCHAR(255),
    statut                  VARCHAR(20) NOT NULL DEFAULT 'SOUMIS',
    note                    NUMERIC(5,2),
    appreciation            TEXT,
    fichier_corrige         VARCHAR(500),
    nom_fichier_corrige     VARCHAR(255),
    date_correction         TIMESTAMP,
    CONSTRAINT ck_devoir_soumission_statut CHECK (statut IN ('SOUMIS', 'CORRIGE')),
    CONSTRAINT fk_devoir_soumission_devoir FOREIGN KEY (devoir_id) REFERENCES devoir (id) ON DELETE CASCADE,
    CONSTRAINT fk_devoir_soumission_eleve FOREIGN KEY (eleve_id) REFERENCES eleve (id) ON DELETE CASCADE,
    CONSTRAINT uq_devoir_soumission_eleve UNIQUE (devoir_id, eleve_id)
);

CREATE INDEX idx_devoir_soumission_devoir ON devoir_soumission (devoir_id);
CREATE INDEX idx_devoir_soumission_eleve ON devoir_soumission (eleve_id);
