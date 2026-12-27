-- Espace université : double authentification, sessions ouvertes, journal et suivi des sauvegardes (EF-SEC-01 à 09).

-- Comptes soumis à la double authentification : aucun tant que la direction ne l'a pas activée.
CREATE TABLE univ_reglage_securite (
    etablissement_id UUID         NOT NULL,
    -- Rôles concernés, séparés par des virgules.
    roles            VARCHAR(200) NOT NULL,
    -- Membres d'un jury, quel que soit leur rôle.
    jurys            BOOLEAN      NOT NULL,
    CONSTRAINT pk_univ_reglage_securite PRIMARY KEY (etablissement_id),
    CONSTRAINT fk_univ_reglage_securite_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);

CREATE TABLE univ_double_authentification (
    utilisateur_id   UUID         NOT NULL,
    etablissement_id UUID         NOT NULL,
    -- Clé de l'application du téléphone, chiffrée.
    cle              VARCHAR(200) NOT NULL,
    -- Vide tant que le premier code n'a pas été saisi.
    confirmee_le     TIMESTAMP,
    -- Dernier intervalle de 30 secondes accepté : un code ne sert qu'une fois.
    dernier_pas      BIGINT       NOT NULL DEFAULT 0,
    -- Empreintes des codes de secours restants, séparées par des virgules.
    codes_secours    TEXT         NOT NULL,
    echecs           INTEGER      NOT NULL DEFAULT 0,
    bloquee_jusqua   TIMESTAMP,
    CONSTRAINT pk_univ_double_authentification PRIMARY KEY (utilisateur_id),
    CONSTRAINT fk_univ_double_auth_utilisateur FOREIGN KEY (utilisateur_id) REFERENCES utilisateur (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_double_auth_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);

-- Appareil de la session en cours : une par compte, remplacée à chaque connexion.
CREATE TABLE univ_session (
    utilisateur_id   UUID         NOT NULL,
    etablissement_id UUID         NOT NULL,
    session_id       UUID         NOT NULL,
    ouverte_le       TIMESTAMP    NOT NULL,
    adresse          VARCHAR(45),
    appareil         VARCHAR(100),
    CONSTRAINT pk_univ_session PRIMARY KEY (utilisateur_id),
    CONSTRAINT fk_univ_session_utilisateur FOREIGN KEY (utilisateur_id) REFERENCES utilisateur (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_session_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);

-- Adresse de connexion de l'auteur : relevée pour les universités seulement.
ALTER TABLE journal_audit ADD COLUMN adresse VARCHAR(45);
CREATE INDEX IF NOT EXISTS idx_journal_audit_etablissement_date ON journal_audit (etablissement_id, date_action DESC);

-- Une ligne du journal ne se modifie plus. L'auteur peut seulement devenir vide, quand son compte disparaît de la base.
CREATE FUNCTION journal_audit_non_modifiable() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.utilisateur_id IS NOT NULL AND NEW.utilisateur_id IS DISTINCT FROM OLD.utilisateur_id
        OR (NEW.etablissement_id, NEW.action, NEW.entite_concernee, NEW.id_entite, NEW.ancienne_valeur, NEW.nouvelle_valeur, NEW.date_action, NEW.adresse)
            IS DISTINCT FROM (OLD.etablissement_id, OLD.action, OLD.entite_concernee, OLD.id_entite, OLD.ancienne_valeur, OLD.nouvelle_valeur, OLD.date_action, OLD.adresse) THEN
        RAISE EXCEPTION 'Une ligne du journal ne se modifie pas.';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_journal_audit_non_modifiable BEFORE UPDATE ON journal_audit FOR EACH ROW EXECUTE FUNCTION journal_audit_non_modifiable();

-- Résultat des sauvegardes et des restaurations de test, pour toute la plateforme.
CREATE TABLE execution_sauvegarde (
    id        UUID         NOT NULL DEFAULT gen_random_uuid(),
    type      VARCHAR(20)  NOT NULL,
    debut     TIMESTAMP    NOT NULL,
    fin       TIMESTAMP    NOT NULL,
    reussie   BOOLEAN      NOT NULL,
    message   VARCHAR(500) NOT NULL,
    CONSTRAINT pk_execution_sauvegarde PRIMARY KEY (id),
    CONSTRAINT ck_execution_sauvegarde_type CHECK (type IN ('SAUVEGARDE', 'TEST_RESTAURATION'))
);
CREATE INDEX idx_execution_sauvegarde ON execution_sauvegarde (type, debut DESC);
