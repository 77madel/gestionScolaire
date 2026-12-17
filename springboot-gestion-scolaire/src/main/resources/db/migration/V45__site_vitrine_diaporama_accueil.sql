-- Bandeau d'accueil du site vitrine : plusieurs photos qui défilent au lieu d'une seule.
CREATE TABLE photo_accueil_vitrine (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL REFERENCES etablissement(id),
    chemin VARCHAR(255) NOT NULL,
    ordre INTEGER NOT NULL
);
CREATE INDEX idx_photo_accueil_vitrine_etablissement ON photo_accueil_vitrine(etablissement_id);

-- La photo d'accueil unique déjà envoyée (V44) devient la première photo du diaporama.
INSERT INTO photo_accueil_vitrine (etablissement_id, chemin, ordre)
SELECT id, vitrine_image_hero, 0 FROM etablissement WHERE vitrine_image_hero IS NOT NULL;

UPDATE etablissement SET vitrine_image_hero = NULL WHERE vitrine_image_hero IS NOT NULL;
