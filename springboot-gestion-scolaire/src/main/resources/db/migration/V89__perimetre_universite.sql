-- Espace université : compte limité à des facultés, des départements ou des formations (EF-SEC-05).

-- Aucune ligne : le compte voit toute l'université. Une unité ou une formation qui limite un compte ne se supprime
-- pas : sinon, le compte retrouverait toute l'université.
CREATE TABLE univ_limite_compte (
    id               UUID NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL,
    utilisateur_id   UUID NOT NULL,
    unite_id         UUID,
    formation_id     UUID,
    CONSTRAINT pk_univ_limite_compte PRIMARY KEY (id),
    CONSTRAINT ck_univ_limite_compte_cible CHECK ((unite_id IS NULL) <> (formation_id IS NULL)),
    CONSTRAINT uq_univ_limite_compte UNIQUE NULLS NOT DISTINCT (utilisateur_id, unite_id, formation_id),
    CONSTRAINT fk_univ_limite_compte_utilisateur FOREIGN KEY (utilisateur_id) REFERENCES utilisateur (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_limite_compte_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_limite_compte_unite FOREIGN KEY (unite_id) REFERENCES univ_unite (id),
    CONSTRAINT fk_univ_limite_compte_formation FOREIGN KEY (formation_id) REFERENCES univ_formation (id)
);
CREATE INDEX idx_univ_limite_compte_etablissement ON univ_limite_compte (etablissement_id);

-- La ou les formations dont dépend chaque enregistrement, d'après son identifiant : un compte limité n'ouvre que ceux
-- des siennes. Un enregistrement absent d'ici ne dépend d'aucune formation (salle, enseignant, année...).
CREATE VIEW univ_localisation AS
WITH par_inscription AS NOT MATERIALIZED (SELECT id AS inscription_id, eleve_id, formation_id FROM univ_inscription),
     par_ec AS NOT MATERIALIZED (SELECT c.id AS ec_id, c.code, c.etablissement_id, m.formation_id FROM univ_ec c JOIN univ_maquette m ON m.id = c.maquette_id)
          SELECT id, id AS formation_id FROM univ_formation
UNION ALL SELECT id, formation_id FROM univ_maquette
UNION ALL SELECT u.id, m.formation_id FROM univ_ue u JOIN univ_maquette m ON m.id = u.maquette_id
UNION ALL SELECT ec_id, formation_id FROM par_ec
UNION ALL SELECT id, formation_id FROM univ_periode WHERE formation_id IS NOT NULL
UNION ALL SELECT id, formation_id FROM univ_tarif
UNION ALL SELECT id, formation_id FROM univ_campagne
UNION ALL SELECT p.id, c.formation_id FROM univ_campagne_piece p JOIN univ_campagne c ON c.id = p.campagne_id
UNION ALL SELECT x.id, c.formation_id FROM univ_candidature x JOIN univ_campagne c ON c.id = x.campagne_id
UNION ALL SELECT p.id, c.formation_id FROM univ_candidature_piece p JOIN univ_candidature x ON x.id = p.candidature_id JOIN univ_campagne c ON c.id = x.campagne_id
UNION ALL SELECT inscription_id, formation_id FROM par_inscription
UNION ALL SELECT eleve_id, formation_id FROM par_inscription
UNION ALL SELECT t.id, i.formation_id FROM tuteur t JOIN par_inscription i ON i.eleve_id = t.eleve_id
UNION ALL SELECT x.id, i.formation_id FROM univ_inscription_ue x JOIN par_inscription i ON i.inscription_id = x.inscription_id
UNION ALL SELECT x.id, i.formation_id FROM univ_carte x JOIN par_inscription i ON i.inscription_id = x.inscription_id
UNION ALL SELECT x.id, i.formation_id FROM univ_echeance x JOIN par_inscription i ON i.inscription_id = x.inscription_id
UNION ALL SELECT x.id, i.formation_id FROM univ_versement x JOIN par_inscription i ON i.inscription_id = x.inscription_id
UNION ALL SELECT x.id, i.formation_id FROM univ_remise x JOIN par_inscription i ON i.inscription_id = x.inscription_id
UNION ALL SELECT x.id, i.formation_id FROM univ_relance x JOIN par_inscription i ON i.inscription_id = x.inscription_id
UNION ALL SELECT x.id, i.formation_id FROM univ_releve x JOIN par_inscription i ON i.inscription_id = x.inscription_id
UNION ALL SELECT x.id, i.formation_id FROM univ_depart x JOIN par_inscription i ON i.eleve_id = x.eleve_id
UNION ALL SELECT x.id, i.formation_id FROM univ_justificatif x JOIN par_inscription i ON i.eleve_id = x.eleve_id
UNION ALL SELECT id, formation_id FROM univ_reinscription
UNION ALL SELECT id, formation_id FROM univ_document_officiel
UNION ALL SELECT id, formation_id FROM univ_quitus
UNION ALL SELECT id, formation_id FROM univ_semestre_reconnu
UNION ALL SELECT x.id, coalesce(x.formation_id, i.formation_id) FROM univ_demande x LEFT JOIN par_inscription i ON i.eleve_id = x.eleve_id
UNION ALL SELECT a.id, coalesce(x.formation_id, i.formation_id) FROM univ_demande_avis a JOIN univ_demande x ON x.id = a.demande_id LEFT JOIN par_inscription i ON i.eleve_id = x.eleve_id
UNION ALL SELECT id, formation_id FROM univ_groupe
UNION ALL SELECT x.id, g.formation_id FROM univ_groupe_membre x JOIN univ_groupe g ON g.id = x.groupe_id
UNION ALL SELECT x.id, g.formation_id FROM univ_affectation x JOIN univ_groupe g ON g.id = x.groupe_id
UNION ALL SELECT s.seance_id, g.formation_id FROM univ_seance_groupe s JOIN univ_groupe g ON g.id = s.groupe_id
UNION ALL SELECT s.id, g.formation_id FROM univ_seance_groupe s JOIN univ_groupe g ON g.id = s.groupe_id
UNION ALL SELECT x.id, i.formation_id FROM univ_presence x JOIN par_inscription i ON i.inscription_id = x.inscription_id
UNION ALL SELECT x.id, e.formation_id FROM univ_support x JOIN par_ec e ON e.code = x.ec_code AND e.etablissement_id = x.etablissement_id
UNION ALL SELECT x.id, e.formation_id FROM univ_cahier_texte x JOIN par_ec e ON e.code = x.ec_code AND e.etablissement_id = x.etablissement_id
UNION ALL SELECT x.id, e.formation_id FROM univ_devoir x JOIN par_ec e ON e.code = x.ec_code AND e.etablissement_id = x.etablissement_id
UNION ALL SELECT x.id, e.formation_id FROM univ_controle_notes x JOIN par_ec e ON e.code = x.ec_code AND e.etablissement_id = x.etablissement_id
UNION ALL SELECT x.id, i.formation_id FROM univ_devoir_depot x JOIN par_inscription i ON i.inscription_id = x.inscription_id
UNION ALL SELECT x.id, e.formation_id FROM univ_evaluation x JOIN par_ec e ON e.ec_id = x.ec_id
UNION ALL SELECT x.id, i.formation_id FROM univ_note x JOIN par_inscription i ON i.inscription_id = x.inscription_id
UNION ALL SELECT x.id, i.formation_id FROM univ_correction_note x JOIN par_inscription i ON i.inscription_id = x.inscription_id
UNION ALL SELECT x.id, i.formation_id FROM univ_examen_place x JOIN par_inscription i ON i.inscription_id = x.inscription_id
UNION ALL SELECT x.id, e.formation_id FROM univ_examen_salle x JOIN univ_evaluation v ON v.id = x.evaluation_id JOIN par_ec e ON e.ec_id = v.ec_id
UNION ALL SELECT x.id, e.formation_id FROM univ_examen_surveillant x JOIN univ_evaluation v ON v.id = x.evaluation_id JOIN par_ec e ON e.ec_id = v.ec_id
UNION ALL SELECT id, formation_id FROM univ_enquete
UNION ALL SELECT x.id, q.formation_id FROM univ_enquete_commentaire x JOIN univ_enquete q ON q.id = x.enquete_id
UNION ALL SELECT x.id, q.formation_id FROM univ_enquete_compte x JOIN univ_enquete q ON q.id = x.enquete_id
UNION ALL SELECT x.id, q.formation_id FROM univ_enquete_participation x JOIN univ_enquete q ON q.id = x.enquete_id
UNION ALL SELECT id, formation_id FROM univ_jury
UNION ALL SELECT x.id, j.formation_id FROM univ_jury_decision x JOIN univ_jury j ON j.id = x.jury_id
UNION ALL SELECT x.id, j.formation_id FROM univ_jury_membre x JOIN univ_jury j ON j.id = x.jury_id
UNION ALL SELECT x.id, j.formation_id FROM univ_jury_point x JOIN univ_jury j ON j.id = x.jury_id
UNION ALL SELECT x.id, j.formation_id FROM univ_pv x JOIN univ_jury j ON j.id = x.jury_id
UNION ALL SELECT x.id, j.formation_id FROM univ_pv_ligne x JOIN univ_pv p ON p.id = x.pv_id JOIN univ_jury j ON j.id = p.jury_id
UNION ALL SELECT x.id, i.formation_id FROM univ_stage x JOIN par_inscription i ON i.inscription_id = x.inscription_id
UNION ALL SELECT x.id, i.formation_id FROM univ_memoire x JOIN par_inscription i ON i.inscription_id = x.inscription_id
UNION ALL SELECT x.id, i.formation_id FROM univ_memoire_version x JOIN univ_memoire m ON m.id = x.memoire_id JOIN par_inscription i ON i.inscription_id = m.inscription_id
UNION ALL SELECT x.id, i.formation_id FROM univ_memoire_rendez_vous x JOIN univ_memoire m ON m.id = x.memoire_id JOIN par_inscription i ON i.inscription_id = m.inscription_id
UNION ALL SELECT x.id, i.formation_id FROM univ_soutenance_membre x JOIN univ_memoire m ON m.id = x.memoire_id JOIN par_inscription i ON i.inscription_id = m.inscription_id
UNION ALL SELECT x.id, c.formation_id FROM univ_import x JOIN univ_campagne c ON c.id = x.campagne_id
UNION ALL SELECT i.import_id, i.formation_id FROM univ_inscription i WHERE i.import_id IS NOT NULL;
