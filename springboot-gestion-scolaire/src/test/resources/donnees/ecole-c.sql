-- École C : une école fondamentale complète, pour les règles du cahier des charges V2. Rejouable, préfixe "cccc".
-- Mot de passe des comptes : Password123!

INSERT INTO etablissement (id, nom, adresse, profil) VALUES
    ('cccc0000-0000-0000-0000-00000000e7ab', 'École C (test)', 'Kayes, Mali', 'FONDAMENTAL') ON CONFLICT DO NOTHING;
INSERT INTO annee_scolaire (id, libelle, date_debut, date_fin, statut, etablissement_id) VALUES
    ('cccc0000-0000-0000-0000-0000000a0001', '2026-2027', '2026-10-01', CURRENT_DATE + 200, 'ACTIVE', 'cccc0000-0000-0000-0000-00000000e7ab') ON CONFLICT DO NOTHING;
UPDATE etablissement SET annee_scolaire_active_id = 'cccc0000-0000-0000-0000-0000000a0001' WHERE id = 'cccc0000-0000-0000-0000-00000000e7ab';

INSERT INTO utilisateur (id, nom, prenom, login, mot_de_passe_hash, role, statut_actif, date_creation, etablissement_id)
SELECT ('cccc0000-0000-0000-0000-0000000f000' || n)::uuid, nom, prenom, login, '$2b$10$QByaXiYKMFODmuYRgEP4x.jL.DsDKuG1ov7kWvzOQBnPh6wh4rWhC', role, TRUE, now(),
       'cccc0000-0000-0000-0000-00000000e7ab'
FROM (VALUES (1, 'Sidibé', 'Awa', 'direction.c', 'ADMINISTRATEUR'), (2, 'Touré', 'Issa', 'adjoint.c', 'ADMINISTRATEUR'),
             (3, 'Konaté', 'Rokia', 'secretaire.c', 'SECRETARIAT'), (4, 'Diarra', 'Moussa', 'maitre.c', 'ENSEIGNANT')) AS u (n, nom, prenom, login, role)
ON CONFLICT DO NOTHING;

INSERT INTO niveau (id, libelle, ordre, cycle, etablissement_id) VALUES
    ('cccc0000-0000-0000-0000-0000000b0007', '7e année', 7, 'FONDAMENTAL_2', 'cccc0000-0000-0000-0000-00000000e7ab'),
    ('cccc0000-0000-0000-0000-0000000b0008', '8e année', 8, 'FONDAMENTAL_2', 'cccc0000-0000-0000-0000-00000000e7ab') ON CONFLICT DO NOTHING;
INSERT INTO classe (id, niveau_id, annee_scolaire_id, nom, effectif_max, etablissement_id) VALUES
    ('cccc0000-0000-0000-0000-0000000c0001', 'cccc0000-0000-0000-0000-0000000b0007', 'cccc0000-0000-0000-0000-0000000a0001', '7e A', 45, 'cccc0000-0000-0000-0000-00000000e7ab') ON CONFLICT DO NOTHING;
INSERT INTO salle (id, nom, capacite, etablissement_id) VALUES
    ('cccc0000-0000-0000-0000-000000005a11', 'Salle C1', 45, 'cccc0000-0000-0000-0000-00000000e7ab') ON CONFLICT DO NOTHING;
INSERT INTO matiere (id, libelle, code, etablissement_id) VALUES
    ('cccc0000-0000-0000-0000-00000000aa01', 'Mathématiques', 'MATH-C', 'cccc0000-0000-0000-0000-00000000e7ab') ON CONFLICT DO NOTHING;
INSERT INTO matiere_niveau (id, matiere_id, niveau_id, coefficient, volume_horaire_hebdo, etablissement_id) VALUES
    ('cccc0000-0000-0000-0000-00000000ab01', 'cccc0000-0000-0000-0000-00000000aa01', 'cccc0000-0000-0000-0000-0000000b0007', 4, 4, 'cccc0000-0000-0000-0000-00000000e7ab') ON CONFLICT DO NOTHING;
INSERT INTO enseignant (id, utilisateur_id, matricule_enseignant, nom, prenom, statut, etablissement_id) VALUES
    ('cccc0000-0000-0000-0000-0000000e0001', 'cccc0000-0000-0000-0000-0000000f0004', 'ENS-C-001', 'Diarra', 'Moussa', 'ACTIF', 'cccc0000-0000-0000-0000-00000000e7ab') ON CONFLICT DO NOTHING;
INSERT INTO affectation_enseignant (id, enseignant_id, classe_id, matiere_id, annee_scolaire_id, volume_horaire, etablissement_id) VALUES
    ('cccc0000-0000-0000-0000-00000000af01', 'cccc0000-0000-0000-0000-0000000e0001', 'cccc0000-0000-0000-0000-0000000c0001', 'cccc0000-0000-0000-0000-00000000aa01',
     'cccc0000-0000-0000-0000-0000000a0001', 4, 'cccc0000-0000-0000-0000-00000000e7ab') ON CONFLICT DO NOTHING;
INSERT INTO periode (id, libelle, annee_scolaire_id, date_debut, date_fin, date_limite_saisie_notes, periode_finale, etablissement_id) VALUES
    ('cccc0000-0000-0000-0000-0000000d0001', '1er trimestre', 'cccc0000-0000-0000-0000-0000000a0001', '2026-10-01', '2026-10-31', '2030-12-31', FALSE, 'cccc0000-0000-0000-0000-00000000e7ab'),
    ('cccc0000-0000-0000-0000-0000000d0002', '2e trimestre', 'cccc0000-0000-0000-0000-0000000a0001', '2026-11-01', '2026-11-30', '2030-12-31', FALSE, 'cccc0000-0000-0000-0000-00000000e7ab'),
    ('cccc0000-0000-0000-0000-0000000d0003', '3e trimestre', 'cccc0000-0000-0000-0000-0000000a0001', '2026-12-01', '2026-12-20', '2030-12-31', TRUE, 'cccc0000-0000-0000-0000-00000000e7ab') ON CONFLICT DO NOTHING;
