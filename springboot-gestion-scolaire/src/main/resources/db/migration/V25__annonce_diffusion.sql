-- ----------------------------------------------------------------------------
-- Historique des annonces diffusées par la direction (classe, niveau, ou tout
-- l'établissement) - cf. COM-02. Chaque Notification individuelle générée par
-- la diffusion est reliée à son Annonce d'origine (annonce_id), ce qui permet
-- de retrouver "qui a envoyé quoi, à qui, quand" en tant qu'événement groupé.
-- ----------------------------------------------------------------------------
CREATE TABLE annonce (
    id                          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    expediteur_utilisateur_id   UUID,
    portee                      VARCHAR(20) NOT NULL,
    classe_id                   UUID,
    niveau_id                   UUID,
    message                     TEXT NOT NULL,
    date_envoi                  TIMESTAMP NOT NULL,
    nombre_destinataires        INTEGER NOT NULL,
    CONSTRAINT ck_annonce_portee CHECK (portee IN ('CLASSE', 'NIVEAU', 'ETABLISSEMENT')),
    CONSTRAINT fk_annonce_expediteur FOREIGN KEY (expediteur_utilisateur_id)
        REFERENCES utilisateur (id) ON DELETE SET NULL,
    CONSTRAINT fk_annonce_classe FOREIGN KEY (classe_id)
        REFERENCES classe (id) ON DELETE SET NULL,
    CONSTRAINT fk_annonce_niveau FOREIGN KEY (niveau_id)
        REFERENCES niveau (id) ON DELETE SET NULL
);

CREATE INDEX idx_annonce_date_envoi ON annonce (date_envoi);

ALTER TABLE notification ADD COLUMN annonce_id UUID;
ALTER TABLE notification ADD CONSTRAINT fk_notification_annonce FOREIGN KEY (annonce_id)
    REFERENCES annonce (id) ON DELETE SET NULL;

CREATE INDEX idx_notification_annonce ON notification (annonce_id);
