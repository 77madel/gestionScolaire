-- Établissement universitaire de test ("Université C") pour le module LMD (étape 8).
-- Identifiants fixes, préfixe "cccc". Idempotent. Mot de passe de admin.univc : Password123!.
-- Les deux étudiants n'ont aucun tuteur : un étudiant majeur n'en a pas besoin.

INSERT INTO etablissement (id, nom, adresse, profil) VALUES
    ('cccc0000-0000-0000-0000-00000000e7ab', 'Université C (test)', 'Bamako, Mali', 'UNIVERSITE')
ON CONFLICT DO NOTHING;

INSERT INTO annee_scolaire (id, libelle, date_debut, date_fin, statut, etablissement_id) VALUES
    ('cccc0000-0000-0000-0000-0000000a0001', '2025-2026', '2025-10-01', '2026-07-31', 'ACTIVE', 'cccc0000-0000-0000-0000-00000000e7ab')
ON CONFLICT DO NOTHING;

UPDATE etablissement SET annee_scolaire_active_id = 'cccc0000-0000-0000-0000-0000000a0001'
WHERE id = 'cccc0000-0000-0000-0000-00000000e7ab';

INSERT INTO utilisateur (id, nom, prenom, login, mot_de_passe_hash, role, statut_actif, date_creation, etablissement_id) VALUES
    ('cccc0000-0000-0000-0000-0000000f0001', 'Traore', 'Aminata', 'admin.univc',
     '$2b$10$QByaXiYKMFODmuYRgEP4x.jL.DsDKuG1ov7kWvzOQBnPh6wh4rWhC', 'ADMINISTRATEUR', TRUE, now(),
     'cccc0000-0000-0000-0000-00000000e7ab')
ON CONFLICT DO NOTHING;

INSERT INTO niveau (id, libelle, ordre, cycle, etablissement_id) VALUES
    ('cccc0000-0000-0000-0000-0000000b0013', 'Licence 1', 13, 'UNIVERSITE', 'cccc0000-0000-0000-0000-00000000e7ab')
ON CONFLICT DO NOTHING;

INSERT INTO classe (id, niveau_id, annee_scolaire_id, nom, effectif_max, etablissement_id) VALUES
    ('cccc0000-0000-0000-0000-0000000c0001', 'cccc0000-0000-0000-0000-0000000b0013', 'cccc0000-0000-0000-0000-0000000a0001',
     'L1 Informatique A', 120, 'cccc0000-0000-0000-0000-00000000e7ab')
ON CONFLICT DO NOTHING;

INSERT INTO eleve (id, matricule, nom, prenom, date_naissance, sexe, statut_scolarite, statut_dossier,
                   date_inscription_initiale, etablissement_id) VALUES
    ('cccc0000-0000-0000-0000-00000000e1e1', 'C-2025-00001', 'Diarra', 'Awa', '2005-01-15', 'F', 'ACTIF', 'VALIDE',
     '2025-10-01', 'cccc0000-0000-0000-0000-00000000e7ab'),
    ('cccc0000-0000-0000-0000-00000000e1e2', 'C-2025-00002', 'Sangare', 'Moussa', '2004-06-20', 'M', 'ACTIF', 'VALIDE',
     '2025-10-01', 'cccc0000-0000-0000-0000-00000000e7ab')
ON CONFLICT DO NOTHING;

INSERT INTO inscription (id, eleve_id, classe_id, annee_scolaire_id, type, date_inscription, statut, etablissement_id) VALUES
    ('cccc0000-0000-0000-0000-000000001001', 'cccc0000-0000-0000-0000-00000000e1e1', 'cccc0000-0000-0000-0000-0000000c0001',
     'cccc0000-0000-0000-0000-0000000a0001', 'NOUVELLE', '2025-10-01', 'VALIDE', 'cccc0000-0000-0000-0000-00000000e7ab'),
    ('cccc0000-0000-0000-0000-000000001002', 'cccc0000-0000-0000-0000-00000000e1e2', 'cccc0000-0000-0000-0000-0000000c0001',
     'cccc0000-0000-0000-0000-0000000a0001', 'NOUVELLE', '2025-10-01', 'VALIDE', 'cccc0000-0000-0000-0000-00000000e7ab')
ON CONFLICT DO NOTHING;
