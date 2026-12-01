-- ----------------------------------------------------------------------------
-- Modèle paramétrable (par établissement) de lettre d'avertissement pour
-- absences répétées, et archivage de chaque lettre générée - cf. ABS-08.
-- ----------------------------------------------------------------------------
ALTER TABLE etablissement
    ADD COLUMN lettre_avertissement_modele TEXT;

CREATE TABLE lettre_avertissement (
    id                          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    eleve_id                    UUID NOT NULL,
    classe_id                   UUID,
    date_debut                  DATE NOT NULL,
    date_fin                    DATE NOT NULL,
    absences_non_justifiees     BIGINT NOT NULL,
    retards_non_justifies       BIGINT NOT NULL,
    contenu                     TEXT NOT NULL,
    chemin_pdf                  VARCHAR(255) NOT NULL,
    saisi_par_utilisateur_id    UUID NOT NULL,
    date_generation             TIMESTAMP NOT NULL,
    CONSTRAINT fk_lettre_avertissement_eleve FOREIGN KEY (eleve_id)
        REFERENCES eleve (id) ON DELETE RESTRICT,
    CONSTRAINT fk_lettre_avertissement_classe FOREIGN KEY (classe_id)
        REFERENCES classe (id) ON DELETE SET NULL,
    CONSTRAINT fk_lettre_avertissement_saisi_par FOREIGN KEY (saisi_par_utilisateur_id)
        REFERENCES utilisateur (id) ON DELETE RESTRICT
);

CREATE INDEX idx_lettre_avertissement_eleve ON lettre_avertissement (eleve_id);
