-- Examens, passage et orientation (cahier V2, § 4.13, 4.5 EDT-11, automatismes 15, 16 et 21).

-- Résultats officiels : CAP et BT en plus, candidat absent, mention.
ALTER TABLE resultat_examen DROP CONSTRAINT ck_resultat_examen_examen;
ALTER TABLE resultat_examen ADD CONSTRAINT ck_resultat_examen_examen CHECK (examen IN ('DEF', 'BAC', 'CAP', 'BT'));
ALTER TABLE resultat_examen DROP CONSTRAINT ck_resultat_examen_resultat;
ALTER TABLE resultat_examen ADD CONSTRAINT ck_resultat_examen_resultat CHECK (resultat IN ('ADMIS', 'AJOURNE', 'ABSENT'));
ALTER TABLE resultat_examen ADD COLUMN mention VARCHAR(30);

-- Un examen national, un examen blanc ou des compositions, avec les classes qui les passent.
CREATE TABLE session_examen (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    etablissement_id     UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    annee_scolaire_id    UUID NOT NULL REFERENCES annee_scolaire (id) ON DELETE CASCADE,
    type                 VARCHAR(12) NOT NULL CHECK (type IN ('DEF', 'BAC', 'CAP', 'BT', 'BLANC', 'COMPOSITION')),
    libelle              VARCHAR(100) NOT NULL,
    date_debut           DATE,
    date_fin             DATE,
    date_limite_dossiers DATE,
    centre               VARCHAR(150),
    dernier_rappel       INTEGER,
    publiee_le           TIMESTAMP,
    anonymat_leve_le     TIMESTAMP,
    CONSTRAINT ck_session_examen_dates CHECK (date_fin >= date_debut)
);
CREATE INDEX idx_session_examen_annee ON session_examen (etablissement_id, annee_scolaire_id);

CREATE TABLE session_examen_classe (
    session_id UUID NOT NULL REFERENCES session_examen (id) ON DELETE CASCADE,
    classe_id  UUID NOT NULL REFERENCES classe (id) ON DELETE CASCADE,
    PRIMARY KEY (session_id, classe_id)
);

-- Un dossier n'est jamais bloqué par un impayé. identite_verifiee garde ce qui a été comparé à l'acte de naissance : si la fiche change, c'est à refaire.
CREATE TABLE candidature_examen (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    etablissement_id    UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    session_id          UUID NOT NULL REFERENCES session_examen (id) ON DELETE CASCADE,
    eleve_id            UUID NOT NULL REFERENCES eleve (id) ON DELETE CASCADE,
    classe_id           UUID NOT NULL REFERENCES classe (id) ON DELETE CASCADE,
    filiere_id          UUID REFERENCES filiere (id) ON DELETE SET NULL,
    numero_place        VARCHAR(20),
    centre              VARCHAR(150),
    identite_verifiee   VARCHAR(500),
    identite_verifiee_par_id UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    identite_verifiee_le TIMESTAMP,
    remarque            VARCHAR(255),
    transmis_le         DATE,
    salle_id            UUID REFERENCES salle (id) ON DELETE SET NULL,
    place               INTEGER,
    code_anonymat       VARCHAR(10),
    CONSTRAINT uq_candidature_examen UNIQUE (session_id, eleve_id),
    CONSTRAINT uq_candidature_code UNIQUE (session_id, code_anonymat)
);
CREATE INDEX idx_candidature_eleve ON candidature_examen (eleve_id);

-- Ce que chaque examen demande dans le dossier, et la liste à envoyer.
CREATE TABLE modele_examen (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    etablissement_id   UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    type               VARCHAR(12) NOT NULL,
    titre              VARCHAR(200) NOT NULL,
    pieces             VARCHAR(300) NOT NULL DEFAULT '',
    photo              BOOLEAN NOT NULL DEFAULT TRUE,
    parents            BOOLEAN NOT NULL DEFAULT FALSE,
    matricule_officiel BOOLEAN NOT NULL DEFAULT FALSE,
    colonnes           TEXT NOT NULL,
    CONSTRAINT uq_modele_examen UNIQUE (etablissement_id, type)
);

-- niveau et filière vides : toute la session passe cette épreuve.
CREATE TABLE epreuve_examen (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    session_id       UUID NOT NULL REFERENCES session_examen (id) ON DELETE CASCADE,
    matiere_id       UUID NOT NULL REFERENCES matiere (id) ON DELETE CASCADE,
    niveau_id        UUID REFERENCES niveau (id) ON DELETE CASCADE,
    filiere_id       UUID REFERENCES filiere (id) ON DELETE CASCADE,
    jour             DATE NOT NULL,
    heure_debut      TIME NOT NULL,
    heure_fin        TIME NOT NULL,
    coefficient      NUMERIC(4, 1) NOT NULL DEFAULT 1 CHECK (coefficient > 0),
    bareme           NUMERIC(5, 2) NOT NULL DEFAULT 20 CHECK (bareme > 0),
    correcteur_id    UUID REFERENCES enseignant (id) ON DELETE SET NULL,
    notes_rendues_le TIMESTAMP,
    CONSTRAINT ck_epreuve_examen_heures CHECK (heure_fin > heure_debut)
);
CREATE INDEX idx_epreuve_examen_session ON epreuve_examen (session_id);
CREATE INDEX idx_epreuve_examen_jour ON epreuve_examen (etablissement_id, jour);

CREATE TABLE surveillance_examen (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    epreuve_id       UUID NOT NULL REFERENCES epreuve_examen (id) ON DELETE CASCADE,
    salle_id         UUID NOT NULL REFERENCES salle (id) ON DELETE CASCADE,
    enseignant_id    UUID NOT NULL REFERENCES enseignant (id) ON DELETE CASCADE,
    CONSTRAINT uq_surveillance_examen UNIQUE (epreuve_id, enseignant_id)
);

CREATE TABLE note_examen (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    epreuve_id       UUID NOT NULL REFERENCES epreuve_examen (id) ON DELETE CASCADE,
    candidature_id   UUID NOT NULL REFERENCES candidature_examen (id) ON DELETE CASCADE,
    valeur           NUMERIC(5, 2) CHECK (valeur >= 0),
    absent           BOOLEAN NOT NULL DEFAULT FALSE,
    saisi_par_id     UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    saisi_le         TIMESTAMP NOT NULL,
    CONSTRAINT uq_note_examen UNIQUE (epreuve_id, candidature_id),
    CONSTRAINT ck_note_examen CHECK (absent = (valeur IS NULL))
);

-- Décision du conseil : exclusion et réorientation en plus, et ce qui les justifie.
DELETE FROM decision_fin_annee d WHERE d.statut = 'EN_ATTENTE' AND EXISTS (SELECT 1 FROM decision_fin_annee a WHERE a.eleve_id = d.eleve_id AND a.annee_scolaire_id = d.annee_scolaire_id
    AND a.id <> d.id AND (a.statut = 'VALIDEE' OR (coalesce(a.date_proposition, '-infinity'), a.id) > (coalesce(d.date_proposition, '-infinity'), d.id)));
CREATE UNIQUE INDEX uq_decision_en_attente ON decision_fin_annee (eleve_id, annee_scolaire_id) WHERE statut = 'EN_ATTENTE';
ALTER TABLE decision_fin_annee DROP CONSTRAINT ck_decision_type;
ALTER TABLE decision_fin_annee ADD CONSTRAINT ck_decision_type CHECK (type_decision IN ('PASSAGE', 'REDOUBLEMENT', 'REORIENTATION', 'EXCLUSION', 'SORTIE'));
ALTER TABLE decision_fin_annee DROP CONSTRAINT ck_decision_motif_sortie;
ALTER TABLE decision_fin_annee ADD CONSTRAINT ck_decision_motif_sortie CHECK (motif_sortie IN ('DIPLOME', 'DEMISSION', 'TRANSFERT', 'EXCLUSION', 'ORIENTE_LYCEE', 'NON_ADMIS'));
ALTER TABLE sortie_eleve DROP CONSTRAINT ck_sortie_motif;
ALTER TABLE sortie_eleve ADD CONSTRAINT ck_sortie_motif CHECK (motif IN ('DIPLOME', 'DEMISSION', 'TRANSFERT', 'EXCLUSION', 'ORIENTE_LYCEE', 'NON_ADMIS'));
ALTER TABLE decision_fin_annee
    ADD COLUMN proposition          VARCHAR(20) CHECK (proposition IN ('PASSAGE', 'CAS_A_EXAMINER', 'REDOUBLEMENT', 'SORTIE')),
    ADD COLUMN filiere_validee_id   UUID REFERENCES filiere (id) ON DELETE SET NULL,
    ADD COLUMN motif                VARCHAR(255),
    ADD COLUMN famille_entendue_le  DATE,
    ADD COLUMN demande_redoublement BOOLEAN NOT NULL DEFAULT FALSE,
    ADD CONSTRAINT ck_decision_exclusion CHECK (type_decision <> 'EXCLUSION' OR motif IS NOT NULL AND famille_entendue_le IS NOT NULL);

CREATE TABLE reglage_passage (
    etablissement_id  UUID PRIMARY KEY REFERENCES etablissement (id) ON DELETE CASCADE,
    redoublements_max INTEGER NOT NULL DEFAULT 2 CHECK (redoublements_max BETWEEN 1 AND 10),
    voeux_max         INTEGER NOT NULL DEFAULT 3 CHECK (voeux_max BETWEEN 1 AND 6),
    voeux_jusqu_au    DATE
);

CREATE TABLE voeu_orientation (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    inscription_id   UUID NOT NULL REFERENCES inscription (id) ON DELETE CASCADE,
    rang             INTEGER NOT NULL CHECK (rang > 0),
    filiere_id       UUID NOT NULL REFERENCES filiere (id) ON DELETE CASCADE,
    avis             VARCHAR(12) NOT NULL DEFAULT 'EN_ATTENTE' CHECK (avis IN ('EN_ATTENTE', 'FAVORABLE', 'RESERVE', 'DEFAVORABLE')),
    CONSTRAINT uq_voeu_rang UNIQUE (inscription_id, rang) DEFERRABLE INITIALLY DEFERRED,
    CONSTRAINT uq_voeu_filiere UNIQUE (inscription_id, filiere_id) DEFERRABLE INITIALLY DEFERRED
);

-- Devenir d'un ancien élève. La ligne n'existe qu'avec son accord ; l'accord retiré, elle est effacée.
CREATE TABLE suivi_ancien (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    eleve_id         UUID NOT NULL UNIQUE REFERENCES eleve (id) ON DELETE CASCADE,
    accord_le        DATE NOT NULL,
    accord_par       VARCHAR(150) NOT NULL,
    situation        VARCHAR(12) NOT NULL CHECK (situation IN ('ETUDES', 'FORMATION', 'EMPLOI', 'RECHERCHE', 'AUTRE')),
    details          VARCHAR(255),
    telephone        VARCHAR(30),
    email            VARCHAR(150),
    maj_le           DATE NOT NULL
);

-- Réinscription préparée par l'école et annoncée à la famille.
ALTER TABLE inscription ADD COLUMN reinscription_annoncee_le TIMESTAMP;
