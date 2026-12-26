-- Espace université : bibliothèque (EF-BIB-01 à 06).

-- Sans ligne, les règles proposées au départ s'appliquent.
CREATE TABLE univ_reglage_bibliotheque (
    etablissement_id         UUID    NOT NULL,
    quota_etudiant           INTEGER NOT NULL,
    duree_etudiant           INTEGER NOT NULL,
    prolongations_etudiant   INTEGER NOT NULL,
    quota_enseignant         INTEGER NOT NULL,
    duree_enseignant         INTEGER NOT NULL,
    prolongations_enseignant INTEGER NOT NULL,
    -- Réservations en cours par lecteur, et jours pendant lesquels un livre rendu est mis de côté.
    reservations             INTEGER NOT NULL,
    mise_de_cote_jours       INTEGER NOT NULL,
    -- Rappel avant l'échéance, puis relance tous les tant de jours.
    rappel_avant_jours       INTEGER NOT NULL,
    relance_jours            INTEGER NOT NULL,
    -- Un lecteur en retard n'emprunte plus rien.
    retard_bloque            BOOLEAN NOT NULL,
    CONSTRAINT pk_univ_reglage_bibliotheque PRIMARY KEY (etablissement_id),
    CONSTRAINT ck_univ_reglage_bibliotheque_quota CHECK (quota_etudiant BETWEEN 0 AND 50 AND quota_enseignant BETWEEN 0 AND 50),
    CONSTRAINT ck_univ_reglage_bibliotheque_duree CHECK (duree_etudiant BETWEEN 1 AND 365 AND duree_enseignant BETWEEN 1 AND 365),
    CONSTRAINT ck_univ_reglage_bibliotheque_prolongations CHECK (prolongations_etudiant BETWEEN 0 AND 10 AND prolongations_enseignant BETWEEN 0 AND 10),
    CONSTRAINT ck_univ_reglage_bibliotheque_reservations CHECK (reservations BETWEEN 0 AND 20 AND mise_de_cote_jours BETWEEN 1 AND 30),
    CONSTRAINT ck_univ_reglage_bibliotheque_rappels CHECK (rappel_avant_jours BETWEEN 1 AND 30 AND relance_jours BETWEEN 1 AND 60),
    CONSTRAINT fk_univ_reglage_bibliotheque_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE
);

CREATE TABLE univ_ouvrage (
    id               UUID          NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID          NOT NULL,
    genre            VARCHAR(10)   NOT NULL,
    titre            VARCHAR(300)  NOT NULL,
    auteurs          VARCHAR(300)  NOT NULL,
    sujets           VARCHAR(500),
    cote             VARCHAR(50)   NOT NULL,
    editeur          VARCHAR(150),
    annee            INTEGER,
    isbn             VARCHAR(13),
    resume           VARCHAR(3000),
    -- Se consulte à la bibliothèque, ne s'emprunte pas.
    sur_place        BOOLEAN       NOT NULL,
    lien             VARCHAR(500),
    fichier          VARCHAR(255),
    nom_fichier      VARCHAR(255),
    -- Mémoire soutenu dans DoniSo : son fichier et l'accord de l'auteur restent dans univ_memoire.
    memoire_id       UUID,
    diffusion        VARCHAR(15),
    archive          BOOLEAN       NOT NULL,
    -- Titre, auteurs, sujets, cote et ISBN, sans accents ni majuscules.
    recherche        VARCHAR(1500) NOT NULL,
    cree_le          TIMESTAMP     NOT NULL,
    CONSTRAINT pk_univ_ouvrage PRIMARY KEY (id),
    CONSTRAINT uq_univ_ouvrage_memoire UNIQUE (memoire_id),
    CONSTRAINT ck_univ_ouvrage_genre CHECK (genre IN ('LIVRE', 'REVUE', 'MEMOIRE', 'NUMERIQUE')),
    CONSTRAINT ck_univ_ouvrage_annee CHECK (annee BETWEEN 1400 AND 2200),
    CONSTRAINT ck_univ_ouvrage_diffusion CHECK (diffusion IN ('LIBRE', 'SUR_PLACE', 'CONFIDENTIEL')),
    CONSTRAINT ck_univ_ouvrage_accord CHECK ((memoire_id IS NULL) = (diffusion IS NOT NULL) AND (memoire_id IS NULL OR genre = 'MEMOIRE' AND fichier IS NULL)),
    CONSTRAINT ck_univ_ouvrage_fichier CHECK ((fichier IS NULL) = (nom_fichier IS NULL)),
    CONSTRAINT fk_univ_ouvrage_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_ouvrage_memoire FOREIGN KEY (memoire_id) REFERENCES univ_memoire (id)
);
CREATE INDEX idx_univ_ouvrage_titre ON univ_ouvrage (etablissement_id, titre);

CREATE TABLE univ_exemplaire (
    id               UUID        NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID        NOT NULL,
    ouvrage_id       UUID        NOT NULL,
    -- Celui de l'étiquette collée sur le livre.
    code             VARCHAR(40) NOT NULL,
    etat             VARCHAR(10) NOT NULL,
    ajoute_le        TIMESTAMP   NOT NULL,
    CONSTRAINT pk_univ_exemplaire PRIMARY KEY (id),
    CONSTRAINT ck_univ_exemplaire_etat CHECK (etat IN ('EN_SERVICE', 'PERDU', 'RETIRE')),
    CONSTRAINT fk_univ_exemplaire_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_exemplaire_ouvrage FOREIGN KEY (ouvrage_id) REFERENCES univ_ouvrage (id)
);
CREATE UNIQUE INDEX uq_univ_exemplaire_code ON univ_exemplaire (etablissement_id, UPPER(code));
CREATE INDEX idx_univ_exemplaire_ouvrage ON univ_exemplaire (ouvrage_id);

CREATE TABLE univ_pret (
    id               UUID      NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID      NOT NULL,
    exemplaire_id    UUID      NOT NULL,
    eleve_id         UUID,
    enseignant_id    UUID,
    sorti_le         TIMESTAMP NOT NULL,
    sorti_par_id     UUID,
    echeance         DATE      NOT NULL,
    prolongations    INTEGER   NOT NULL,
    -- Dernier message envoyé au lecteur ; vidé à chaque prolongation.
    rappele_le       DATE,
    -- Perdu, le prêt reste ouvert tant que le livre n'est pas retrouvé, remplacé ou payé.
    perdu_le         TIMESTAMP,
    rendu_le         TIMESTAMP,
    rendu_par_id     UUID,
    observation      VARCHAR(500),
    CONSTRAINT pk_univ_pret PRIMARY KEY (id),
    CONSTRAINT ck_univ_pret_lecteur CHECK ((eleve_id IS NULL) <> (enseignant_id IS NULL)),
    CONSTRAINT fk_univ_pret_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_pret_exemplaire FOREIGN KEY (exemplaire_id) REFERENCES univ_exemplaire (id),
    CONSTRAINT fk_univ_pret_eleve FOREIGN KEY (eleve_id) REFERENCES eleve (id),
    CONSTRAINT fk_univ_pret_enseignant FOREIGN KEY (enseignant_id) REFERENCES enseignant (id),
    CONSTRAINT fk_univ_pret_sorti FOREIGN KEY (sorti_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL,
    CONSTRAINT fk_univ_pret_rendu FOREIGN KEY (rendu_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
-- Un exemplaire n'est jamais chez deux lecteurs.
CREATE UNIQUE INDEX uq_univ_pret_ouvert ON univ_pret (exemplaire_id) WHERE rendu_le IS NULL;
CREATE INDEX idx_univ_pret_eleve ON univ_pret (eleve_id);
CREATE INDEX idx_univ_pret_enseignant ON univ_pret (enseignant_id);
CREATE INDEX idx_univ_pret_echeance ON univ_pret (etablissement_id, echeance) WHERE rendu_le IS NULL;

CREATE TABLE univ_reservation (
    id               UUID        NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID        NOT NULL,
    ouvrage_id       UUID        NOT NULL,
    eleve_id         UUID,
    enseignant_id    UUID,
    demandee_le      TIMESTAMP   NOT NULL,
    statut           VARCHAR(10) NOT NULL,
    -- Exemplaire mis de côté, et dernier jour pour venir le prendre.
    exemplaire_id    UUID,
    jusqu_au         DATE,
    CONSTRAINT pk_univ_reservation PRIMARY KEY (id),
    CONSTRAINT ck_univ_reservation_statut CHECK (statut IN ('EN_ATTENTE', 'PRETE', 'SERVIE', 'ANNULEE', 'EXPIREE')),
    CONSTRAINT ck_univ_reservation_lecteur CHECK ((eleve_id IS NULL) <> (enseignant_id IS NULL)),
    CONSTRAINT ck_univ_reservation_prete CHECK (statut <> 'PRETE' OR exemplaire_id IS NOT NULL AND jusqu_au IS NOT NULL),
    CONSTRAINT fk_univ_reservation_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_reservation_ouvrage FOREIGN KEY (ouvrage_id) REFERENCES univ_ouvrage (id),
    CONSTRAINT fk_univ_reservation_exemplaire FOREIGN KEY (exemplaire_id) REFERENCES univ_exemplaire (id),
    CONSTRAINT fk_univ_reservation_eleve FOREIGN KEY (eleve_id) REFERENCES eleve (id),
    CONSTRAINT fk_univ_reservation_enseignant FOREIGN KEY (enseignant_id) REFERENCES enseignant (id)
);
CREATE UNIQUE INDEX uq_univ_reservation_active ON univ_reservation (ouvrage_id, COALESCE(eleve_id, enseignant_id)) WHERE statut IN ('EN_ATTENTE', 'PRETE');
CREATE UNIQUE INDEX uq_univ_reservation_exemplaire ON univ_reservation (exemplaire_id) WHERE statut = 'PRETE';
CREATE INDEX idx_univ_reservation_statut ON univ_reservation (etablissement_id, statut);
