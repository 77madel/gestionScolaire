-- Espace université : modèles de messages, preuve d'envoi, limite de SMS et annonces ciblées (EF-POR-04 à 08).

-- Une université sans ligne utilise les textes par défaut de l'application.
CREATE TABLE univ_modele_message (
    id               UUID NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL,
    type             VARCHAR(20) NOT NULL,
    par_email        BOOLEAN NOT NULL,
    par_sms          BOOLEAN NOT NULL,
    objet            VARCHAR(150) NOT NULL,
    texte            VARCHAR(2000) NOT NULL,
    texte_sms        VARCHAR(320) NOT NULL,
    CONSTRAINT pk_univ_modele_message PRIMARY KEY (id),
    CONSTRAINT uq_univ_modele_message UNIQUE (etablissement_id, type),
    CONSTRAINT fk_univ_modele_message_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);

-- Le texte des relances rejoint les autres modèles.
INSERT INTO univ_modele_message (etablissement_id, type, par_email, par_sms, objet, texte, texte_sms)
SELECT etablissement_id, 'RELANCE', TRUE, FALSE, relance_objet, relance_texte,
       '{prenom} {nom}, il reste {retard} FCFA à régler depuis le {echeance}. {universite}'
FROM univ_reglage_finance;
ALTER TABLE univ_reglage_finance DROP COLUMN relance_objet, DROP COLUMN relance_texte;

CREATE TABLE univ_reglage_message (
    etablissement_id UUID NOT NULL,
    sms_plafond      INTEGER,
    sms_alerte       INTEGER NOT NULL,
    alerte_le        DATE,
    CONSTRAINT pk_univ_reglage_message PRIMARY KEY (etablissement_id),
    CONSTRAINT ck_univ_reglage_message CHECK (sms_plafond >= 0 AND sms_alerte BETWEEN 1 AND 100),
    CONSTRAINT fk_univ_reglage_message_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);

CREATE TABLE univ_annonce (
    id               UUID NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL,
    annee_id         UUID NOT NULL,
    titre            VARCHAR(100) NOT NULL,
    texte            VARCHAR(1500) NOT NULL,
    cible            VARCHAR(12) NOT NULL,
    unite_id         UUID,
    formation_id     UUID,
    niveau           INTEGER,
    groupe_id        UUID,
    cible_libelle    VARCHAR(400) NOT NULL,
    etudiants        BOOLEAN NOT NULL,
    enseignants      BOOLEAN NOT NULL,
    par_email        BOOLEAN NOT NULL,
    par_sms          BOOLEAN NOT NULL,
    destinataires    INTEGER NOT NULL,
    auteur_id        UUID,
    publiee_le       TIMESTAMP NOT NULL,
    retiree_le       TIMESTAMP,
    CONSTRAINT pk_univ_annonce PRIMARY KEY (id),
    CONSTRAINT ck_univ_annonce_public CHECK (etudiants OR enseignants),
    CONSTRAINT fk_univ_annonce_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_annonce_annee FOREIGN KEY (annee_id) REFERENCES annee_scolaire (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_annonce_unite FOREIGN KEY (unite_id) REFERENCES univ_unite (id) ON DELETE SET NULL,
    CONSTRAINT fk_univ_annonce_formation FOREIGN KEY (formation_id) REFERENCES univ_formation (id) ON DELETE SET NULL,
    CONSTRAINT fk_univ_annonce_groupe FOREIGN KEY (groupe_id) REFERENCES univ_groupe (id) ON DELETE SET NULL,
    CONSTRAINT fk_univ_annonce_auteur FOREIGN KEY (auteur_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_univ_annonce_etablissement ON univ_annonce (etablissement_id, publiee_le DESC);

-- Un courriel ou un SMS à une personne : ce qui lui a été écrit, quand, et si c'est parti.
CREATE TABLE univ_message (
    id               UUID NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL,
    type             VARCHAR(20) NOT NULL,
    canal            VARCHAR(5) NOT NULL,
    destinataire     VARCHAR(220) NOT NULL,
    eleve_id         UUID,
    candidature_id   UUID,
    enseignant_id    UUID,
    formation_id     UUID,
    annonce_id       UUID,
    adresse          VARCHAR(150),
    objet            VARCHAR(300),
    contenu          VARCHAR(6000) NOT NULL,
    secret           VARCHAR(20),
    segments         INTEGER NOT NULL,
    statut           VARCHAR(12) NOT NULL,
    erreur           VARCHAR(200),
    tentatives       INTEGER NOT NULL,
    cree_le          TIMESTAMP NOT NULL,
    prochain_le      TIMESTAMP,
    envoye_le        TIMESTAMP,
    CONSTRAINT pk_univ_message PRIMARY KEY (id),
    CONSTRAINT fk_univ_message_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_message_eleve FOREIGN KEY (eleve_id) REFERENCES eleve (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_message_candidature FOREIGN KEY (candidature_id) REFERENCES univ_candidature (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_message_enseignant FOREIGN KEY (enseignant_id) REFERENCES enseignant (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_message_formation FOREIGN KEY (formation_id) REFERENCES univ_formation (id) ON DELETE SET NULL,
    CONSTRAINT fk_univ_message_annonce FOREIGN KEY (annonce_id) REFERENCES univ_annonce (id) ON DELETE SET NULL
);
CREATE INDEX idx_univ_message_liste ON univ_message (etablissement_id, cree_le DESC);
CREATE INDEX idx_univ_message_attente ON univ_message (prochain_le) WHERE statut = 'EN_ATTENTE';
CREATE INDEX idx_univ_message_sms ON univ_message (etablissement_id, envoye_le) WHERE canal = 'SMS' AND statut = 'ENVOYE';
CREATE INDEX idx_univ_message_annonce ON univ_message (annonce_id);
CREATE INDEX idx_univ_message_eleve ON univ_message (eleve_id);

-- Un compte limité à une formation n'ouvre que les messages et les annonces de celle-ci.
DO $$
BEGIN
    EXECUTE 'CREATE OR REPLACE VIEW univ_localisation AS ' || rtrim(pg_get_viewdef('univ_localisation'::regclass), '; ' || chr(10))
        || ' UNION ALL SELECT id, formation_id FROM univ_message WHERE formation_id IS NOT NULL'
        || ' UNION ALL SELECT id, formation_id FROM univ_annonce WHERE formation_id IS NOT NULL';
END $$;
