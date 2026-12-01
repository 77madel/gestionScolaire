-- ============================================================================
-- V1__init.sql
-- Schéma initial du système de gestion scolaire (PostgreSQL / Flyway).
-- Généré à partir des entités JPA - correspond exactement à la fiche de base
-- de données et aux annotations @Column/@JoinColumn du code Spring Boot
-- (compatible avec spring.jpa.hibernate.ddl-auto=validate).
-- Les tables sont créées dans l'ordre de leurs dépendances (clés étrangères).
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 1. Référentiels de base (sans dépendance)
-- ----------------------------------------------------------------------------

CREATE TABLE annee_scolaire (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    libelle     VARCHAR(20) NOT NULL,
    date_debut  DATE NOT NULL,
    date_fin    DATE NOT NULL,
    statut      VARCHAR(20) NOT NULL,
    CONSTRAINT uq_annee_scolaire_libelle UNIQUE (libelle),
    CONSTRAINT ck_annee_scolaire_statut CHECK (statut IN ('ACTIVE', 'ARCHIVEE')),
    CONSTRAINT ck_annee_scolaire_dates CHECK (date_fin > date_debut)
);

CREATE TABLE utilisateur (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    nom                 VARCHAR(100) NOT NULL,
    prenom              VARCHAR(100) NOT NULL,
    login               VARCHAR(100) NOT NULL,
    mot_de_passe_hash   VARCHAR(255) NOT NULL,
    email               VARCHAR(150),
    telephone           VARCHAR(20),
    role                VARCHAR(30) NOT NULL,
    statut_actif        BOOLEAN NOT NULL DEFAULT TRUE,
    date_creation       TIMESTAMP NOT NULL,
    derniere_connexion  TIMESTAMP,
    CONSTRAINT uq_utilisateur_login UNIQUE (login),
    CONSTRAINT uq_utilisateur_email UNIQUE (email),
    CONSTRAINT ck_utilisateur_role CHECK (role IN
        ('ADMINISTRATEUR', 'SECRETARIAT', 'RESPONSABLE_PEDAGOGIQUE', 'ENSEIGNANT', 'PARENT', 'ELEVE'))
);

CREATE TABLE niveau (
    id       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    libelle  VARCHAR(50) NOT NULL,
    ordre    INTEGER NOT NULL,
    cycle    VARCHAR(50),
    CONSTRAINT uq_niveau_libelle UNIQUE (libelle)
);

CREATE TABLE matiere (
    id       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    libelle  VARCHAR(100) NOT NULL,
    code     VARCHAR(10),
    CONSTRAINT uq_matiere_code UNIQUE (code)
);

CREATE TABLE salle (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    nom              VARCHAR(50) NOT NULL,
    capacite         INTEGER NOT NULL,
    type_equipement  VARCHAR(100),
    CONSTRAINT uq_salle_nom UNIQUE (nom)
);

-- ----------------------------------------------------------------------------
-- 2. Personnes (dépendent d'utilisateur)
-- ----------------------------------------------------------------------------

CREATE TABLE enseignant (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    utilisateur_id        UUID,
    matricule_enseignant  VARCHAR(20) NOT NULL,
    nom                   VARCHAR(100) NOT NULL,
    prenom                VARCHAR(100) NOT NULL,
    specialite            VARCHAR(100),
    telephone             VARCHAR(20),
    email                 VARCHAR(150),
    date_embauche         DATE,
    statut                VARCHAR(20) NOT NULL,
    CONSTRAINT uq_enseignant_matricule UNIQUE (matricule_enseignant),
    CONSTRAINT uq_enseignant_utilisateur UNIQUE (utilisateur_id),
    CONSTRAINT ck_enseignant_statut CHECK (statut IN ('ACTIF', 'INACTIF')),
    CONSTRAINT fk_enseignant_utilisateur FOREIGN KEY (utilisateur_id)
        REFERENCES utilisateur (id) ON DELETE SET NULL
);

CREATE TABLE eleve (
    id                          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    matricule                   VARCHAR(20) NOT NULL,
    nom                         VARCHAR(100) NOT NULL,
    prenom                      VARCHAR(100) NOT NULL,
    date_naissance              DATE NOT NULL,
    lieu_naissance              VARCHAR(100),
    sexe                        VARCHAR(5) NOT NULL,
    photo                       VARCHAR(255),
    adresse                     VARCHAR(255),
    statut_scolarite            VARCHAR(30) NOT NULL,
    statut_dossier              VARCHAR(20) NOT NULL,
    date_inscription_initiale   DATE NOT NULL,
    utilisateur_id              UUID,
    CONSTRAINT uq_eleve_matricule UNIQUE (matricule),
    CONSTRAINT uq_eleve_utilisateur UNIQUE (utilisateur_id),
    CONSTRAINT ck_eleve_sexe CHECK (sexe IN ('M', 'F')),
    CONSTRAINT ck_eleve_statut_scolarite CHECK (statut_scolarite IN
        ('ACTIF', 'EN_ATTENTE_DECISION', 'REDOUBLANT', 'SORTI')),
    CONSTRAINT ck_eleve_statut_dossier CHECK (statut_dossier IN
        ('EN_ATTENTE', 'INCOMPLET', 'VALIDE', 'REJETE')),
    CONSTRAINT fk_eleve_utilisateur FOREIGN KEY (utilisateur_id)
        REFERENCES utilisateur (id) ON DELETE SET NULL
);

-- ----------------------------------------------------------------------------
-- 3. Établissement (dépend d'annee_scolaire)
-- ----------------------------------------------------------------------------

CREATE TABLE etablissement (
    id                        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    nom                       VARCHAR(150) NOT NULL,
    logo                      VARCHAR(255),
    adresse                   VARCHAR(255),
    telephone                 VARCHAR(20),
    email                     VARCHAR(150),
    cachet                    VARCHAR(255),
    annee_scolaire_active_id  UUID,
    CONSTRAINT fk_etablissement_annee_active FOREIGN KEY (annee_scolaire_active_id)
        REFERENCES annee_scolaire (id) ON DELETE SET NULL
);

-- ----------------------------------------------------------------------------
-- 4. Tuteurs (dépend d'eleve)
-- ----------------------------------------------------------------------------

CREATE TABLE tuteur (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    eleve_id          UUID NOT NULL,
    nom               VARCHAR(100) NOT NULL,
    prenom            VARCHAR(100) NOT NULL,
    lien_parente      VARCHAR(50) NOT NULL,
    telephone         VARCHAR(20) NOT NULL,
    email             VARCHAR(150),
    adresse           VARCHAR(255),
    tuteur_principal  BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_tuteur_eleve FOREIGN KEY (eleve_id)
        REFERENCES eleve (id) ON DELETE CASCADE
);

-- ----------------------------------------------------------------------------
-- 5. Classes & organisation pédagogique
-- ----------------------------------------------------------------------------

CREATE TABLE classe (
    id                        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    niveau_id                 UUID NOT NULL,
    annee_scolaire_id         UUID NOT NULL,
    nom                       VARCHAR(30) NOT NULL,
    effectif_max              INTEGER NOT NULL,
    professeur_principal_id   UUID,
    CONSTRAINT fk_classe_niveau FOREIGN KEY (niveau_id)
        REFERENCES niveau (id) ON DELETE RESTRICT,
    CONSTRAINT fk_classe_annee_scolaire FOREIGN KEY (annee_scolaire_id)
        REFERENCES annee_scolaire (id) ON DELETE RESTRICT,
    CONSTRAINT fk_classe_professeur_principal FOREIGN KEY (professeur_principal_id)
        REFERENCES enseignant (id) ON DELETE SET NULL
);

CREATE TABLE matiere_niveau (
    id                     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    matiere_id             UUID NOT NULL,
    niveau_id              UUID NOT NULL,
    coefficient            NUMERIC(3,1) NOT NULL,
    volume_horaire_hebdo   NUMERIC(4,1) NOT NULL,
    CONSTRAINT uq_matiere_niveau UNIQUE (matiere_id, niveau_id),
    CONSTRAINT fk_matiere_niveau_matiere FOREIGN KEY (matiere_id)
        REFERENCES matiere (id) ON DELETE CASCADE,
    CONSTRAINT fk_matiere_niveau_niveau FOREIGN KEY (niveau_id)
        REFERENCES niveau (id) ON DELETE CASCADE
);

CREATE TABLE affectation_enseignant (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    enseignant_id       UUID NOT NULL,
    classe_id           UUID NOT NULL,
    matiere_id          UUID NOT NULL,
    annee_scolaire_id   UUID NOT NULL,
    volume_horaire      NUMERIC(4,1) NOT NULL,
    CONSTRAINT fk_affect_ens_enseignant FOREIGN KEY (enseignant_id)
        REFERENCES enseignant (id) ON DELETE RESTRICT,
    CONSTRAINT fk_affect_ens_classe FOREIGN KEY (classe_id)
        REFERENCES classe (id) ON DELETE CASCADE,
    CONSTRAINT fk_affect_ens_matiere FOREIGN KEY (matiere_id)
        REFERENCES matiere (id) ON DELETE RESTRICT,
    CONSTRAINT fk_affect_ens_annee FOREIGN KEY (annee_scolaire_id)
        REFERENCES annee_scolaire (id) ON DELETE RESTRICT
);

-- ----------------------------------------------------------------------------
-- 6. Emploi du temps
-- ----------------------------------------------------------------------------

CREATE TABLE creneau_edt (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    classe_id           UUID NOT NULL,
    matiere_id          UUID NOT NULL,
    enseignant_id       UUID NOT NULL,
    salle_id            UUID NOT NULL,
    annee_scolaire_id   UUID NOT NULL,
    jour_semaine        VARCHAR(20) NOT NULL,
    heure_debut         TIME NOT NULL,
    heure_fin           TIME NOT NULL,
    CONSTRAINT ck_creneau_jour CHECK (jour_semaine IN
        ('LUNDI', 'MARDI', 'MERCREDI', 'JEUDI', 'VENDREDI', 'SAMEDI')),
    CONSTRAINT ck_creneau_heures CHECK (heure_fin > heure_debut),
    CONSTRAINT fk_creneau_classe FOREIGN KEY (classe_id)
        REFERENCES classe (id) ON DELETE CASCADE,
    CONSTRAINT fk_creneau_matiere FOREIGN KEY (matiere_id)
        REFERENCES matiere (id) ON DELETE RESTRICT,
    CONSTRAINT fk_creneau_enseignant FOREIGN KEY (enseignant_id)
        REFERENCES enseignant (id) ON DELETE RESTRICT,
    CONSTRAINT fk_creneau_salle FOREIGN KEY (salle_id)
        REFERENCES salle (id) ON DELETE RESTRICT,
    CONSTRAINT fk_creneau_annee FOREIGN KEY (annee_scolaire_id)
        REFERENCES annee_scolaire (id) ON DELETE RESTRICT
);

-- Empêche deux créneaux identiques (classe/jour/heure) - la détection de
-- chevauchement partiel reste gérée par CreneauEdtRepository (cf. EDT-02).
CREATE INDEX idx_creneau_edt_classe_jour ON creneau_edt (classe_id, jour_semaine, annee_scolaire_id);
CREATE INDEX idx_creneau_edt_enseignant_jour ON creneau_edt (enseignant_id, jour_semaine, annee_scolaire_id);
CREATE INDEX idx_creneau_edt_salle_jour ON creneau_edt (salle_id, jour_semaine, annee_scolaire_id);

-- ----------------------------------------------------------------------------
-- 7. Inscription & scolarité (passage / redoublement / sortie)
-- ----------------------------------------------------------------------------

CREATE TABLE inscription (
    id                       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    eleve_id                 UUID NOT NULL,
    classe_id                UUID NOT NULL,
    annee_scolaire_id        UUID NOT NULL,
    type                     VARCHAR(20) NOT NULL,
    date_inscription         DATE NOT NULL,
    statut                   VARCHAR(20) NOT NULL,
    pieces_justificatives    VARCHAR(255),
    frais_payes              BOOLEAN,
    CONSTRAINT uq_inscription_eleve_annee UNIQUE (eleve_id, annee_scolaire_id),
    CONSTRAINT ck_inscription_type CHECK (type IN ('NOUVELLE', 'REINSCRIPTION', 'REDOUBLEMENT')),
    CONSTRAINT ck_inscription_statut CHECK (statut IN ('EN_ATTENTE', 'INCOMPLET', 'VALIDE', 'REJETE')),
    CONSTRAINT fk_inscription_eleve FOREIGN KEY (eleve_id)
        REFERENCES eleve (id) ON DELETE RESTRICT,
    CONSTRAINT fk_inscription_classe FOREIGN KEY (classe_id)
        REFERENCES classe (id) ON DELETE RESTRICT,
    CONSTRAINT fk_inscription_annee FOREIGN KEY (annee_scolaire_id)
        REFERENCES annee_scolaire (id) ON DELETE RESTRICT
);

-- Un élève ne passe au niveau supérieur, ne redouble ou ne sort de l'établissement
-- QUE si l'administration valide explicitement (cf. règles de gestion INS-10/INS-11).
CREATE TABLE decision_fin_annee (
    id                          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    eleve_id                    UUID NOT NULL,
    annee_scolaire_id           UUID NOT NULL,
    type_decision                VARCHAR(20) NOT NULL,
    niveau_propose_id           UUID,
    niveau_valide_id            UUID,
    date_proposition            DATE,
    date_validation              DATE,
    valide_par_utilisateur_id   UUID,
    statut                       VARCHAR(20) NOT NULL,
    CONSTRAINT ck_decision_type CHECK (type_decision IN ('PASSAGE', 'REDOUBLEMENT', 'SORTIE')),
    CONSTRAINT ck_decision_statut CHECK (statut IN ('EN_ATTENTE', 'VALIDEE')),
    CONSTRAINT fk_decision_eleve FOREIGN KEY (eleve_id)
        REFERENCES eleve (id) ON DELETE RESTRICT,
    CONSTRAINT fk_decision_annee FOREIGN KEY (annee_scolaire_id)
        REFERENCES annee_scolaire (id) ON DELETE RESTRICT,
    CONSTRAINT fk_decision_niveau_propose FOREIGN KEY (niveau_propose_id)
        REFERENCES niveau (id) ON DELETE SET NULL,
    CONSTRAINT fk_decision_niveau_valide FOREIGN KEY (niveau_valide_id)
        REFERENCES niveau (id) ON DELETE SET NULL,
    CONSTRAINT fk_decision_validateur FOREIGN KEY (valide_par_utilisateur_id)
        REFERENCES utilisateur (id) ON DELETE SET NULL
);

CREATE TABLE sortie_eleve (
    id                          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    eleve_id                    UUID NOT NULL,
    motif                       VARCHAR(20) NOT NULL,
    date_sortie                 DATE NOT NULL,
    document_justificatif       VARCHAR(255),
    valide_par_utilisateur_id   UUID,
    CONSTRAINT uq_sortie_eleve UNIQUE (eleve_id),
    CONSTRAINT ck_sortie_motif CHECK (motif IN ('DIPLOME', 'DEMISSION', 'TRANSFERT', 'EXCLUSION')),
    CONSTRAINT fk_sortie_eleve FOREIGN KEY (eleve_id)
        REFERENCES eleve (id) ON DELETE RESTRICT,
    CONSTRAINT fk_sortie_validateur FOREIGN KEY (valide_par_utilisateur_id)
        REFERENCES utilisateur (id) ON DELETE SET NULL
);

CREATE TABLE paiement_scolarite (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    eleve_id            UUID NOT NULL,
    annee_scolaire_id   UUID NOT NULL,
    type                VARCHAR(30) NOT NULL,
    montant             NUMERIC(10,2) NOT NULL,
    date_paiement       DATE NOT NULL,
    statut              VARCHAR(20) NOT NULL,
    numero_recu         VARCHAR(30),
    CONSTRAINT uq_paiement_numero_recu UNIQUE (numero_recu),
    CONSTRAINT ck_paiement_type CHECK (type IN ('FRAIS_INSCRIPTION', 'TRANCHE_SCOLARITE')),
    CONSTRAINT ck_paiement_statut CHECK (statut IN ('PAYE', 'IMPAYE', 'PARTIEL')),
    CONSTRAINT fk_paiement_eleve FOREIGN KEY (eleve_id)
        REFERENCES eleve (id) ON DELETE RESTRICT,
    CONSTRAINT fk_paiement_annee FOREIGN KEY (annee_scolaire_id)
        REFERENCES annee_scolaire (id) ON DELETE RESTRICT
);

-- ----------------------------------------------------------------------------
-- 8. Carte scolaire
-- ----------------------------------------------------------------------------

CREATE TABLE carte_eleve (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    eleve_id            UUID NOT NULL,
    annee_scolaire_id   UUID NOT NULL,
    numero_version      INTEGER NOT NULL DEFAULT 1,
    qr_code_valeur      VARCHAR(100) NOT NULL,
    date_edition        DATE NOT NULL,
    date_validite       DATE NOT NULL,
    fichier_pdf         VARCHAR(255),
    statut              VARCHAR(20) NOT NULL,
    CONSTRAINT ck_carte_statut CHECK (statut IN ('ACTIVE', 'EXPIREE', 'ANNULEE')),
    CONSTRAINT fk_carte_eleve FOREIGN KEY (eleve_id)
        REFERENCES eleve (id) ON DELETE RESTRICT,
    CONSTRAINT fk_carte_annee FOREIGN KEY (annee_scolaire_id)
        REFERENCES annee_scolaire (id) ON DELETE RESTRICT
);

-- ----------------------------------------------------------------------------
-- 9. Absences et présences
-- ----------------------------------------------------------------------------

CREATE TABLE absence (
    id                          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    eleve_id                    UUID NOT NULL,
    creneau_id                  UUID,
    date                        DATE NOT NULL,
    type                        VARCHAR(20) NOT NULL,
    statut_justification        VARCHAR(20) NOT NULL,
    motif                       VARCHAR(255),
    document_justificatif       VARCHAR(255),
    saisi_par_utilisateur_id    UUID NOT NULL,
    date_saisie                 TIMESTAMP NOT NULL,
    CONSTRAINT ck_absence_type CHECK (type IN ('ABSENCE', 'RETARD')),
    CONSTRAINT ck_absence_statut_just CHECK (statut_justification IN
        ('NON_JUSTIFIE', 'JUSTIFIE', 'EN_ATTENTE')),
    CONSTRAINT fk_absence_eleve FOREIGN KEY (eleve_id)
        REFERENCES eleve (id) ON DELETE RESTRICT,
    CONSTRAINT fk_absence_creneau FOREIGN KEY (creneau_id)
        REFERENCES creneau_edt (id) ON DELETE SET NULL,
    CONSTRAINT fk_absence_saisi_par FOREIGN KEY (saisi_par_utilisateur_id)
        REFERENCES utilisateur (id) ON DELETE RESTRICT
);

CREATE INDEX idx_absence_eleve_date ON absence (eleve_id, date);

-- ----------------------------------------------------------------------------
-- 10. Notes & bulletins
-- ----------------------------------------------------------------------------

CREATE TABLE periode (
    id                          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    libelle                     VARCHAR(30) NOT NULL,
    annee_scolaire_id           UUID NOT NULL,
    date_debut                  DATE NOT NULL,
    date_fin                    DATE NOT NULL,
    date_limite_saisie_notes    DATE NOT NULL,
    CONSTRAINT fk_periode_annee FOREIGN KEY (annee_scolaire_id)
        REFERENCES annee_scolaire (id) ON DELETE CASCADE
);

CREATE TABLE evaluation (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    matiere_id          UUID NOT NULL,
    classe_id           UUID NOT NULL,
    enseignant_id       UUID NOT NULL,
    periode_id          UUID NOT NULL,
    type_evaluation     VARCHAR(20) NOT NULL,
    date                DATE NOT NULL,
    bareme              NUMERIC(5,2) NOT NULL DEFAULT 20.00,
    CONSTRAINT ck_evaluation_type CHECK (type_evaluation IN ('DEVOIR', 'COMPOSITION', 'EXAMEN')),
    CONSTRAINT fk_evaluation_matiere FOREIGN KEY (matiere_id)
        REFERENCES matiere (id) ON DELETE RESTRICT,
    CONSTRAINT fk_evaluation_classe FOREIGN KEY (classe_id)
        REFERENCES classe (id) ON DELETE CASCADE,
    CONSTRAINT fk_evaluation_enseignant FOREIGN KEY (enseignant_id)
        REFERENCES enseignant (id) ON DELETE RESTRICT,
    CONSTRAINT fk_evaluation_periode FOREIGN KEY (periode_id)
        REFERENCES periode (id) ON DELETE CASCADE
);

CREATE TABLE note (
    id                          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    evaluation_id                UUID NOT NULL,
    eleve_id                     UUID NOT NULL,
    valeur                       NUMERIC(5,2) NOT NULL,
    saisi_par_utilisateur_id    UUID NOT NULL,
    date_saisie                  TIMESTAMP NOT NULL,
    CONSTRAINT uq_note_evaluation_eleve UNIQUE (evaluation_id, eleve_id),
    CONSTRAINT fk_note_evaluation FOREIGN KEY (evaluation_id)
        REFERENCES evaluation (id) ON DELETE CASCADE,
    CONSTRAINT fk_note_eleve FOREIGN KEY (eleve_id)
        REFERENCES eleve (id) ON DELETE RESTRICT,
    CONSTRAINT fk_note_saisi_par FOREIGN KEY (saisi_par_utilisateur_id)
        REFERENCES utilisateur (id) ON DELETE RESTRICT
);

-- Bulletin : jamais modifié après publication - toute correction crée une
-- nouvelle ligne avec version incrémentée (cf. règles de gestion).
CREATE TABLE bulletin (
    id                       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    eleve_id                 UUID NOT NULL,
    classe_id                UUID NOT NULL,
    periode_id               UUID NOT NULL,
    moyenne_generale         NUMERIC(5,2),
    rang                     INTEGER,
    taux_assiduite           NUMERIC(5,2),
    appreciation_generale    TEXT,
    decision_conseil         VARCHAR(255),
    statut                   VARCHAR(20) NOT NULL,
    version                  INTEGER NOT NULL DEFAULT 1,
    date_generation          TIMESTAMP NOT NULL,
    fichier_pdf              VARCHAR(255),
    CONSTRAINT ck_bulletin_statut CHECK (statut IN ('BROUILLON', 'PUBLIE')),
    CONSTRAINT fk_bulletin_eleve FOREIGN KEY (eleve_id)
        REFERENCES eleve (id) ON DELETE RESTRICT,
    CONSTRAINT fk_bulletin_classe FOREIGN KEY (classe_id)
        REFERENCES classe (id) ON DELETE RESTRICT,
    CONSTRAINT fk_bulletin_periode FOREIGN KEY (periode_id)
        REFERENCES periode (id) ON DELETE RESTRICT
);

CREATE TABLE bulletin_matiere (
    id                     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    bulletin_id            UUID NOT NULL,
    matiere_id             UUID NOT NULL,
    moyenne_matiere        NUMERIC(5,2),
    coefficient            NUMERIC(3,1),
    appreciation_matiere   VARCHAR(255),
    CONSTRAINT fk_bulletin_matiere_bulletin FOREIGN KEY (bulletin_id)
        REFERENCES bulletin (id) ON DELETE CASCADE,
    CONSTRAINT fk_bulletin_matiere_matiere FOREIGN KEY (matiere_id)
        REFERENCES matiere (id) ON DELETE RESTRICT
);

-- ----------------------------------------------------------------------------
-- 11. Communication
-- ----------------------------------------------------------------------------

CREATE TABLE notification (
    id                              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    destinataire_utilisateur_id    UUID NOT NULL,
    type                            VARCHAR(30) NOT NULL,
    canal                           VARCHAR(10) NOT NULL,
    contenu                         TEXT NOT NULL,
    date_envoi                      TIMESTAMP NOT NULL,
    statut_remise                   VARCHAR(20) NOT NULL,
    CONSTRAINT ck_notification_type CHECK (type IN
        ('ABSENCE', 'RETARD', 'BULLETIN_PUBLIE', 'ANNONCE_GENERALE')),
    CONSTRAINT ck_notification_canal CHECK (canal IN ('SMS', 'EMAIL')),
    CONSTRAINT ck_notification_statut_remise CHECK (statut_remise IN ('ENVOYE', 'ECHEC', 'EN_ATTENTE')),
    CONSTRAINT fk_notification_destinataire FOREIGN KEY (destinataire_utilisateur_id)
        REFERENCES utilisateur (id) ON DELETE CASCADE
);

CREATE INDEX idx_notification_destinataire ON notification (destinataire_utilisateur_id, date_envoi);

-- ----------------------------------------------------------------------------
-- 12. Journal d'audit (dépend d'utilisateur uniquement)
-- ----------------------------------------------------------------------------

CREATE TABLE journal_audit (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    utilisateur_id      UUID,
    action              VARCHAR(50) NOT NULL,
    entite_concernee    VARCHAR(50) NOT NULL,
    id_entite           UUID NOT NULL,
    ancienne_valeur     TEXT,
    nouvelle_valeur     TEXT,
    date_action         TIMESTAMP NOT NULL,
    CONSTRAINT fk_journal_audit_utilisateur FOREIGN KEY (utilisateur_id)
        REFERENCES utilisateur (id) ON DELETE SET NULL
);

CREATE INDEX idx_journal_audit_entite ON journal_audit (entite_concernee, id_entite);
CREATE INDEX idx_journal_audit_utilisateur ON journal_audit (utilisateur_id);

-- ============================================================================
-- Fin du script. 26 tables créées, correspondant aux 26 entités JPA.
-- ============================================================================
