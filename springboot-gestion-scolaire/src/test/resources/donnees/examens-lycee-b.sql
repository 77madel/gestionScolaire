-- Étape 5 : une Terminale dans le Lycée B (après etablissement-b.sql). Son ordre très élevé en
-- fait le dernier niveau du secondaire de B, même si d'autres tests y ajoutent des niveaux.
INSERT INTO niveau (id, libelle, ordre, cycle, etablissement_id) VALUES
    ('bbbb0000-0000-0000-0000-0000000b0012', 'Terminale (examens)', 1000000, 'SECONDAIRE', 'bbbb0000-0000-0000-0000-00000000e7ab')
ON CONFLICT DO NOTHING;

INSERT INTO classe (id, niveau_id, annee_scolaire_id, nom, effectif_max, etablissement_id) VALUES
    ('bbbb0000-0000-0000-0000-0000000c0012', 'bbbb0000-0000-0000-0000-0000000b0012', 'bbbb0000-0000-0000-0000-0000000a0001',
     'Terminale A', 45, 'bbbb0000-0000-0000-0000-00000000e7ab')
ON CONFLICT DO NOTHING;

INSERT INTO eleve (id, matricule, nom, prenom, date_naissance, sexe, statut_scolarite, statut_dossier,
                   date_inscription_initiale, etablissement_id) VALUES
    ('bbbb0000-0000-0000-0000-00000000e1e2', 'B-2026-00012', 'Traore', 'Moussa', '2007-05-14', 'M', 'ACTIF', 'VALIDE',
     '2025-09-01', 'bbbb0000-0000-0000-0000-00000000e7ab')
ON CONFLICT DO NOTHING;

INSERT INTO inscription (id, eleve_id, classe_id, annee_scolaire_id, type, date_inscription, statut, etablissement_id) VALUES
    ('bbbb0000-0000-0000-0000-000000001012', 'bbbb0000-0000-0000-0000-00000000e1e2', 'bbbb0000-0000-0000-0000-0000000c0012',
     'bbbb0000-0000-0000-0000-0000000a0001', 'NOUVELLE', '2025-09-01', 'VALIDE', 'bbbb0000-0000-0000-0000-00000000e7ab')
ON CONFLICT DO NOTHING;
