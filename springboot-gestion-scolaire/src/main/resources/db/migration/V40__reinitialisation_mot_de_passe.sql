CREATE TABLE token_reinitialisation_mot_de_passe (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    utilisateur_id      UUID NOT NULL,
    etablissement_id    UUID NOT NULL,
    token               VARCHAR(100) NOT NULL,
    date_expiration     TIMESTAMP NOT NULL,
    utilise             BOOLEAN NOT NULL DEFAULT FALSE,
    date_creation       TIMESTAMP NOT NULL,
    CONSTRAINT uq_token_reinitialisation_token UNIQUE (token),
    CONSTRAINT fk_token_reinitialisation_utilisateur FOREIGN KEY (utilisateur_id)
        REFERENCES utilisateur (id) ON DELETE CASCADE,
    CONSTRAINT fk_token_reinitialisation_etablissement FOREIGN KEY (etablissement_id)
        REFERENCES etablissement (id) ON DELETE CASCADE
);

CREATE INDEX idx_token_reinitialisation_utilisateur ON token_reinitialisation_mot_de_passe (utilisateur_id);
