-- ----------------------------------------------------------------------------
-- Pièces justificatives d'une inscription (extrait de naissance, bulletins
-- antérieurs, certificat de scolarité, autres). Plusieurs documents du même
-- type sont possibles (ex. plusieurs bulletins antérieurs).
-- ----------------------------------------------------------------------------
CREATE TABLE piece_justificative (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    inscription_id          UUID NOT NULL,
    type                    VARCHAR(30) NOT NULL,
    nom_fichier_original    VARCHAR(255) NOT NULL,
    chemin_fichier          VARCHAR(255) NOT NULL,
    date_ajout              TIMESTAMP NOT NULL DEFAULT now(),
    CONSTRAINT fk_piece_justificative_inscription FOREIGN KEY (inscription_id)
        REFERENCES inscription (id) ON DELETE CASCADE
);

CREATE INDEX idx_piece_justificative_inscription ON piece_justificative (inscription_id);
