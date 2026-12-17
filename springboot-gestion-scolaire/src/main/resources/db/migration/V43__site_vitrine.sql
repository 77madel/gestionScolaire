-- Contenu du futur site vitrine public, édité par ADMINISTRATEUR/SECRETARIAT depuis l'appli de
-- gestion (cf. plan "site vitrine éditable"). Champs scalaires sur etablissement + 5 listes.

ALTER TABLE etablissement ADD COLUMN vitrine_slogan VARCHAR(200);
ALTER TABLE etablissement ADD COLUMN vitrine_horaires VARCHAR(150);
ALTER TABLE etablissement ADD COLUMN vitrine_facebook VARCHAR(255);
ALTER TABLE etablissement ADD COLUMN vitrine_linkedin VARCHAR(255);
ALTER TABLE etablissement ADD COLUMN vitrine_x VARCHAR(255);
ALTER TABLE etablissement ADD COLUMN vitrine_instagram VARCHAR(255);
ALTER TABLE etablissement ADD COLUMN vitrine_whatsapp VARCHAR(50);
ALTER TABLE etablissement ADD COLUMN vitrine_active BOOLEAN NOT NULL DEFAULT true;

CREATE TABLE campus_vitrine (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement(id),
    nom VARCHAR(150) NOT NULL,
    adresse VARCHAR(255),
    telephone VARCHAR(20),
    lien_google_maps VARCHAR(500),
    ordre INTEGER NOT NULL
);
CREATE INDEX idx_campus_vitrine_etablissement ON campus_vitrine(etablissement_id);

CREATE TABLE chiffre_cle_vitrine (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement(id),
    libelle VARCHAR(100) NOT NULL,
    valeur INTEGER NOT NULL,
    suffixe VARCHAR(10),
    icone VARCHAR(50),
    ordre INTEGER NOT NULL
);
CREATE INDEX idx_chiffre_cle_vitrine_etablissement ON chiffre_cle_vitrine(etablissement_id);

CREATE TABLE membre_equipe_vitrine (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement(id),
    nom VARCHAR(150) NOT NULL,
    fonction VARCHAR(150) NOT NULL,
    photo VARCHAR(255),
    ordre INTEGER NOT NULL
);
CREATE INDEX idx_membre_equipe_vitrine_etablissement ON membre_equipe_vitrine(etablissement_id);

CREATE TABLE temoignage_vitrine (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement(id),
    nom VARCHAR(150) NOT NULL,
    promotion VARCHAR(100),
    citation TEXT NOT NULL,
    photo VARCHAR(255),
    ordre INTEGER NOT NULL
);
CREATE INDEX idx_temoignage_vitrine_etablissement ON temoignage_vitrine(etablissement_id);

CREATE TABLE partenaire_vitrine (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement(id),
    nom VARCHAR(150) NOT NULL,
    logo VARCHAR(255),
    lien_site_web VARCHAR(500),
    ordre INTEGER NOT NULL
);
CREATE INDEX idx_partenaire_vitrine_etablissement ON partenaire_vitrine(etablissement_id);
