-- ----------------------------------------------------------------------------
-- Paramétrage visuel de la carte élève, propre à chaque établissement.
-- ----------------------------------------------------------------------------
ALTER TABLE etablissement
    ADD COLUMN carte_couleur_primaire   VARCHAR(7)  NOT NULL DEFAULT '#0B2545',
    ADD COLUMN carte_couleur_secondaire VARCHAR(7)  NOT NULL DEFAULT '#C9A227',
    ADD COLUMN carte_titre              VARCHAR(80) NOT NULL DEFAULT 'Carte officielle d''identité scolaire',
    ADD COLUMN carte_pied_de_page       VARCHAR(120) NOT NULL DEFAULT 'ASSIDUITÉ • RESPECT • DISCIPLINE • EXCELLENCE',
    ADD COLUMN carte_afficher_photo     BOOLEAN     NOT NULL DEFAULT TRUE,
    ADD COLUMN carte_afficher_qr_code   BOOLEAN     NOT NULL DEFAULT TRUE;
