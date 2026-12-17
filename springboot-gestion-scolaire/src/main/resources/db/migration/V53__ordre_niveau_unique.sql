-- Deux niveaux d'un meme etablissement pouvaient jusqu'ici partager le meme "ordre", ce qui
-- rend ambigue la determination du niveau suivant lors du passage de classe (NiveauService.niveauSuivant).
-- On renumerote d'abord les eventuels doublons existants (en conservant l'ordre relatif actuel),
-- puis on pose une contrainte d'unicite par etablissement.
WITH renumerotation AS (
    SELECT id, ROW_NUMBER() OVER (PARTITION BY etablissement_id ORDER BY ordre, id) AS nouvel_ordre
    FROM niveau
)
UPDATE niveau n
SET ordre = r.nouvel_ordre
FROM renumerotation r
WHERE n.id = r.id;

ALTER TABLE niveau ADD CONSTRAINT uq_niveau_ordre UNIQUE (ordre, etablissement_id);
