-- Fil d'actualité in-app (page "Mes notifications"), distinct de la table "notification"
-- (qui trace les envois SMS/e-mail réels vers une passerelle externe).
CREATE TABLE notification_interne (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    destinataire_utilisateur_id UUID NOT NULL REFERENCES utilisateur(id),
    type VARCHAR(20) NOT NULL,
    titre VARCHAR(100) NOT NULL,
    message TEXT NOT NULL,
    lien_cible VARCHAR(255),
    reference_id UUID,
    lue BOOLEAN NOT NULL DEFAULT FALSE,
    date_creation TIMESTAMP NOT NULL DEFAULT now()
);

CREATE INDEX idx_notification_interne_destinataire ON notification_interne (destinataire_utilisateur_id, date_creation DESC);
CREATE INDEX idx_notification_interne_reference ON notification_interne (type, reference_id);

-- Données de seed pour les tests (Ibrahim Sow ELEVE + Aicha Camara PARENT, cf. absences
-- ab5e0000-...0001/0002 déjà seedées en V2).
INSERT INTO notification_interne (id, destinataire_utilisateur_id, type, titre, message, lien_cible, reference_id, lue, date_creation) VALUES
    ('90710000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000004', 'ABSENCE', 'Absences',
     'Une absence vous a été attribuée le 08/09/2026',
     '/espace-eleve/absences?eleveId=e1ec0000-0000-0000-0000-000000000001&absenceId=ab5e0000-0000-0000-0000-000000000001',
     'ab5e0000-0000-0000-0000-000000000001', FALSE, '2026-09-08 08:15:00'),
    ('90710000-0000-0000-0000-000000000002', '00000000-0000-0000-0000-000000000005', 'ABSENCE', 'Absences',
     'Une absence a été attribuée à Ibrahim Sow le 08/09/2026',
     '/espace-eleve/absences?eleveId=e1ec0000-0000-0000-0000-000000000001&absenceId=ab5e0000-0000-0000-0000-000000000001',
     'ab5e0000-0000-0000-0000-000000000001', FALSE, '2026-09-08 08:16:00'),
    ('90710000-0000-0000-0000-000000000003', '00000000-0000-0000-0000-000000000004', 'ABSENCE', 'Retard justifié',
     'Votre retard du 09/09/2026 a été justifié.',
     '/espace-eleve/absences?eleveId=e1ec0000-0000-0000-0000-000000000001&absenceId=ab5e0000-0000-0000-0000-000000000002',
     'ab5e0000-0000-0000-0000-000000000002', TRUE, '2026-09-09 09:05:00'),
    ('90710000-0000-0000-0000-000000000004', '00000000-0000-0000-0000-000000000005', 'INFO', 'Bienvenue',
     'Bienvenue sur le fil d''actualité de l''établissement.', NULL, NULL, FALSE, '2026-09-10 10:00:00');
