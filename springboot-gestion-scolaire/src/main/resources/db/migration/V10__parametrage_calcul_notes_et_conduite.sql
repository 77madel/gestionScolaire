-- ----------------------------------------------------------------------------
-- Paramétrage, par établissement, du poids des devoirs/examens dans la moyenne
-- de matière, et calcul automatique de la note de conduite (assiduité +
-- discipline) à partir des absences non justifiées et des incidents.
-- ----------------------------------------------------------------------------
ALTER TABLE etablissement
    ADD COLUMN bulletin_coef_devoir          NUMERIC(3,1) NOT NULL DEFAULT 1.0,
    ADD COLUMN bulletin_coef_examen          NUMERIC(3,1) NOT NULL DEFAULT 2.0,
    ADD COLUMN bulletin_coef_conduite        NUMERIC(3,1) NOT NULL DEFAULT 1.0,
    ADD COLUMN bulletin_conduite_note_base   NUMERIC(4,2) NOT NULL DEFAULT 18.00,
    ADD COLUMN bulletin_conduite_penalite    NUMERIC(4,2) NOT NULL DEFAULT 2.00;

ALTER TABLE bulletin
    ADD COLUMN note_conduite NUMERIC(4,2) NULL;

CREATE TABLE incident_discipline (
    id                       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    eleve_id                 UUID NOT NULL,
    periode_id               UUID NOT NULL,
    date                     DATE NOT NULL,
    motif                    VARCHAR(255) NOT NULL,
    saisi_par_utilisateur_id UUID NOT NULL,
    date_saisie              TIMESTAMP NOT NULL DEFAULT now(),
    CONSTRAINT fk_incident_discipline_eleve FOREIGN KEY (eleve_id) REFERENCES eleve (id) ON DELETE CASCADE,
    CONSTRAINT fk_incident_discipline_periode FOREIGN KEY (periode_id) REFERENCES periode (id),
    CONSTRAINT fk_incident_discipline_utilisateur FOREIGN KEY (saisi_par_utilisateur_id) REFERENCES utilisateur (id)
);

CREATE INDEX idx_incident_discipline_eleve ON incident_discipline (eleve_id);
CREATE INDEX idx_incident_discipline_periode ON incident_discipline (periode_id);
