-- Espace université : dossier de l'étudiant (EF-DOS-01, 02, 07 à 10).

-- Une université sans ligne suit les valeurs par défaut.
CREATE TABLE univ_reglage_dossier (
    etablissement_id    UUID NOT NULL,
    piece_identite      BOOLEAN NOT NULL,
    alerte_jours        INTEGER NOT NULL,
    conservation_annees INTEGER NOT NULL,
    CONSTRAINT pk_univ_reglage_dossier PRIMARY KEY (etablissement_id),
    CONSTRAINT ck_univ_reglage_dossier CHECK (alerte_jours BETWEEN 1 AND 180 AND conservation_annees BETWEEN 1 AND 50),
    CONSTRAINT fk_univ_reglage_dossier_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);

-- Pièces numérisées tenues par la scolarité ; celles de l'admission restent avec la candidature.
CREATE TABLE univ_piece_etudiant (
    id               UUID NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL,
    eleve_id         UUID NOT NULL,
    libelle          VARCHAR(100) NOT NULL,
    fichier          VARCHAR(255) NOT NULL,
    nom_fichier      VARCHAR(255) NOT NULL,
    valable_jusqu_au DATE,
    deposee_le       TIMESTAMP NOT NULL,
    deposee_par_id   UUID,
    remplacee_le     TIMESTAMP,
    rappelee_le      TIMESTAMP,
    CONSTRAINT pk_univ_piece_etudiant PRIMARY KEY (id),
    CONSTRAINT fk_univ_piece_etudiant_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_piece_etudiant_eleve FOREIGN KEY (eleve_id) REFERENCES eleve (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_piece_etudiant_deposee_par FOREIGN KEY (deposee_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_univ_piece_etudiant_eleve ON univ_piece_etudiant (eleve_id);
CREATE INDEX idx_univ_piece_etudiant_validite ON univ_piece_etudiant (etablissement_id, valable_jusqu_au);

-- Chaque changement d'identité ou de contact, avec la pièce qui le justifie.
CREATE TABLE univ_modification_identite (
    id               UUID NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL,
    eleve_id         UUID NOT NULL,
    champ            VARCHAR(20) NOT NULL,
    ancienne         VARCHAR(255),
    nouvelle         VARCHAR(255),
    motif            VARCHAR(300),
    piece_id         UUID,
    piece_libelle    VARCHAR(100),
    auteur_id        UUID,
    modifie_le       TIMESTAMP NOT NULL,
    CONSTRAINT pk_univ_modification_identite PRIMARY KEY (id),
    CONSTRAINT fk_univ_modification_identite_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_modification_identite_eleve FOREIGN KEY (eleve_id) REFERENCES eleve (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_modification_identite_piece FOREIGN KEY (piece_id) REFERENCES univ_piece_etudiant (id) ON DELETE SET NULL,
    CONSTRAINT fk_univ_modification_identite_auteur FOREIGN KEY (auteur_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_univ_modification_identite_eleve ON univ_modification_identite (eleve_id);

CREATE TABLE univ_sanction (
    id               UUID NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL,
    eleve_id         UUID NOT NULL,
    type             VARCHAR(25) NOT NULL,
    precision_type   VARCHAR(100),
    instance         VARCHAR(100) NOT NULL,
    decidee_le       DATE NOT NULL,
    faits            VARCHAR(1000) NOT NULL,
    decision         VARCHAR(1000) NOT NULL,
    debut            DATE,
    fin              DATE,
    fichier          VARCHAR(255),
    nom_fichier      VARCHAR(255),
    saisie_le        TIMESTAMP NOT NULL,
    saisie_par_id    UUID,
    annulee_le       TIMESTAMP,
    annulee_par_id   UUID,
    annulation_motif VARCHAR(500),
    CONSTRAINT pk_univ_sanction PRIMARY KEY (id),
    CONSTRAINT ck_univ_sanction_dates CHECK (fin IS NULL OR debut IS NOT NULL AND fin >= debut),
    CONSTRAINT fk_univ_sanction_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_sanction_eleve FOREIGN KEY (eleve_id) REFERENCES eleve (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_sanction_saisie_par FOREIGN KEY (saisie_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL,
    CONSTRAINT fk_univ_sanction_annulee_par FOREIGN KEY (annulee_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_univ_sanction_eleve ON univ_sanction (eleve_id);
CREATE INDEX idx_univ_sanction_etablissement ON univ_sanction (etablissement_id);

-- Deux dossiers signalés comme la même personne. deplacements : ce que la fusion a changé, pour pouvoir l'annuler.
CREATE TABLE univ_fusion (
    id                 UUID NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id   UUID NOT NULL,
    garde_id           UUID NOT NULL,
    double_id          UUID NOT NULL,
    garde_matricule    VARCHAR(20) NOT NULL,
    double_matricule   VARCHAR(20) NOT NULL,
    double_nom         VARCHAR(201) NOT NULL,
    statut             VARCHAR(10) NOT NULL,
    motif              VARCHAR(500) NOT NULL,
    proposee_le        TIMESTAMP NOT NULL,
    proposee_par_id    UUID,
    decidee_le         TIMESTAMP,
    decidee_par_id     UUID,
    decision_motif     VARCHAR(500),
    deplacements       TEXT,
    CONSTRAINT pk_univ_fusion PRIMARY KEY (id),
    CONSTRAINT ck_univ_fusion_dossiers CHECK (garde_id <> double_id),
    CONSTRAINT fk_univ_fusion_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_fusion_garde FOREIGN KEY (garde_id) REFERENCES eleve (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_fusion_double FOREIGN KEY (double_id) REFERENCES eleve (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_fusion_proposee_par FOREIGN KEY (proposee_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL,
    CONSTRAINT fk_univ_fusion_decidee_par FOREIGN KEY (decidee_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_univ_fusion_etablissement ON univ_fusion (etablissement_id);
CREATE INDEX idx_univ_fusion_garde ON univ_fusion (garde_id);
CREATE UNIQUE INDEX uq_univ_fusion_double_en_cours ON univ_fusion (double_id) WHERE statut IN ('PROPOSEE', 'FAITE');

-- Dossiers dont les données personnelles devenues inutiles ont été effacées.
CREATE TABLE univ_archive_dossier (
    eleve_id         UUID NOT NULL,
    etablissement_id UUID NOT NULL,
    archive_le       TIMESTAMP NOT NULL,
    archive_par_id   UUID,
    CONSTRAINT pk_univ_archive_dossier PRIMARY KEY (eleve_id),
    CONSTRAINT fk_univ_archive_dossier_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_archive_dossier_eleve FOREIGN KEY (eleve_id) REFERENCES eleve (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_archive_dossier_archive_par FOREIGN KEY (archive_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_univ_archive_dossier_etablissement ON univ_archive_dossier (etablissement_id);

-- Un étudiant peut n'avoir donné qu'une adresse e-mail.
ALTER TABLE univ_coordonnees ALTER COLUMN telephone DROP NOT NULL;

-- Un compte limité à une formation ne tient que les dossiers des étudiants de celle-ci.
DO $$
BEGIN
    EXECUTE 'CREATE OR REPLACE VIEW univ_localisation AS ' || rtrim(pg_get_viewdef('univ_localisation'::regclass), '; ' || chr(10))
        || ' UNION ALL SELECT x.id, i.formation_id FROM univ_piece_etudiant x JOIN univ_inscription i ON i.eleve_id = x.eleve_id'
        || ' UNION ALL SELECT x.id, i.formation_id FROM univ_modification_identite x JOIN univ_inscription i ON i.eleve_id = x.eleve_id'
        || ' UNION ALL SELECT x.id, i.formation_id FROM univ_sanction x JOIN univ_inscription i ON i.eleve_id = x.eleve_id';
END $$;
