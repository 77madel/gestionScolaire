-- Multi-établissement (partage d'une seule base, colonne de partition) : toute table métier
-- reçoit une colonne etablissement_id, rattachant chaque ligne à l'établissement auquel elle
-- appartient. Les lignes existantes sont toutes rattachées à l'unique établissement actuel
-- (il n'y en a qu'un à ce jour). L'isolation entre établissements est appliquée côté
-- application (TenantContext + SecurityService), pas par un mécanisme Hibernate automatique -
-- cf. docs/MULTI_ETABLISSEMENT.md. Cette migration est purement additive : elle ne modifie ni ne
-- supprime aucune donnée existante.

-- 1. Utilisateurs et personnel
ALTER TABLE utilisateur ADD COLUMN etablissement_id UUID;
UPDATE utilisateur SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE utilisateur ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE utilisateur ADD CONSTRAINT fk_utilisateur_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

ALTER TABLE enseignant ADD COLUMN etablissement_id UUID;
UPDATE enseignant SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE enseignant ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE enseignant ADD CONSTRAINT fk_enseignant_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);
ALTER TABLE enseignant DROP CONSTRAINT uq_enseignant_matricule;
ALTER TABLE enseignant ADD CONSTRAINT uq_enseignant_matricule UNIQUE (matricule_enseignant, etablissement_id);

-- 2. Scolarité et organisation pédagogique
ALTER TABLE annee_scolaire ADD COLUMN etablissement_id UUID;
UPDATE annee_scolaire SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE annee_scolaire ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE annee_scolaire ADD CONSTRAINT fk_annee_scolaire_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);
ALTER TABLE annee_scolaire DROP CONSTRAINT uq_annee_scolaire_libelle;
ALTER TABLE annee_scolaire ADD CONSTRAINT uq_annee_scolaire_libelle UNIQUE (libelle, etablissement_id);

ALTER TABLE periode ADD COLUMN etablissement_id UUID;
UPDATE periode SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE periode ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE periode ADD CONSTRAINT fk_periode_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

ALTER TABLE niveau ADD COLUMN etablissement_id UUID;
UPDATE niveau SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE niveau ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE niveau ADD CONSTRAINT fk_niveau_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);
ALTER TABLE niveau DROP CONSTRAINT uq_niveau_libelle;
ALTER TABLE niveau ADD CONSTRAINT uq_niveau_libelle UNIQUE (libelle, etablissement_id);

ALTER TABLE filiere ADD COLUMN etablissement_id UUID;
UPDATE filiere SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE filiere ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE filiere ADD CONSTRAINT fk_filiere_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);
ALTER TABLE filiere DROP CONSTRAINT uq_filiere_code;
ALTER TABLE filiere ADD CONSTRAINT uq_filiere_code UNIQUE (code, etablissement_id);

ALTER TABLE matiere ADD COLUMN etablissement_id UUID;
UPDATE matiere SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE matiere ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE matiere ADD CONSTRAINT fk_matiere_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);
ALTER TABLE matiere DROP CONSTRAINT uq_matiere_code;
ALTER TABLE matiere ADD CONSTRAINT uq_matiere_code UNIQUE (code, etablissement_id);

ALTER TABLE matiere_niveau ADD COLUMN etablissement_id UUID;
UPDATE matiere_niveau SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE matiere_niveau ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE matiere_niveau ADD CONSTRAINT fk_matiere_niveau_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

ALTER TABLE salle ADD COLUMN etablissement_id UUID;
UPDATE salle SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE salle ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE salle ADD CONSTRAINT fk_salle_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);
ALTER TABLE salle DROP CONSTRAINT uq_salle_nom;
ALTER TABLE salle ADD CONSTRAINT uq_salle_nom UNIQUE (nom, etablissement_id);

ALTER TABLE classe ADD COLUMN etablissement_id UUID;
UPDATE classe SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE classe ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE classe ADD CONSTRAINT fk_classe_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

ALTER TABLE affectation_enseignant ADD COLUMN etablissement_id UUID;
UPDATE affectation_enseignant SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE affectation_enseignant ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE affectation_enseignant ADD CONSTRAINT fk_affectation_enseignant_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

ALTER TABLE creneau_edt ADD COLUMN etablissement_id UUID;
UPDATE creneau_edt SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE creneau_edt ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE creneau_edt ADD CONSTRAINT fk_creneau_edt_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

ALTER TABLE parametrage_evaluation ADD COLUMN etablissement_id UUID;
UPDATE parametrage_evaluation SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE parametrage_evaluation ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE parametrage_evaluation ADD CONSTRAINT fk_parametrage_evaluation_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

-- 3. Élèves, tuteurs et vie scolaire
ALTER TABLE eleve ADD COLUMN etablissement_id UUID;
UPDATE eleve SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE eleve ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE eleve ADD CONSTRAINT fk_eleve_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);
ALTER TABLE eleve DROP CONSTRAINT uq_eleve_matricule;
ALTER TABLE eleve ADD CONSTRAINT uq_eleve_matricule UNIQUE (matricule, etablissement_id);

ALTER TABLE tuteur ADD COLUMN etablissement_id UUID;
UPDATE tuteur SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE tuteur ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE tuteur ADD CONSTRAINT fk_tuteur_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

ALTER TABLE inscription ADD COLUMN etablissement_id UUID;
UPDATE inscription SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE inscription ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE inscription ADD CONSTRAINT fk_inscription_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

ALTER TABLE decision_fin_annee ADD COLUMN etablissement_id UUID;
UPDATE decision_fin_annee SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE decision_fin_annee ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE decision_fin_annee ADD CONSTRAINT fk_decision_fin_annee_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

ALTER TABLE sortie_eleve ADD COLUMN etablissement_id UUID;
UPDATE sortie_eleve SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE sortie_eleve ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE sortie_eleve ADD CONSTRAINT fk_sortie_eleve_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

ALTER TABLE paiement_scolarite ADD COLUMN etablissement_id UUID;
UPDATE paiement_scolarite SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE paiement_scolarite ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE paiement_scolarite ADD CONSTRAINT fk_paiement_scolarite_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);
ALTER TABLE paiement_scolarite DROP CONSTRAINT uq_paiement_numero_recu;
ALTER TABLE paiement_scolarite ADD CONSTRAINT uq_paiement_numero_recu UNIQUE (numero_recu, etablissement_id);

ALTER TABLE carte_eleve ADD COLUMN etablissement_id UUID;
UPDATE carte_eleve SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE carte_eleve ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE carte_eleve ADD CONSTRAINT fk_carte_eleve_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

ALTER TABLE piece_justificative ADD COLUMN etablissement_id UUID;
UPDATE piece_justificative SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE piece_justificative ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE piece_justificative ADD CONSTRAINT fk_piece_justificative_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

ALTER TABLE absence ADD COLUMN etablissement_id UUID;
UPDATE absence SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE absence ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE absence ADD CONSTRAINT fk_absence_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

ALTER TABLE lettre_avertissement ADD COLUMN etablissement_id UUID;
UPDATE lettre_avertissement SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE lettre_avertissement ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE lettre_avertissement ADD CONSTRAINT fk_lettre_avertissement_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

ALTER TABLE incident_discipline ADD COLUMN etablissement_id UUID;
UPDATE incident_discipline SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE incident_discipline ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE incident_discipline ADD CONSTRAINT fk_incident_discipline_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

-- 4. Évaluations et bulletins
ALTER TABLE evaluation ADD COLUMN etablissement_id UUID;
UPDATE evaluation SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE evaluation ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE evaluation ADD CONSTRAINT fk_evaluation_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

ALTER TABLE note ADD COLUMN etablissement_id UUID;
UPDATE note SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE note ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE note ADD CONSTRAINT fk_note_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

ALTER TABLE bulletin ADD COLUMN etablissement_id UUID;
UPDATE bulletin SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE bulletin ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE bulletin ADD CONSTRAINT fk_bulletin_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

ALTER TABLE bulletin_matiere ADD COLUMN etablissement_id UUID;
UPDATE bulletin_matiere SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE bulletin_matiere ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE bulletin_matiere ADD CONSTRAINT fk_bulletin_matiere_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

-- 5. Cours en ligne (chapitres, supports, devoirs)
ALTER TABLE cours ADD COLUMN etablissement_id UUID;
UPDATE cours SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE cours ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE cours ADD CONSTRAINT fk_cours_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

ALTER TABLE chapitre ADD COLUMN etablissement_id UUID;
UPDATE chapitre SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE chapitre ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE chapitre ADD CONSTRAINT fk_chapitre_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

ALTER TABLE support ADD COLUMN etablissement_id UUID;
UPDATE support SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE support ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE support ADD CONSTRAINT fk_support_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

ALTER TABLE devoir ADD COLUMN etablissement_id UUID;
UPDATE devoir SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE devoir ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE devoir ADD CONSTRAINT fk_devoir_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

ALTER TABLE devoir_soumission ADD COLUMN etablissement_id UUID;
UPDATE devoir_soumission SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE devoir_soumission ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE devoir_soumission ADD CONSTRAINT fk_devoir_soumission_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

-- 6. Communication, notifications, divers
ALTER TABLE notification ADD COLUMN etablissement_id UUID;
UPDATE notification SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE notification ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE notification ADD CONSTRAINT fk_notification_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

ALTER TABLE notification_interne ADD COLUMN etablissement_id UUID;
UPDATE notification_interne SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE notification_interne ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE notification_interne ADD CONSTRAINT fk_notification_interne_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

ALTER TABLE annonce ADD COLUMN etablissement_id UUID;
UPDATE annonce SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE annonce ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE annonce ADD CONSTRAINT fk_annonce_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

ALTER TABLE journal_audit ADD COLUMN etablissement_id UUID;
UPDATE journal_audit SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE journal_audit ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE journal_audit ADD CONSTRAINT fk_journal_audit_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);

ALTER TABLE refresh_token ADD COLUMN etablissement_id UUID;
UPDATE refresh_token SET etablissement_id = (SELECT id FROM etablissement LIMIT 1);
ALTER TABLE refresh_token ALTER COLUMN etablissement_id SET NOT NULL;
ALTER TABLE refresh_token ADD CONSTRAINT fk_refresh_token_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id);
