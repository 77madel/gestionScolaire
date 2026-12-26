-- Bibliothécaire d'une université : tient le catalogue et les prêts, et n'accède à rien d'autre.
ALTER TABLE utilisateur DROP CONSTRAINT ck_utilisateur_role;
ALTER TABLE utilisateur ADD CONSTRAINT ck_utilisateur_role CHECK (role IN
    ('ADMINISTRATEUR', 'SECRETARIAT', 'RESPONSABLE_PEDAGOGIQUE', 'ENSEIGNANT', 'PARENT', 'ELEVE', 'BIBLIOTHECAIRE', 'SUPER_ADMIN'));
