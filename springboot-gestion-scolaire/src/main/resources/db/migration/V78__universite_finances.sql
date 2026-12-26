-- Espace université : frais et paiements (EF-FIN-01 à 12, RG-FIN-01 à 08).

CREATE TABLE univ_reglage_finance (
    etablissement_id    UUID          NOT NULL,
    -- Un statut par ligne : chacun peut avoir ses frais. « Normal » existe toujours.
    statuts             VARCHAR(1000) NOT NULL,
    -- Les espèces ne sont reçues que dans une caisse ouverte.
    caisse_exigee       BOOLEAN       NOT NULL,
    relance_auto        BOOLEAN       NOT NULL,
    -- Jours laissés après l'échéance, puis jours entre deux relances.
    relance_delai       INTEGER       NOT NULL,
    relance_frequence   INTEGER       NOT NULL,
    relance_objet       VARCHAR(150)  NOT NULL,
    relance_texte       VARCHAR(2000) NOT NULL,
    journal             VARCHAR(10)   NOT NULL,
    compte_etudiants    VARCHAR(20)   NOT NULL,
    compte_especes      VARCHAR(20)   NOT NULL,
    compte_mobile_money VARCHAR(20)   NOT NULL,
    compte_virement     VARCHAR(20)   NOT NULL,
    compte_cheque       VARCHAR(20)   NOT NULL,
    CONSTRAINT pk_univ_reglage_finance PRIMARY KEY (etablissement_id),
    CONSTRAINT ck_univ_reglage_finance_relance CHECK (relance_delai BETWEEN 0 AND 365 AND relance_frequence BETWEEN 1 AND 365),
    CONSTRAINT fk_univ_reglage_finance_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);

-- Une grille qui a servi ne change plus : elle est remplacée par une nouvelle ligne (EF-FIN-01).
ALTER TABLE univ_tarif ADD COLUMN statut VARCHAR(60) NOT NULL DEFAULT 'Normal';
ALTER TABLE univ_tarif ADD COLUMN remplace_le TIMESTAMP;
ALTER TABLE univ_tarif DROP CONSTRAINT uq_univ_tarif;
CREATE UNIQUE INDEX uq_univ_tarif_en_vigueur ON univ_tarif (annee_id, formation_id, niveau, statut) WHERE remplace_le IS NULL;
ALTER TABLE univ_inscription ADD COLUMN statut_tarif VARCHAR(60) NOT NULL DEFAULT 'Normal';

-- Échéancier commun d'une année, en parts du montant dû.
CREATE TABLE univ_tranche (
    id               UUID        NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID        NOT NULL,
    annee_id         UUID        NOT NULL,
    echeance         DATE        NOT NULL,
    part             INTEGER     NOT NULL,
    CONSTRAINT pk_univ_tranche PRIMARY KEY (id),
    CONSTRAINT uq_univ_tranche UNIQUE (annee_id, echeance),
    CONSTRAINT ck_univ_tranche_part CHECK (part BETWEEN 1 AND 100),
    CONSTRAINT fk_univ_tranche_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_tranche_annee FOREIGN KEY (annee_id) REFERENCES annee_scolaire (id) ON DELETE CASCADE
);

-- Échéancier accordé à un étudiant, à la place de celui de l'année (EF-FIN-02).
CREATE TABLE univ_echeance (
    id               UUID   NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID   NOT NULL,
    inscription_id   UUID   NOT NULL,
    echeance         DATE   NOT NULL,
    montant          BIGINT NOT NULL,
    CONSTRAINT pk_univ_echeance PRIMARY KEY (id),
    CONSTRAINT uq_univ_echeance UNIQUE (inscription_id, echeance),
    CONSTRAINT ck_univ_echeance_montant CHECK (montant > 0),
    CONSTRAINT fk_univ_echeance_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_echeance_inscription FOREIGN KEY (inscription_id) REFERENCES univ_inscription (id) ON DELETE CASCADE
);

-- Une caisse par caissier et par jour (EF-FIN-09). Fermée, elle ne change plus.
CREATE TABLE univ_caisse (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    caissier_id      UUID,
    jour             DATE         NOT NULL,
    fond             BIGINT       NOT NULL,
    ouverte_le       TIMESTAMP    NOT NULL,
    fermee_le        TIMESTAMP,
    fermee_par_id    UUID,
    attendu          BIGINT,
    compte           BIGINT,
    explication      VARCHAR(500),
    CONSTRAINT pk_univ_caisse PRIMARY KEY (id),
    CONSTRAINT uq_univ_caisse UNIQUE (caissier_id, jour),
    CONSTRAINT ck_univ_caisse_montants CHECK (fond >= 0 AND compte >= 0),
    CONSTRAINT ck_univ_caisse_fermee CHECK ((fermee_le IS NULL) = (compte IS NULL) AND (fermee_le IS NULL) = (attendu IS NULL)),
    CONSTRAINT ck_univ_caisse_ecart CHECK (compte = attendu OR explication IS NOT NULL),
    CONSTRAINT fk_univ_caisse_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_caisse_caissier FOREIGN KEY (caissier_id) REFERENCES utilisateur (id) ON DELETE SET NULL,
    CONSTRAINT fk_univ_caisse_fermee_par FOREIGN KEY (fermee_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_univ_caisse_jour ON univ_caisse (etablissement_id, jour);

-- Une opération s'ajoute et ne s'efface jamais : une erreur se corrige par une écriture inverse (RG-FIN-04).
ALTER TABLE univ_versement ADD COLUMN type VARCHAR(15) NOT NULL DEFAULT 'VERSEMENT';
ALTER TABLE univ_versement ADD COLUMN date_operation DATE;
UPDATE univ_versement SET date_operation = date_versement::date;
ALTER TABLE univ_versement ALTER COLUMN date_operation SET NOT NULL;
-- Annulation : l'opération annulée. Avance reçue : l'opération qui l'a prise sur l'autre inscription.
ALTER TABLE univ_versement ADD COLUMN origine_id UUID;
ALTER TABLE univ_versement ADD COLUMN motif VARCHAR(500);
ALTER TABLE univ_versement ADD COLUMN caisse_id UUID;
-- Ouvre la page de vérification du reçu.
ALTER TABLE univ_versement ADD COLUMN code VARCHAR(14) NOT NULL
    DEFAULT upper(regexp_replace(substr(md5(gen_random_uuid()::text), 1, 12), '(.{4})(.{4})(.{4})', '\1-\2-\3'));
-- Une réimpression porte la mention « duplicata ».
ALTER TABLE univ_versement ADD COLUMN imprime_le TIMESTAMP;
ALTER TABLE univ_versement DROP CONSTRAINT ck_univ_versement_mode;
ALTER TABLE univ_versement ADD CONSTRAINT ck_univ_versement_mode CHECK (mode IN ('ESPECES', 'MOBILE_MONEY', 'VIREMENT', 'CHEQUE', 'AVANCE'));
ALTER TABLE univ_versement ADD CONSTRAINT ck_univ_versement_type CHECK (type IN ('VERSEMENT', 'ANNULATION', 'AVANCE_UTILISEE', 'AVANCE_RECUE'));
ALTER TABLE univ_versement ADD CONSTRAINT ck_univ_versement_annulation CHECK (type <> 'ANNULATION' OR (origine_id IS NOT NULL AND motif IS NOT NULL));
ALTER TABLE univ_versement ADD CONSTRAINT uq_univ_versement_code UNIQUE (code);
ALTER TABLE univ_versement ADD CONSTRAINT uq_univ_versement_origine UNIQUE (origine_id);
ALTER TABLE univ_versement ADD CONSTRAINT fk_univ_versement_origine FOREIGN KEY (origine_id) REFERENCES univ_versement (id);
ALTER TABLE univ_versement ADD CONSTRAINT fk_univ_versement_caisse FOREIGN KEY (caisse_id) REFERENCES univ_caisse (id);
CREATE INDEX idx_univ_versement_caisse ON univ_versement (caisse_id);
CREATE INDEX idx_univ_versement_date ON univ_versement (etablissement_id, date_versement);

-- Les annulations déjà faites deviennent des écritures inverses. Leur date n'était pas gardée : celle du versement est reprise.
INSERT INTO univ_versement (etablissement_id, inscription_id, numero, montant, mode, reference, date_versement, date_operation, type, origine_id, motif)
SELECT etablissement_id, inscription_id,
       'A-' || extract(year FROM date_versement)::int || '-' || lpad(row_number() OVER (PARTITION BY etablissement_id, extract(year FROM date_versement) ORDER BY numero)::text, 5, '0'),
       montant, mode, reference, date_versement, date_operation, 'ANNULATION', id, motif_annulation
FROM univ_versement WHERE motif_annulation IS NOT NULL;
ALTER TABLE univ_versement DROP COLUMN motif_annulation;

-- Bourses, exonérations, remises et prises en charge : saisies par une personne, validées par une autre (EF-FIN-08).
CREATE TABLE univ_remise (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    inscription_id   UUID         NOT NULL,
    type             VARCHAR(20)  NOT NULL,
    -- Un pourcentage des frais ou un montant fixe.
    pourcentage      INTEGER,
    montant          BIGINT       NOT NULL,
    organisme        VARCHAR(150),
    motif            VARCHAR(500) NOT NULL,
    fichier          VARCHAR(255) NOT NULL,
    nom_fichier      VARCHAR(255) NOT NULL,
    statut           VARCHAR(10)  NOT NULL,
    saisie_le        TIMESTAMP    NOT NULL,
    saisie_par_id    UUID,
    decidee_le       TIMESTAMP,
    decidee_par_id   UUID,
    decision_motif   VARCHAR(500),
    CONSTRAINT pk_univ_remise PRIMARY KEY (id),
    CONSTRAINT ck_univ_remise_type CHECK (type IN ('BOURSE', 'EXONERATION', 'REMISE', 'PRISE_EN_CHARGE')),
    CONSTRAINT ck_univ_remise_montant CHECK (montant > 0 AND pourcentage BETWEEN 1 AND 100),
    CONSTRAINT ck_univ_remise_statut CHECK (statut IN ('A_VALIDER', 'VALIDEE', 'REFUSEE', 'ANNULEE')),
    CONSTRAINT ck_univ_remise_decision CHECK (statut NOT IN ('REFUSEE', 'ANNULEE') OR decision_motif IS NOT NULL),
    CONSTRAINT ck_univ_remise_personnes CHECK (statut <> 'VALIDEE' OR decidee_par_id IS NULL OR decidee_par_id <> saisie_par_id),
    CONSTRAINT fk_univ_remise_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_remise_inscription FOREIGN KEY (inscription_id) REFERENCES univ_inscription (id),
    CONSTRAINT fk_univ_remise_saisie_par FOREIGN KEY (saisie_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL,
    CONSTRAINT fk_univ_remise_decidee_par FOREIGN KEY (decidee_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_univ_remise_inscription ON univ_remise (inscription_id);

-- Lignes des relevés de l'opérateur mobile. La référence est unique : un relevé importé deux fois ne compte qu'une fois (EF-FIN-10).
CREATE TABLE univ_paiement_mobile (
    id               UUID        NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID        NOT NULL,
    reference        VARCHAR(80) NOT NULL,
    montant          BIGINT      NOT NULL,
    jour             DATE        NOT NULL,
    telephone        VARCHAR(30),
    matricule        VARCHAR(20),
    importe_le       TIMESTAMP   NOT NULL,
    -- Écarté du rapprochement : ce paiement ne concerne pas les frais d'un étudiant.
    motif_ecart      VARCHAR(500),
    CONSTRAINT pk_univ_paiement_mobile PRIMARY KEY (id),
    CONSTRAINT uq_univ_paiement_mobile UNIQUE (etablissement_id, reference),
    CONSTRAINT ck_univ_paiement_mobile_montant CHECK (montant > 0),
    CONSTRAINT fk_univ_paiement_mobile_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);

CREATE TABLE univ_relance (
    id               UUID          NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID          NOT NULL,
    inscription_id   UUID          NOT NULL,
    montant          BIGINT        NOT NULL,
    message          VARCHAR(3000) NOT NULL,
    par_email        BOOLEAN       NOT NULL,
    par_application  BOOLEAN       NOT NULL,
    envoyee_le       TIMESTAMP     NOT NULL,
    -- Vide pour une relance automatique.
    envoyee_par_id   UUID,
    CONSTRAINT pk_univ_relance PRIMARY KEY (id),
    CONSTRAINT fk_univ_relance_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_relance_inscription FOREIGN KEY (inscription_id) REFERENCES univ_inscription (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_relance_auteur FOREIGN KEY (envoyee_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_univ_relance_inscription ON univ_relance (inscription_id, envoyee_le);
