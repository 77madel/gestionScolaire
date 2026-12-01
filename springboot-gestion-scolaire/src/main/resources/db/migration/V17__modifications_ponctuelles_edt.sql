-- ----------------------------------------------------------------------------
-- Modifications ponctuelles de l'emploi du temps (absence enseignant, remplacement,
-- déplacement de cours) - cf. EDT-06. Réutilise la table absence en élargissant son
-- rôle à "modification ponctuelle" : eleve devient optionnel, et de nouvelles colonnes
-- permettent de représenter une absence d'enseignant, l'affectation d'un remplaçant,
-- ou le déplacement d'une occurrence de cours vers une autre date/heure/salle.
-- ----------------------------------------------------------------------------
ALTER TABLE absence
    ALTER COLUMN eleve_id DROP NOT NULL,
    ALTER COLUMN statut_justification DROP NOT NULL;

ALTER TABLE absence DROP CONSTRAINT ck_absence_type;
ALTER TABLE absence ADD CONSTRAINT ck_absence_type CHECK (type IN
    ('ABSENCE', 'RETARD', 'ABSENCE_ENSEIGNANT', 'REMPLACEMENT', 'DEPLACEMENT'));

ALTER TABLE absence
    ADD COLUMN enseignant_id UUID,
    ADD COLUMN enseignant_remplacant_id UUID,
    ADD COLUMN nouvelle_date DATE,
    ADD COLUMN nouvelle_heure_debut TIME,
    ADD COLUMN nouvelle_heure_fin TIME,
    ADD COLUMN nouvelle_salle_id UUID;

ALTER TABLE absence
    ADD CONSTRAINT fk_absence_enseignant FOREIGN KEY (enseignant_id)
        REFERENCES enseignant (id) ON DELETE SET NULL,
    ADD CONSTRAINT fk_absence_enseignant_remplacant FOREIGN KEY (enseignant_remplacant_id)
        REFERENCES enseignant (id) ON DELETE SET NULL,
    ADD CONSTRAINT fk_absence_nouvelle_salle FOREIGN KEY (nouvelle_salle_id)
        REFERENCES salle (id) ON DELETE SET NULL;
