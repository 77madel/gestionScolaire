-- Espace université : attestations de réussite, diplômes, suppléments et registre (EF-DIP-02 à 09, PR-18).

-- Compétences que la formation donne : le supplément au diplôme les décrit (EF-DIP-08).
ALTER TABLE univ_formation ADD COLUMN competences VARCHAR(3000);

-- Une sortie peut maintenant avoir le diplôme pour motif, s'il est au registre (PR-10).
ALTER TABLE univ_depart DROP CONSTRAINT ck_univ_depart_motif;
ALTER TABLE univ_depart ADD CONSTRAINT ck_univ_depart_motif CHECK (motif IN ('DIPLOME', 'ABANDON', 'TRANSFERT', 'EXCLUSION', 'DECES'));

CREATE TABLE univ_reglage_diplome (
    etablissement_id UUID         NOT NULL,
    -- Tous les frais d'inscription doivent être payés.
    solde_exige      BOOLEAN      NOT NULL,
    -- Services dont la scolarité confirme l'accord (bibliothèque, laboratoire...), un par ligne.
    quitus           VARCHAR(1000) NOT NULL,
    moyenne_sur      VARCHAR(15)  NOT NULL,
    -- « seuil nom », une mention par ligne.
    mentions         VARCHAR(1000) NOT NULL,
    CONSTRAINT pk_univ_reglage_diplome PRIMARY KEY (etablissement_id),
    CONSTRAINT ck_univ_reglage_diplome_moyenne CHECK (moyenne_sur IN ('FORMATION', 'DERNIERE_ANNEE')),
    CONSTRAINT fk_univ_reglage_diplome_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);

-- Texte des documents, validé par la direction : sans lui, rien ne s'édite (EF-DIP-02).
CREATE TABLE univ_modele_document (
    id                  UUID          NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id    UUID          NOT NULL,
    type                VARCHAR(12)   NOT NULL,
    entete              VARCHAR(500),
    titre               VARCHAR(100)  NOT NULL,
    corps               VARCHAR(3000) NOT NULL,
    signataire          VARCHAR(120)  NOT NULL,
    fonction            VARCHAR(120)  NOT NULL,
    second_signataire   VARCHAR(120),
    seconde_fonction    VARCHAR(120),
    paysage             BOOLEAN       NOT NULL,
    valide_par_id       UUID,
    valide_le           TIMESTAMP     NOT NULL,
    CONSTRAINT pk_univ_modele_document PRIMARY KEY (id),
    CONSTRAINT uq_univ_modele_document UNIQUE (etablissement_id, type),
    CONSTRAINT ck_univ_modele_document_type CHECK (type IN ('ATTESTATION', 'DIPLOME', 'SUPPLEMENT')),
    CONSTRAINT ck_univ_modele_document_second CHECK ((second_signataire IS NULL) = (seconde_fonction IS NULL)),
    CONSTRAINT fk_univ_modele_document_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_modele_document_par FOREIGN KEY (valide_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);

-- Accord d'un service pour un étudiant.
CREATE TABLE univ_quitus (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    eleve_id         UUID         NOT NULL,
    formation_id     UUID         NOT NULL,
    service          VARCHAR(80)  NOT NULL,
    donne_le         TIMESTAMP    NOT NULL,
    enregistre_par_id UUID,
    CONSTRAINT pk_univ_quitus PRIMARY KEY (id),
    CONSTRAINT uq_univ_quitus UNIQUE (eleve_id, formation_id, service),
    CONSTRAINT fk_univ_quitus_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_quitus_eleve FOREIGN KEY (eleve_id) REFERENCES eleve (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_quitus_formation FOREIGN KEY (formation_id) REFERENCES univ_formation (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_quitus_par FOREIGN KEY (enregistre_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);

-- Semestre acquis avant DoniSo ou dans une autre université, sur la foi d'un document.
CREATE TABLE univ_semestre_reconnu (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    eleve_id         UUID         NOT NULL,
    formation_id     UUID         NOT NULL,
    semestre         INTEGER      NOT NULL,
    moyenne          NUMERIC(4, 2),
    reference        VARCHAR(200) NOT NULL,
    reconnu_le       TIMESTAMP    NOT NULL,
    reconnu_par_id   UUID,
    CONSTRAINT pk_univ_semestre_reconnu PRIMARY KEY (id),
    CONSTRAINT uq_univ_semestre_reconnu UNIQUE (eleve_id, formation_id, semestre),
    CONSTRAINT ck_univ_semestre_reconnu_moyenne CHECK (moyenne BETWEEN 0 AND 20),
    CONSTRAINT fk_univ_semestre_reconnu_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_semestre_reconnu_eleve FOREIGN KEY (eleve_id) REFERENCES eleve (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_semestre_reconnu_formation FOREIGN KEY (formation_id) REFERENCES univ_formation (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_semestre_reconnu_par FOREIGN KEY (reconnu_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);

-- Registre. Le contenu est gardé tel qu'il a été imprimé : un document ne change plus, il s'annule ou se remplace.
CREATE TABLE univ_document_officiel (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    type             VARCHAR(12)  NOT NULL,
    numero           VARCHAR(30)  NOT NULL,
    code             VARCHAR(14)  NOT NULL,
    eleve_id         UUID         NOT NULL,
    formation_id     UUID         NOT NULL,
    contenu          TEXT         NOT NULL,
    etat             VARCHAR(10)  NOT NULL,
    emis_le          TIMESTAMP    NOT NULL,
    emis_par_id      UUID,
    -- Document dont celui-ci est le duplicata.
    remplace_id      UUID,
    motif            VARCHAR(500),
    annule_le        TIMESTAMP,
    annule_par_id    UUID,
    remis_le         DATE,
    remis_a          VARCHAR(150),
    remis_par_id     UUID,
    CONSTRAINT pk_univ_document_officiel PRIMARY KEY (id),
    CONSTRAINT uq_univ_document_officiel_numero UNIQUE (etablissement_id, numero),
    CONSTRAINT uq_univ_document_officiel_code UNIQUE (code),
    CONSTRAINT ck_univ_document_officiel_type CHECK (type IN ('ATTESTATION', 'DIPLOME', 'SUPPLEMENT')),
    -- motif : pourquoi il a été remplacé ou annulé.
    CONSTRAINT ck_univ_document_officiel_etat CHECK (etat = 'VALIDE' OR etat IN ('REMPLACE', 'ANNULE') AND motif IS NOT NULL AND annule_le IS NOT NULL),
    CONSTRAINT ck_univ_document_officiel_remise CHECK ((remis_le IS NULL) = (remis_a IS NULL)),
    CONSTRAINT fk_univ_document_officiel_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_document_officiel_eleve FOREIGN KEY (eleve_id) REFERENCES eleve (id),
    CONSTRAINT fk_univ_document_officiel_formation FOREIGN KEY (formation_id) REFERENCES univ_formation (id),
    CONSTRAINT fk_univ_document_officiel_remplace FOREIGN KEY (remplace_id) REFERENCES univ_document_officiel (id),
    CONSTRAINT fk_univ_document_officiel_emis_par FOREIGN KEY (emis_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL,
    CONSTRAINT fk_univ_document_officiel_annule_par FOREIGN KEY (annule_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL,
    CONSTRAINT fk_univ_document_officiel_remis_par FOREIGN KEY (remis_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
-- Un seul document valable de chaque type par étudiant et par formation.
CREATE UNIQUE INDEX uq_univ_document_officiel_valide ON univ_document_officiel (eleve_id, formation_id, type) WHERE etat = 'VALIDE';
