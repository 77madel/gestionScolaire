-- Écran plateforme SUPER_ADMIN : "Supprimer un établissement" doit réellement supprimer toutes
-- ses données (annoncé comme tel à l'écran), pas échouer avec une violation de clé étrangère dès
-- que l'établissement a le moindre compte/donnée - ce qui est systématiquement le cas, puisque
-- creer-avec-admin crée toujours au moins un compte administrateur. Chaque table métier a déjà sa
-- propre colonne etablissement_id (V32) : passer chacune de ces 38 contraintes en ON DELETE
-- CASCADE suffit à supprimer intégralement un établissement en une seule opération.

ALTER TABLE utilisateur DROP CONSTRAINT fk_utilisateur_etablissement;
ALTER TABLE utilisateur ADD CONSTRAINT fk_utilisateur_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE enseignant DROP CONSTRAINT fk_enseignant_etablissement;
ALTER TABLE enseignant ADD CONSTRAINT fk_enseignant_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE annee_scolaire DROP CONSTRAINT fk_annee_scolaire_etablissement;
ALTER TABLE annee_scolaire ADD CONSTRAINT fk_annee_scolaire_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE periode DROP CONSTRAINT fk_periode_etablissement;
ALTER TABLE periode ADD CONSTRAINT fk_periode_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE niveau DROP CONSTRAINT fk_niveau_etablissement;
ALTER TABLE niveau ADD CONSTRAINT fk_niveau_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE filiere DROP CONSTRAINT fk_filiere_etablissement;
ALTER TABLE filiere ADD CONSTRAINT fk_filiere_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE matiere DROP CONSTRAINT fk_matiere_etablissement;
ALTER TABLE matiere ADD CONSTRAINT fk_matiere_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE matiere_niveau DROP CONSTRAINT fk_matiere_niveau_etablissement;
ALTER TABLE matiere_niveau ADD CONSTRAINT fk_matiere_niveau_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE salle DROP CONSTRAINT fk_salle_etablissement;
ALTER TABLE salle ADD CONSTRAINT fk_salle_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE classe DROP CONSTRAINT fk_classe_etablissement;
ALTER TABLE classe ADD CONSTRAINT fk_classe_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE affectation_enseignant DROP CONSTRAINT fk_affectation_enseignant_etablissement;
ALTER TABLE affectation_enseignant ADD CONSTRAINT fk_affectation_enseignant_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE creneau_edt DROP CONSTRAINT fk_creneau_edt_etablissement;
ALTER TABLE creneau_edt ADD CONSTRAINT fk_creneau_edt_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE parametrage_evaluation DROP CONSTRAINT fk_parametrage_evaluation_etablissement;
ALTER TABLE parametrage_evaluation ADD CONSTRAINT fk_parametrage_evaluation_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE eleve DROP CONSTRAINT fk_eleve_etablissement;
ALTER TABLE eleve ADD CONSTRAINT fk_eleve_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE tuteur DROP CONSTRAINT fk_tuteur_etablissement;
ALTER TABLE tuteur ADD CONSTRAINT fk_tuteur_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE inscription DROP CONSTRAINT fk_inscription_etablissement;
ALTER TABLE inscription ADD CONSTRAINT fk_inscription_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE decision_fin_annee DROP CONSTRAINT fk_decision_fin_annee_etablissement;
ALTER TABLE decision_fin_annee ADD CONSTRAINT fk_decision_fin_annee_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE sortie_eleve DROP CONSTRAINT fk_sortie_eleve_etablissement;
ALTER TABLE sortie_eleve ADD CONSTRAINT fk_sortie_eleve_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE paiement_scolarite DROP CONSTRAINT fk_paiement_scolarite_etablissement;
ALTER TABLE paiement_scolarite ADD CONSTRAINT fk_paiement_scolarite_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE carte_eleve DROP CONSTRAINT fk_carte_eleve_etablissement;
ALTER TABLE carte_eleve ADD CONSTRAINT fk_carte_eleve_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE piece_justificative DROP CONSTRAINT fk_piece_justificative_etablissement;
ALTER TABLE piece_justificative ADD CONSTRAINT fk_piece_justificative_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE absence DROP CONSTRAINT fk_absence_etablissement;
ALTER TABLE absence ADD CONSTRAINT fk_absence_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE lettre_avertissement DROP CONSTRAINT fk_lettre_avertissement_etablissement;
ALTER TABLE lettre_avertissement ADD CONSTRAINT fk_lettre_avertissement_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE incident_discipline DROP CONSTRAINT fk_incident_discipline_etablissement;
ALTER TABLE incident_discipline ADD CONSTRAINT fk_incident_discipline_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE evaluation DROP CONSTRAINT fk_evaluation_etablissement;
ALTER TABLE evaluation ADD CONSTRAINT fk_evaluation_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE note DROP CONSTRAINT fk_note_etablissement;
ALTER TABLE note ADD CONSTRAINT fk_note_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE bulletin DROP CONSTRAINT fk_bulletin_etablissement;
ALTER TABLE bulletin ADD CONSTRAINT fk_bulletin_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE bulletin_matiere DROP CONSTRAINT fk_bulletin_matiere_etablissement;
ALTER TABLE bulletin_matiere ADD CONSTRAINT fk_bulletin_matiere_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE cours DROP CONSTRAINT fk_cours_etablissement;
ALTER TABLE cours ADD CONSTRAINT fk_cours_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE chapitre DROP CONSTRAINT fk_chapitre_etablissement;
ALTER TABLE chapitre ADD CONSTRAINT fk_chapitre_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE support DROP CONSTRAINT fk_support_etablissement;
ALTER TABLE support ADD CONSTRAINT fk_support_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE devoir DROP CONSTRAINT fk_devoir_etablissement;
ALTER TABLE devoir ADD CONSTRAINT fk_devoir_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE devoir_soumission DROP CONSTRAINT fk_devoir_soumission_etablissement;
ALTER TABLE devoir_soumission ADD CONSTRAINT fk_devoir_soumission_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE notification DROP CONSTRAINT fk_notification_etablissement;
ALTER TABLE notification ADD CONSTRAINT fk_notification_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE notification_interne DROP CONSTRAINT fk_notification_interne_etablissement;
ALTER TABLE notification_interne ADD CONSTRAINT fk_notification_interne_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE annonce DROP CONSTRAINT fk_annonce_etablissement;
ALTER TABLE annonce ADD CONSTRAINT fk_annonce_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE journal_audit DROP CONSTRAINT fk_journal_audit_etablissement;
ALTER TABLE journal_audit ADD CONSTRAINT fk_journal_audit_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

ALTER TABLE refresh_token DROP CONSTRAINT fk_refresh_token_etablissement;
ALTER TABLE refresh_token ADD CONSTRAINT fk_refresh_token_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE;

-- L'établissement lui-même référence son année scolaire active (annee_scolaire_active_id) : la
-- supprimer en même temps que ses années scolaires (cascade ci-dessus) ne pose pas de problème,
-- la ligne établissement qui porte cette référence est elle-même en cours de suppression.
