-- ============================================================================
-- V3__auth_and_ownership.sql
-- Ajoute le support des refresh tokens et le lien Tuteur -> Utilisateur
-- nécessaire pour restreindre l'accès d'un parent à son propre enfant.
-- ============================================================================

CREATE TABLE refresh_token (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    utilisateur_id      UUID NOT NULL,
    token               VARCHAR(500) NOT NULL,
    date_expiration     TIMESTAMP NOT NULL,
    revoque             BOOLEAN NOT NULL DEFAULT FALSE,
    date_creation       TIMESTAMP NOT NULL,
    CONSTRAINT uq_refresh_token_token UNIQUE (token),
    CONSTRAINT fk_refresh_token_utilisateur FOREIGN KEY (utilisateur_id)
        REFERENCES utilisateur (id) ON DELETE CASCADE
);

CREATE INDEX idx_refresh_token_utilisateur ON refresh_token (utilisateur_id);

-- Un tuteur peut être rattaché à un compte de connexion (rôle PARENT), ce qui permet
-- de restreindre l'accès de ce compte au(x) dossier(s) de son/ses enfant(s) uniquement.
ALTER TABLE tuteur ADD COLUMN utilisateur_id UUID;
ALTER TABLE tuteur ADD CONSTRAINT fk_tuteur_utilisateur FOREIGN KEY (utilisateur_id)
    REFERENCES utilisateur (id) ON DELETE SET NULL;

-- Rattache le tuteur de test (Aïcha Camara) à son compte utilisateur PARENT de test.
UPDATE tuteur SET utilisateur_id = '00000000-0000-0000-0000-000000000005'
    WHERE id = '7070e000-0000-0000-0000-000000000001';
