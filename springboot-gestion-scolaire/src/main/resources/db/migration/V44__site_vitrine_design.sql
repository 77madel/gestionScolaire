-- Refonte visuelle du site vitrine public : textes du bandeau d'accueil, texte de présentation,
-- couleurs de la marque, photos (accueil, "Pourquoi nous choisir", appel à l'action), plus deux
-- nouvelles listes éditables : formations (avec description) et atouts ("Pourquoi nous choisir").

ALTER TABLE etablissement ADD COLUMN vitrine_hero_titre VARCHAR(150);
ALTER TABLE etablissement ADD COLUMN vitrine_hero_accroche VARCHAR(200);
ALTER TABLE etablissement ADD COLUMN vitrine_a_propos TEXT;
ALTER TABLE etablissement ADD COLUMN vitrine_couleur_primaire VARCHAR(7);
ALTER TABLE etablissement ADD COLUMN vitrine_couleur_accent VARCHAR(7);
ALTER TABLE etablissement ADD COLUMN vitrine_image_hero VARCHAR(255);
ALTER TABLE etablissement ADD COLUMN vitrine_image_a_propos_1 VARCHAR(255);
ALTER TABLE etablissement ADD COLUMN vitrine_image_a_propos_2 VARCHAR(255);
ALTER TABLE etablissement ADD COLUMN vitrine_image_cta VARCHAR(255);

CREATE TABLE formation_vitrine (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement(id),
    titre VARCHAR(100) NOT NULL,
    description TEXT,
    ordre INTEGER NOT NULL
);
CREATE INDEX idx_formation_vitrine_etablissement ON formation_vitrine(etablissement_id);

CREATE TABLE atout_vitrine (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement(id),
    titre VARCHAR(150) NOT NULL,
    description TEXT,
    ordre INTEGER NOT NULL
);
CREATE INDEX idx_atout_vitrine_etablissement ON atout_vitrine(etablissement_id);
