-- ----------------------------------------------------------------------------
-- Nouveau type de notification pour informer manuellement les parents d'une modification
-- ponctuelle de l'emploi du temps (absence enseignant / remplacement / déplacement) - cf. EDT-06.
-- ----------------------------------------------------------------------------
ALTER TABLE notification DROP CONSTRAINT ck_notification_type;
ALTER TABLE notification ADD CONSTRAINT ck_notification_type CHECK (type IN
    ('ABSENCE', 'RETARD', 'BULLETIN_PUBLIE', 'ANNONCE_GENERALE', 'MODIFICATION_EDT'));
