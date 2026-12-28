-- Maquettes d'attestation et de diplôme importées par chaque université (EF-DIP-02).

-- Le fichier est gardé en base : un diplôme édité doit pouvoir se réimprimer à l'identique.
CREATE TABLE univ_fond_document (
    id                  UUID          NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id    UUID          NOT NULL,
    nom                 VARCHAR(200)  NOT NULL,
    -- Taille de la page, en millimètres.
    largeur             NUMERIC(6, 1) NOT NULL,
    hauteur             NUMERIC(6, 1) NOT NULL,
    -- PDF d'une seule page, et son image pour l'écran.
    pdf                 BYTEA         NOT NULL,
    image               BYTEA         NOT NULL,
    depose_par_id       UUID,
    depose_le           TIMESTAMP     NOT NULL,
    CONSTRAINT pk_univ_fond_document PRIMARY KEY (id),
    CONSTRAINT fk_univ_fond_document_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_fond_document_depose_par FOREIGN KEY (depose_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX ix_univ_fond_document_etablissement ON univ_fond_document (etablissement_id);

-- maquette : place des textes, en JSON. Absente : DoniSo met le document en page.
ALTER TABLE univ_modele_document ADD COLUMN fond_id UUID, ADD COLUMN maquette TEXT,
    ADD CONSTRAINT ck_univ_modele_document_maquette CHECK ((fond_id IS NULL) = (maquette IS NULL)),
    ADD CONSTRAINT fk_univ_modele_document_fond FOREIGN KEY (fond_id) REFERENCES univ_fond_document (id);

ALTER TABLE univ_document_officiel ADD COLUMN fond_id UUID,
    ADD CONSTRAINT fk_univ_document_officiel_fond FOREIGN KEY (fond_id) REFERENCES univ_fond_document (id);
CREATE INDEX ix_univ_document_officiel_fond ON univ_document_officiel (fond_id) WHERE fond_id IS NOT NULL;
