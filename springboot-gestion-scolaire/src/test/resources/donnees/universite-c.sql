-- Université de test ("Université C"). Identifiants fixes, préfixe "cccc". Idempotent.
-- Mot de passe des comptes : Password123!.

INSERT INTO etablissement (id, nom, adresse, profil) VALUES
    ('cccc0000-0000-0000-0000-00000000e7ab', 'Université C (test)', 'Bamako, Mali', 'UNIVERSITE')
ON CONFLICT DO NOTHING;

INSERT INTO utilisateur (id, nom, prenom, login, mot_de_passe_hash, role, statut_actif, date_creation, etablissement_id) VALUES
    ('cccc0000-0000-0000-0000-0000000f0001', 'Traore', 'Aminata', 'admin.univc',
     '$2b$10$QByaXiYKMFODmuYRgEP4x.jL.DsDKuG1ov7kWvzOQBnPh6wh4rWhC', 'ADMINISTRATEUR', TRUE, now(),
     'cccc0000-0000-0000-0000-00000000e7ab'),
    ('cccc0000-0000-0000-0000-0000000f0002', 'Keita', 'Oumar', 'resp.univc',
     '$2b$10$QByaXiYKMFODmuYRgEP4x.jL.DsDKuG1ov7kWvzOQBnPh6wh4rWhC', 'RESPONSABLE_PEDAGOGIQUE', TRUE, now(),
     'cccc0000-0000-0000-0000-00000000e7ab'),
    ('cccc0000-0000-0000-0000-0000000f0003', 'Coulibaly', 'Fanta', 'scol.univc',
     '$2b$10$QByaXiYKMFODmuYRgEP4x.jL.DsDKuG1ov7kWvzOQBnPh6wh4rWhC', 'SECRETARIAT', TRUE, now(),
     'cccc0000-0000-0000-0000-00000000e7ab')
ON CONFLICT DO NOTHING;
