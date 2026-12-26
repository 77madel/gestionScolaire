-- Signatures importées, imprimées sur les attestations et les diplômes (EF-DIP-02).

-- Gardées en base, comme les maquettes : un document édité doit pouvoir se réimprimer à l'identique.
CREATE TABLE univ_signature (
    id                  UUID          NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id    UUID          NOT NULL,
    -- Nom du signataire : cette signature ne sert à personne d'autre.
    titulaire           VARCHAR(120)  NOT NULL,
    -- PNG à fond transparent, recadré.
    image               BYTEA         NOT NULL,
    depose_par_id       UUID,
    depose_le           TIMESTAMP     NOT NULL,
    CONSTRAINT pk_univ_signature PRIMARY KEY (id),
    CONSTRAINT fk_univ_signature_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_signature_depose_par FOREIGN KEY (depose_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX ix_univ_signature_etablissement ON univ_signature (etablissement_id);

ALTER TABLE univ_modele_document ADD COLUMN signature_id UUID, ADD COLUMN seconde_signature_id UUID,
    ADD CONSTRAINT fk_univ_modele_document_signature FOREIGN KEY (signature_id) REFERENCES univ_signature (id),
    ADD CONSTRAINT fk_univ_modele_document_seconde_signature FOREIGN KEY (seconde_signature_id) REFERENCES univ_signature (id);

ALTER TABLE univ_document_officiel ADD COLUMN signature_id UUID, ADD COLUMN seconde_signature_id UUID,
    ADD CONSTRAINT fk_univ_document_officiel_signature FOREIGN KEY (signature_id) REFERENCES univ_signature (id),
    ADD CONSTRAINT fk_univ_document_officiel_seconde_signature FOREIGN KEY (seconde_signature_id) REFERENCES univ_signature (id);
CREATE INDEX ix_univ_document_officiel_signature ON univ_document_officiel (signature_id) WHERE signature_id IS NOT NULL;
CREATE INDEX ix_univ_document_officiel_seconde_signature ON univ_document_officiel (seconde_signature_id) WHERE seconde_signature_id IS NOT NULL;
