-- Écoles : jours sans cours, preuve de l'appel, justificatifs des familles, messages d'absence après un délai de correction.

CREATE TABLE jour_non_travaille (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    annee_scolaire_id UUID NOT NULL REFERENCES annee_scolaire (id) ON DELETE CASCADE,
    debut DATE NOT NULL,
    fin DATE NOT NULL,
    type VARCHAR(20) NOT NULL,
    libelle VARCHAR(100) NOT NULL,
    CONSTRAINT ck_jour_non_travaille CHECK (fin >= debut),
    CONSTRAINT ck_jour_non_travaille_type CHECK (type IN ('FERIE', 'CONGE', 'FETE_MOBILE', 'FERMETURE'))
);
CREATE INDEX idx_jour_non_travaille ON jour_non_travaille (etablissement_id, debut);

CREATE TABLE reglage_absence (
    etablissement_id UUID PRIMARY KEY REFERENCES etablissement (id) ON DELETE CASCADE,
    messages_actifs BOOLEAN NOT NULL,
    messages_retard BOOLEAN NOT NULL,
    delai_correction INTEGER NOT NULL,
    rappels_actifs BOOLEAN NOT NULL,
    rappel_minutes INTEGER NOT NULL,
    signalement_minutes INTEGER NOT NULL,
    demi_journee_cycle1 BOOLEAN NOT NULL,
    decrochage_absences INTEGER NOT NULL,
    decrochage_baisse INTEGER NOT NULL,
    CONSTRAINT ck_reglage_absence CHECK (delai_correction BETWEEN 0 AND 240 AND rappel_minutes BETWEEN 5 AND 120 AND signalement_minutes BETWEEN rappel_minutes AND 240
        AND decrochage_absences BETWEEN 1 AND 100 AND decrochage_baisse BETWEEN 1 AND 20)
);

-- Un appel par cours et par date, ou par demi-journée quand la classe garde le même maître.
CREATE TABLE appel_classe (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    classe_id UUID NOT NULL REFERENCES classe (id) ON DELETE CASCADE,
    creneau_id UUID REFERENCES creneau_edt (id) ON DELETE CASCADE,
    date_appel DATE NOT NULL,
    demi_journee VARCHAR(10) NOT NULL,
    statut VARCHAR(10) NOT NULL,
    fait_par_id UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    -- Heure sur l'appareil ; recu_le est plus tard quand il n'y avait pas de réseau.
    fait_le TIMESTAMP,
    recu_le TIMESTAMP,
    effectif INTEGER,
    version INTEGER NOT NULL,
    rappel_le TIMESTAMP,
    signale_le TIMESTAMP,
    CONSTRAINT ck_appel_classe_statut CHECK (statut IN ('A_FAIRE', 'FAIT')),
    CONSTRAINT ck_appel_classe_fait CHECK (statut <> 'FAIT' OR (fait_le IS NOT NULL AND recu_le IS NOT NULL)),
    CONSTRAINT ck_appel_classe_demi CHECK (demi_journee IN ('MATIN', 'APRES_MIDI'))
);
CREATE UNIQUE INDEX uq_appel_cours ON appel_classe (creneau_id, date_appel) WHERE creneau_id IS NOT NULL;
CREATE UNIQUE INDEX uq_appel_demi_journee ON appel_classe (classe_id, date_appel, demi_journee) WHERE creneau_id IS NULL;
CREATE INDEX idx_appel_classe_date ON appel_classe (etablissement_id, date_appel);

ALTER TABLE absence
    ADD COLUMN appel_id UUID REFERENCES appel_classe (id) ON DELETE SET NULL,
    -- Vide : toute la journée.
    ADD COLUMN demi_journee VARCHAR(10),
    ADD COLUMN minutes_retard INTEGER,
    ADD COLUMN justifie_par_id UUID REFERENCES utilisateur (id) ON DELETE SET NULL,
    ADD COLUMN justifie_le TIMESTAMP,
    ADD COLUMN justificatif_recu_le TIMESTAMP,
    ADD CONSTRAINT ck_absence_demi CHECK (demi_journee IN ('MATIN', 'APRES_MIDI')),
    ADD CONSTRAINT ck_absence_minutes CHECK (minutes_retard BETWEEN 1 AND 240);
ALTER TABLE absence DROP CONSTRAINT ck_absence_type_motif;
ALTER TABLE absence ADD CONSTRAINT ck_absence_type_motif CHECK (type_motif IN ('MALADIE', 'AUTORISATION', 'FAMILIAL', 'SANS_MOTIF'));

UPDATE absence a SET demi_journee = CASE WHEN c.heure_debut < '12:30' THEN 'MATIN' ELSE 'APRES_MIDI' END
FROM creneau_edt c WHERE c.id = a.creneau_id AND a.type IN ('ABSENCE', 'RETARD');

-- Les appels déjà faits avec des absents sont connus ; ceux où tout le monde était là n'ont laissé aucune trace.
INSERT INTO appel_classe (id, etablissement_id, classe_id, creneau_id, date_appel, demi_journee, statut, fait_par_id, fait_le, recu_le, version)
SELECT gen_random_uuid(), x.etablissement_id, x.classe_id, x.creneau_id, x.date, x.demi_journee, 'FAIT', x.saisi_par_utilisateur_id, x.date_saisie, x.date_saisie, 1
FROM (SELECT DISTINCT ON (a.creneau_id, a.date) a.*, c.classe_id FROM absence a JOIN creneau_edt c ON c.id = a.creneau_id
      WHERE a.type IN ('ABSENCE', 'RETARD') AND a.eleve_id IS NOT NULL ORDER BY a.creneau_id, a.date, a.date_saisie) x;
UPDATE absence SET appel_id = p.id
FROM appel_classe p, (SELECT DISTINCT ON (creneau_id, date, eleve_id) id FROM absence WHERE type IN ('ABSENCE', 'RETARD') AND creneau_id IS NOT NULL ORDER BY creneau_id, date, eleve_id, date_saisie) une
WHERE une.id = absence.id AND p.creneau_id = absence.creneau_id AND p.date_appel = absence.date;
CREATE UNIQUE INDEX uq_absence_appel ON absence (appel_id, eleve_id) WHERE appel_id IS NOT NULL;
CREATE INDEX idx_absence_ecole_date ON absence (etablissement_id, date);

-- Un message par responsable, élève et demi-journée : il part après le délai, ou attend l'accord de la surveillance.
CREATE TABLE message_absence (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement (id) ON DELETE CASCADE,
    tuteur_id UUID NOT NULL REFERENCES tuteur (id) ON DELETE CASCADE,
    eleve_id UUID NOT NULL REFERENCES eleve (id) ON DELETE CASCADE,
    date_absence DATE NOT NULL,
    demi_journee VARCHAR(10) NOT NULL,
    contenu VARCHAR(500) NOT NULL,
    prevu_le TIMESTAMP NOT NULL,
    statut VARCHAR(12) NOT NULL,
    envoye_le TIMESTAMP,
    erreur VARCHAR(255),
    CONSTRAINT ck_message_absence_statut CHECK (statut IN ('EN_ATTENTE', 'A_VALIDER', 'ENVOYE', 'ECHEC', 'ANNULE')),
    CONSTRAINT ck_message_absence_demi CHECK (demi_journee IN ('MATIN', 'APRES_MIDI'))
);
CREATE UNIQUE INDEX uq_message_absence ON message_absence (tuteur_id, eleve_id, date_absence, demi_journee) WHERE statut <> 'ANNULE';
CREATE INDEX idx_message_absence_attente ON message_absence (prevu_le) WHERE statut = 'EN_ATTENTE';
