-- Critères de classement des candidats, choisis pour chaque campagne (EF-ADM-06). Par défaut : la moyenne seule, comme avant.
ALTER TABLE univ_campagne ADD COLUMN poids_moyenne INTEGER NOT NULL DEFAULT 100;
ALTER TABLE univ_campagne ADD COLUMN poids_mention INTEGER NOT NULL DEFAULT 0;
ALTER TABLE univ_campagne ADD COLUMN poids_serie INTEGER NOT NULL DEFAULT 0;
ALTER TABLE univ_campagne ADD COLUMN poids_anciennete INTEGER NOT NULL DEFAULT 0;
ALTER TABLE univ_campagne ADD COLUMN series_preferees VARCHAR(300);
ALTER TABLE univ_campagne ADD CONSTRAINT ck_univ_campagne_poids CHECK (
    poids_moyenne >= 0 AND poids_mention >= 0 AND poids_serie >= 0 AND poids_anciennete >= 0
    AND poids_moyenne + poids_mention + poids_serie + poids_anciennete = 100);
