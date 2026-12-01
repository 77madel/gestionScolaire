-- ============================================================================
-- V2__seed_data.sql
-- Jeu de données de test - couvre les 26 tables pour tester tous les CRUD
-- via Swagger sans avoir à tout recréer manuellement à la main.
-- Les identifiants sont des UUID fixes et lisibles (préfixe par domaine)
-- pour pouvoir les réutiliser facilement dans Swagger/Postman.
-- ============================================================================

INSERT INTO annee_scolaire (id, libelle, date_debut, date_fin, statut) VALUES
    ('a0000000-0000-0000-0000-000000000001', '2025-2026', '2025-09-01', '2026-06-30', 'ACTIVE');

INSERT INTO niveau (id, libelle, ordre, cycle) VALUES
    ('10000000-0000-0000-0000-000000000001', 'Premiere annee', 1, 'Superieur'),
    ('10000000-0000-0000-0000-000000000002', 'Deuxieme annee', 2, 'Superieur');

INSERT INTO matiere (id, libelle, code) VALUES
    ('20000000-0000-0000-0000-000000000001', 'Mathematiques', 'MATH'),
    ('20000000-0000-0000-0000-000000000002', 'Francais', 'FR'),
    ('20000000-0000-0000-0000-000000000003', 'Informatique', 'INFO');

INSERT INTO salle (id, nom, capacite, type_equipement) VALUES
    ('5a11e000-0000-0000-0000-000000000001', 'Salle A1', 40, 'Standard'),
    ('5a11e000-0000-0000-0000-000000000002', 'Labo Info', 25, 'Informatique');

INSERT INTO utilisateur (id, nom, prenom, login, mot_de_passe_hash, email, telephone, role, statut_actif, date_creation) VALUES
    ('00000000-0000-0000-0000-000000000001', 'Traore', 'Fatou', 'admin', '$2b$10$QByaXiYKMFODmuYRgEP4x.jL.DsDKuG1ov7kWvzOQBnPh6wh4rWhC', 'admin@ecole.test', '0100000001', 'ADMINISTRATEUR', TRUE, now()),
    ('00000000-0000-0000-0000-000000000002', 'Diallo', 'Awa', 'secretariat', '$2b$10$QByaXiYKMFODmuYRgEP4x.jL.DsDKuG1ov7kWvzOQBnPh6wh4rWhC', 'secretariat@ecole.test', '0100000002', 'SECRETARIAT', TRUE, now()),
    ('00000000-0000-0000-0000-000000000003', 'Kone', 'Moussa', 'm.kone', '$2b$10$QByaXiYKMFODmuYRgEP4x.jL.DsDKuG1ov7kWvzOQBnPh6wh4rWhC', 'm.kone@ecole.test', '0100000003', 'ENSEIGNANT', TRUE, now()),
    ('00000000-0000-0000-0000-000000000004', 'Sow', 'Ibrahim', 'ibrahim.sow', '$2b$10$QByaXiYKMFODmuYRgEP4x.jL.DsDKuG1ov7kWvzOQBnPh6wh4rWhC', 'ibrahim.sow@ecole.test', '0100000004', 'ELEVE', TRUE, now()),
    ('00000000-0000-0000-0000-000000000005', 'Camara', 'Aicha', 'a.camara', '$2b$10$QByaXiYKMFODmuYRgEP4x.jL.DsDKuG1ov7kWvzOQBnPh6wh4rWhC', 'a.camara@ecole.test', '0100000005', 'PARENT', TRUE, now());

INSERT INTO enseignant (id, utilisateur_id, matricule_enseignant, nom, prenom, specialite, telephone, email, date_embauche, statut) VALUES
    ('e0000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000003', 'ENS-2026-001', 'Kone', 'Moussa', 'Mathematiques', '0100000003', 'm.kone@ecole.test', '2020-09-01', 'ACTIF');

INSERT INTO eleve (id, matricule, nom, prenom, date_naissance, lieu_naissance, sexe, photo, adresse, statut_scolarite, statut_dossier, date_inscription_initiale, utilisateur_id) VALUES
    ('e1ec0000-0000-0000-0000-000000000001', '2026-00001', 'Sow', 'Ibrahim', '2006-04-12', 'Bamako', 'M', NULL, 'Bamako, Mali', 'ACTIF', 'VALIDE', '2026-08-20', '00000000-0000-0000-0000-000000000004');

INSERT INTO etablissement (id, nom, logo, adresse, telephone, email, cachet, annee_scolaire_active_id) VALUES
    ('e7ab0000-0000-0000-0000-000000000001', 'INTEC SUP', NULL, 'Bamako, Mali', '0100000000', 'contact@intecsup.test', NULL, 'a0000000-0000-0000-0000-000000000001');

INSERT INTO tuteur (id, eleve_id, nom, prenom, lien_parente, telephone, email, adresse, tuteur_principal) VALUES
    ('7070e000-0000-0000-0000-000000000001', 'e1ec0000-0000-0000-0000-000000000001', 'Camara', 'Aicha', 'Mere', '0100000005', 'a.camara@ecole.test', 'Bamako, Mali', TRUE);

INSERT INTO classe (id, niveau_id, annee_scolaire_id, nom, effectif_max, professeur_principal_id) VALUES
    ('c1a55e00-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-000000000001', 'L1-A', 40, 'e0000000-0000-0000-0000-000000000001');

INSERT INTO matiere_niveau (id, matiere_id, niveau_id, coefficient, volume_horaire_hebdo) VALUES
    ('7010e000-0000-0000-0000-000000000001', '20000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001', 4.0, 6.0),
    ('7010e000-0000-0000-0000-000000000002', '20000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000001', 3.0, 4.0),
    ('7010e000-0000-0000-0000-000000000003', '20000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-000000000001', 3.0, 5.0);

INSERT INTO affectation_enseignant (id, enseignant_id, classe_id, matiere_id, annee_scolaire_id, volume_horaire) VALUES
    ('a44ec000-0000-0000-0000-000000000001', 'e0000000-0000-0000-0000-000000000001', 'c1a55e00-0000-0000-0000-000000000001', '20000000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-000000000001', 6.0);

INSERT INTO creneau_edt (id, classe_id, matiere_id, enseignant_id, salle_id, annee_scolaire_id, jour_semaine, heure_debut, heure_fin) VALUES
    ('c8e5e000-0000-0000-0000-000000000001', 'c1a55e00-0000-0000-0000-000000000001', '20000000-0000-0000-0000-000000000001', 'e0000000-0000-0000-0000-000000000001', '5a11e000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-000000000001', 'LUNDI', '08:00', '10:00'),
    ('c8e5e000-0000-0000-0000-000000000002', 'c1a55e00-0000-0000-0000-000000000001', '20000000-0000-0000-0000-000000000003', 'e0000000-0000-0000-0000-000000000001', '5a11e000-0000-0000-0000-000000000002', 'a0000000-0000-0000-0000-000000000001', 'MARDI', '10:00', '12:00');

INSERT INTO inscription (id, eleve_id, classe_id, annee_scolaire_id, type, date_inscription, statut, pieces_justificatives, frais_payes) VALUES
    ('15c00000-0000-0000-0000-000000000001', 'e1ec0000-0000-0000-0000-000000000001', 'c1a55e00-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-000000000001', 'NOUVELLE', '2026-08-20', 'VALIDE', NULL, TRUE);

INSERT INTO decision_fin_annee (id, eleve_id, annee_scolaire_id, type_decision, niveau_propose_id, niveau_valide_id, date_proposition, date_validation, valide_par_utilisateur_id, statut) VALUES
    ('d3c15100-0000-0000-0000-000000000001', 'e1ec0000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-000000000001', 'PASSAGE', '10000000-0000-0000-0000-000000000002', NULL, '2026-06-15', NULL, NULL, 'EN_ATTENTE');

INSERT INTO paiement_scolarite (id, eleve_id, annee_scolaire_id, type, montant, date_paiement, statut, numero_recu) VALUES
    ('9a1e0000-0000-0000-0000-000000000001', 'e1ec0000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-000000000001', 'FRAIS_INSCRIPTION', 50000.00, '2026-08-20', 'PAYE', 'RECU-2026-0001');

INSERT INTO carte_eleve (id, eleve_id, annee_scolaire_id, numero_version, qr_code_valeur, date_edition, date_validite, fichier_pdf, statut) VALUES
    ('ca27e000-0000-0000-0000-000000000001', 'e1ec0000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-000000000001', 1, '2026-00001', '2026-08-21', '2026-06-30', NULL, 'ACTIVE');

INSERT INTO absence (id, eleve_id, creneau_id, date, type, statut_justification, motif, document_justificatif, saisi_par_utilisateur_id, date_saisie) VALUES
    ('ab5e0000-0000-0000-0000-000000000001', 'e1ec0000-0000-0000-0000-000000000001', 'c8e5e000-0000-0000-0000-000000000001', '2026-09-08', 'ABSENCE', 'NON_JUSTIFIE', NULL, NULL, '00000000-0000-0000-0000-000000000002', now()),
    ('ab5e0000-0000-0000-0000-000000000002', 'e1ec0000-0000-0000-0000-000000000001', 'c8e5e000-0000-0000-0000-000000000002', '2026-09-09', 'RETARD', 'JUSTIFIE', 'Retard de bus', NULL, '00000000-0000-0000-0000-000000000002', now());

INSERT INTO periode (id, libelle, annee_scolaire_id, date_debut, date_fin, date_limite_saisie_notes) VALUES
    ('9e1100de-0000-0000-0000-000000000001', 'Trimestre 1', 'a0000000-0000-0000-0000-000000000001', '2025-09-01', '2025-12-15', '2025-12-20');

INSERT INTO evaluation (id, matiere_id, classe_id, enseignant_id, periode_id, type_evaluation, date, bareme) VALUES
    ('eba10000-0000-0000-0000-000000000001', '20000000-0000-0000-0000-000000000001', 'c1a55e00-0000-0000-0000-000000000001', 'e0000000-0000-0000-0000-000000000001', '9e1100de-0000-0000-0000-000000000001', 'DEVOIR', '2025-10-10', 20.00),
    ('eba10000-0000-0000-0000-000000000002', '20000000-0000-0000-0000-000000000001', 'c1a55e00-0000-0000-0000-000000000001', 'e0000000-0000-0000-0000-000000000001', '9e1100de-0000-0000-0000-000000000001', 'COMPOSITION', '2025-12-05', 20.00);

INSERT INTO note (id, evaluation_id, eleve_id, valeur, saisi_par_utilisateur_id, date_saisie) VALUES
    ('907e0000-0000-0000-0000-000000000001', 'eba10000-0000-0000-0000-000000000001', 'e1ec0000-0000-0000-0000-000000000001', 14.50, '00000000-0000-0000-0000-000000000003', now()),
    ('907e0000-0000-0000-0000-000000000002', 'eba10000-0000-0000-0000-000000000002', 'e1ec0000-0000-0000-0000-000000000001', 16.00, '00000000-0000-0000-0000-000000000003', now());

INSERT INTO bulletin (id, eleve_id, classe_id, periode_id, moyenne_generale, rang, taux_assiduite, appreciation_generale, decision_conseil, statut, version, date_generation, fichier_pdf) VALUES
    ('b011e000-0000-0000-0000-000000000001', 'e1ec0000-0000-0000-0000-000000000001', 'c1a55e00-0000-0000-0000-000000000001', '9e1100de-0000-0000-0000-000000000001', 15.50, 1, 90.00, 'Bon trimestre, poursuivre les efforts.', 'Encouragements', 'BROUILLON', 1, now(), NULL);

INSERT INTO bulletin_matiere (id, bulletin_id, matiere_id, moyenne_matiere, coefficient, appreciation_matiere) VALUES
    ('b011ec00-0000-0000-0000-000000000001', 'b011e000-0000-0000-0000-000000000001', '20000000-0000-0000-0000-000000000001', 15.50, 4.0, 'Bon niveau en mathematiques.');

INSERT INTO notification (id, destinataire_utilisateur_id, type, canal, contenu, date_envoi, statut_remise) VALUES
    ('a0710000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000005', 'ABSENCE', 'SMS', 'Votre enfant Ibrahim Sow etait absent le 08/09/2026.', now(), 'ENVOYE');

INSERT INTO journal_audit (id, utilisateur_id, action, entite_concernee, id_entite, ancienne_valeur, nouvelle_valeur, date_action) VALUES
    ('a0d17000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000002', 'Modification', 'Inscription', '15c00000-0000-0000-0000-000000000001', 'EN_ATTENTE', 'VALIDE', now());
