-- Critères de classement des candidats, choisis pour chaque campagne (EF-ADM-06). Par défaut : la moyenne seule, comme avant.
ALTER TABLE univ_campagne ADD COLUMN poids_moyenne INTEGER NOT NULL DEFAULT 100;
ALTER TABLE univ_campagne ADD COLUMN poids_mention INTEGER NOT NULL DEFAULT 0;
ALTER TABLE univ_campagne ADD COLUMN poids_serie INTEGER NOT NULL DEFAULT 0;
ALTER TABLE univ_campagne ADD COLUMN poids_anciennete INTEGER NOT NULL DEFAULT 0;
ALTER TABLE univ_campagne ADD COLUMN series_preferees VARCHAR(300);
ALTER TABLE univ_campagne ADD CONSTRAINT ck_univ_campagne_poids CHECK (
    poids_moyenne >= 0 AND poids_mention >= 0 AND poids_serie >= 0 AND poids_anciennete >= 0
    AND poids_moyenne + poids_mention + poids_serie + poids_anciennete = 100);

-- Ce que l'université dit de ses données personnelles (ENF-DCP-01, 02, 04 et 05).
ALTER TABLE univ_reglage_dossier ADD COLUMN responsable_donnees VARCHAR(150);
ALTER TABLE univ_reglage_dossier ADD COLUMN contact_donnees VARCHAR(150);
ALTER TABLE univ_reglage_dossier ADD COLUMN recepisse_apdp VARCHAR(80);
ALTER TABLE univ_reglage_dossier ADD COLUMN complement_donnees VARCHAR(2000);

-- Demande suivie pour voir, corriger ou limiter ses données ; les universités sans aucun type la recevront avec les autres.
INSERT INTO univ_type_demande (id, etablissement_id, position, intitule, nature, delai_jours, circuit, piece, actif)
SELECT gen_random_uuid(), t.etablissement_id, max(t.position) + 1, 'Mes données personnelles (consultation, correction, opposition)', 'SIMPLE', 30, 'SCOLARITE,DIRECTION', NULL, true
FROM univ_type_demande t GROUP BY t.etablissement_id;
