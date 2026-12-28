-- Second établissement de test ("Lycée B"), à côté de l'établissement du seed V2 ("INTEC SUP",
-- appelé A dans les tests). Sert aux tests d'isolation : aucune donnée de B ne doit être visible
-- depuis un compte de A, et inversement. Idempotent (ON CONFLICT DO NOTHING) : peut être rejoué.
-- Identifiants fixes, préfixe "bbbb" pour les reconnaître dans les réponses JSON.
-- Mot de passe du compte admin.lyceeb : le même que les comptes du seed (Password123!).

INSERT INTO etablissement (id, nom, adresse, profil) VALUES
    ('bbbb0000-0000-0000-0000-00000000e7ab', 'Lycée B (test)', 'Ségou, Mali', 'SECONDAIRE')
ON CONFLICT DO NOTHING;

INSERT INTO annee_scolaire (id, libelle, date_debut, date_fin, statut, etablissement_id) VALUES
    ('bbbb0000-0000-0000-0000-0000000a0001', '2025-2026', '2025-09-01', '2026-06-30', 'ACTIVE', 'bbbb0000-0000-0000-0000-00000000e7ab')
ON CONFLICT DO NOTHING;

UPDATE etablissement SET annee_scolaire_active_id = 'bbbb0000-0000-0000-0000-0000000a0001'
WHERE id = 'bbbb0000-0000-0000-0000-00000000e7ab';

INSERT INTO utilisateur (id, nom, prenom, login, mot_de_passe_hash, role, statut_actif, date_creation, etablissement_id) VALUES
    ('bbbb0000-0000-0000-0000-0000000f0001', 'Coulibaly', 'Seydou', 'admin.lyceeb',
     '$2b$10$QByaXiYKMFODmuYRgEP4x.jL.DsDKuG1ov7kWvzOQBnPh6wh4rWhC', 'ADMINISTRATEUR', TRUE, now(),
     'bbbb0000-0000-0000-0000-00000000e7ab')
ON CONFLICT DO NOTHING;

INSERT INTO niveau (id, libelle, ordre, cycle, etablissement_id) VALUES
    ('bbbb0000-0000-0000-0000-0000000b0010', '10e année', 10, 'SECONDAIRE', 'bbbb0000-0000-0000-0000-00000000e7ab')
ON CONFLICT DO NOTHING;

INSERT INTO classe (id, niveau_id, annee_scolaire_id, nom, effectif_max, etablissement_id) VALUES
    ('bbbb0000-0000-0000-0000-0000000c0001', 'bbbb0000-0000-0000-0000-0000000b0010', 'bbbb0000-0000-0000-0000-0000000a0001',
     '10e A', 45, 'bbbb0000-0000-0000-0000-00000000e7ab')
ON CONFLICT DO NOTHING;

INSERT INTO enseignant (id, matricule_enseignant, nom, prenom, statut, etablissement_id) VALUES
    ('bbbb0000-0000-0000-0000-0000000e0001', 'ENS-B-001', 'Dembele', 'Mariam', 'ACTIF', 'bbbb0000-0000-0000-0000-00000000e7ab')
ON CONFLICT DO NOTHING;

INSERT INTO eleve (id, matricule, nom, prenom, date_naissance, sexe, statut_scolarite, statut_dossier,
                   date_inscription_initiale, etablissement_id) VALUES
    ('bbbb0000-0000-0000-0000-00000000e1e0', 'B-2026-00001', 'Keita', 'Oumou', '2010-03-02', 'F', 'ACTIF', 'VALIDE',
     '2025-09-01', 'bbbb0000-0000-0000-0000-00000000e7ab')
ON CONFLICT DO NOTHING;

INSERT INTO inscription (id, eleve_id, classe_id, annee_scolaire_id, type, date_inscription, statut, etablissement_id) VALUES
    ('bbbb0000-0000-0000-0000-000000001001', 'bbbb0000-0000-0000-0000-00000000e1e0', 'bbbb0000-0000-0000-0000-0000000c0001',
     'bbbb0000-0000-0000-0000-0000000a0001', 'NOUVELLE', '2025-09-01', 'VALIDE', 'bbbb0000-0000-0000-0000-00000000e7ab')
ON CONFLICT DO NOTHING;

INSERT INTO paiement_scolarite (id, eleve_id, annee_scolaire_id, type, montant, date_paiement, statut, etablissement_id) VALUES
    ('bbbb0000-0000-0000-0000-000000002001', 'bbbb0000-0000-0000-0000-00000000e1e0', 'bbbb0000-0000-0000-0000-0000000a0001',
     'FRAIS_INSCRIPTION', 25000, '2025-09-01', 'PAYE', 'bbbb0000-0000-0000-0000-00000000e7ab')
ON CONFLICT DO NOTHING;

INSERT INTO depense (id, etablissement_id, annee_scolaire_id, categorie, libelle, montant, date_depense) VALUES
    ('bbbb0000-0000-0000-0000-0000000d0001', 'bbbb0000-0000-0000-0000-00000000e7ab', 'bbbb0000-0000-0000-0000-0000000a0001',
     'FOURNITURE', 'Craies', 5000, '2025-10-01')
ON CONFLICT DO NOTHING;
