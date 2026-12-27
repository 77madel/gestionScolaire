-- Espace université : tableaux de bord et états statistiques (EF-PIL-01 à 08).

-- Nationalité tenue par la scolarité ; à défaut, celle de la candidature.
CREATE TABLE univ_etat_civil (
    eleve_id         UUID        NOT NULL,
    etablissement_id UUID        NOT NULL,
    nationalite      VARCHAR(60) NOT NULL,
    CONSTRAINT pk_univ_etat_civil PRIMARY KEY (eleve_id),
    CONSTRAINT fk_univ_etat_civil_eleve FOREIGN KEY (eleve_id) REFERENCES eleve (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_etat_civil_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);

-- Heures et jours d'ouverture : ce que l'université appelle une salle occupée à 100 %.
CREATE TABLE univ_reglage_statistique (
    etablissement_id UUID        NOT NULL,
    ouverture        TIME        NOT NULL,
    fermeture        TIME        NOT NULL,
    -- Durée d'un créneau, en minutes.
    creneau          INTEGER     NOT NULL,
    -- Jours ouverts, de 1 (lundi) à 7 (dimanche), séparés par des virgules.
    jours            VARCHAR(20) NOT NULL,
    CONSTRAINT pk_univ_reglage_statistique PRIMARY KEY (etablissement_id),
    CONSTRAINT ck_univ_reglage_statistique CHECK (fermeture > ouverture AND creneau BETWEEN 30 AND 480 AND jours <> ''),
    CONSTRAINT fk_univ_reglage_statistique_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);

-- État demandé par la tutelle : l'université choisit son titre, son en-tête, ses lignes et ses colonnes.
CREATE TABLE univ_modele_etat (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    titre            VARCHAR(150) NOT NULL,
    entete           VARCHAR(500),
    lignes           VARCHAR(20)  NOT NULL,
    sous_lignes      VARCHAR(20),
    colonnes         VARCHAR(20)  NOT NULL,
    -- Absente : toute l'université.
    unite_id         UUID,
    CONSTRAINT pk_univ_modele_etat PRIMARY KEY (id),
    CONSTRAINT fk_univ_modele_etat_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_modele_etat_unite FOREIGN KEY (unite_id) REFERENCES univ_unite (id) ON DELETE CASCADE
);
