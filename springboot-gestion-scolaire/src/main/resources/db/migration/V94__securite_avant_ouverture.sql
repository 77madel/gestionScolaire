-- Sécurité avant l'ouverture (ENF-SEC-05, ENF-SEC-07).

-- Clé qui signe les connexions, tirée au hasard au premier démarrage quand JWT_SECRET n'est pas réglé. Une seule ligne.
CREATE TABLE cle_application (
    id     INTEGER NOT NULL DEFAULT 1,
    valeur VARCHAR(100) NOT NULL,
    CONSTRAINT pk_cle_application PRIMARY KEY (id),
    CONSTRAINT ck_cle_application_unique CHECK (id = 1)
);

-- L'ancienne clé par défaut était dans le code : ce qu'elle protégeait est à refaire. Chacun reliera son téléphone à sa prochaine connexion.
DELETE FROM univ_double_authentification;

-- La base ne garde plus que l'empreinte des jetons : une copie volée n'ouvre aucun compte. Les sessions en cours restent valables.
UPDATE refresh_token SET token = encode(sha256(convert_to(token, 'UTF8')), 'hex');
UPDATE token_reinitialisation_mot_de_passe SET token = encode(sha256(convert_to(token, 'UTF8')), 'hex');

-- Recherches les plus fréquentes, sans relire toute la table (ENF-PER-01).
CREATE INDEX idx_utilisateur_etablissement_role ON utilisateur (etablissement_id, role);
CREATE INDEX idx_eleve_etablissement ON eleve (etablissement_id);
CREATE INDEX idx_univ_ec_etablissement_code ON univ_ec (etablissement_id, upper(code));
CREATE INDEX idx_note_eleve ON note (eleve_id);
CREATE INDEX idx_bulletin_eleve ON bulletin (eleve_id);
CREATE INDEX idx_bulletin_matiere_bulletin ON bulletin_matiere (bulletin_id);
CREATE INDEX idx_inscription_classe ON inscription (classe_id);
CREATE INDEX idx_evaluation_classe ON evaluation (classe_id);
CREATE INDEX idx_paiement_scolarite_eleve ON paiement_scolarite (eleve_id);
CREATE INDEX idx_tuteur_eleve ON tuteur (eleve_id);
CREATE INDEX idx_tuteur_utilisateur ON tuteur (utilisateur_id);
CREATE INDEX idx_affectation_enseignant_enseignant ON affectation_enseignant (enseignant_id);
CREATE INDEX idx_affectation_enseignant_classe ON affectation_enseignant (classe_id);
CREATE INDEX idx_carte_eleve_eleve ON carte_eleve (eleve_id);
CREATE INDEX idx_decision_fin_annee_eleve ON decision_fin_annee (eleve_id);
