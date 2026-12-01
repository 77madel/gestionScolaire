-- ----------------------------------------------------------------------------
-- Espace élève "Mes cours" façon e-learning : un Cours (par matière/classe/année,
-- déposé par un enseignant) contient une arborescence de Chapitre (avec sous-
-- chapitres via chapitre_parent_id), chaque chapitre contenant des Support
-- (PDF, vidéo, lien, document, exercice).
-- ----------------------------------------------------------------------------
CREATE TABLE cours (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    titre               VARCHAR(255) NOT NULL,
    description         TEXT,
    matiere_id          UUID NOT NULL,
    classe_id           UUID NOT NULL,
    enseignant_id       UUID NOT NULL,
    annee_scolaire_id   UUID NOT NULL,
    date_creation       TIMESTAMP NOT NULL,
    actif               BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT fk_cours_matiere FOREIGN KEY (matiere_id) REFERENCES matiere (id),
    CONSTRAINT fk_cours_classe FOREIGN KEY (classe_id) REFERENCES classe (id),
    CONSTRAINT fk_cours_enseignant FOREIGN KEY (enseignant_id) REFERENCES enseignant (id),
    CONSTRAINT fk_cours_annee_scolaire FOREIGN KEY (annee_scolaire_id) REFERENCES annee_scolaire (id)
);

CREATE INDEX idx_cours_classe_annee ON cours (classe_id, annee_scolaire_id);
CREATE INDEX idx_cours_enseignant ON cours (enseignant_id);

CREATE TABLE chapitre (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    titre                   VARCHAR(255) NOT NULL,
    ordre                   INTEGER NOT NULL,
    cours_id                UUID NOT NULL,
    chapitre_parent_id      UUID,
    CONSTRAINT fk_chapitre_cours FOREIGN KEY (cours_id) REFERENCES cours (id) ON DELETE CASCADE,
    CONSTRAINT fk_chapitre_parent FOREIGN KEY (chapitre_parent_id) REFERENCES chapitre (id) ON DELETE CASCADE
);

CREATE INDEX idx_chapitre_cours ON chapitre (cours_id);
CREATE INDEX idx_chapitre_parent ON chapitre (chapitre_parent_id);

CREATE TABLE support (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    titre                   VARCHAR(255) NOT NULL,
    type                    VARCHAR(20) NOT NULL,
    url_ou_fichier          VARCHAR(500) NOT NULL,
    nom_fichier_original    VARCHAR(255),
    ordre                   INTEGER NOT NULL,
    chapitre_id             UUID NOT NULL,
    date_ajout              TIMESTAMP NOT NULL,
    CONSTRAINT ck_support_type CHECK (type IN ('PDF', 'VIDEO', 'LIEN', 'DOCUMENT', 'EXERCICE')),
    CONSTRAINT fk_support_chapitre FOREIGN KEY (chapitre_id) REFERENCES chapitre (id) ON DELETE CASCADE
);

CREATE INDEX idx_support_chapitre ON support (chapitre_id);

-- ----------------------------------------------------------------------------
-- Données de test (3 cours, 2-3 chapitres chacun, quelques supports) sur les
-- données seed existantes (classe L1-A, enseignant Moussa Kone, année active).
-- ----------------------------------------------------------------------------
INSERT INTO cours (id, titre, description, matiere_id, classe_id, enseignant_id, annee_scolaire_id, date_creation, actif) VALUES
    ('c00f5000-0000-0000-0000-000000000001', 'Mathématiques - Trimestre 1',
     'Algèbre et géométrie de base : équations, fractions, figures planes.',
     '20000000-0000-0000-0000-000000000001', 'c1a55e00-0000-0000-0000-000000000001',
     'e0000000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-000000000001', now(), TRUE),
    ('c00f5000-0000-0000-0000-000000000002', 'Français - Grammaire et expression',
     'Conjugaison, analyse de texte et expression écrite.',
     '20000000-0000-0000-0000-000000000002', 'c1a55e00-0000-0000-0000-000000000001',
     'e0000000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-000000000001', now(), TRUE),
    ('c00f5000-0000-0000-0000-000000000003', 'Informatique - Introduction à la programmation',
     'Algorithmique de base et premiers programmes.',
     '20000000-0000-0000-0000-000000000003', 'c1a55e00-0000-0000-0000-000000000001',
     'e0000000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-000000000001', now(), TRUE);

INSERT INTO chapitre (id, titre, ordre, cours_id, chapitre_parent_id) VALUES
    ('c4ac1000-0000-0000-0000-000000000001', 'Chapitre 1 - Les fractions', 1, 'c00f5000-0000-0000-0000-000000000001', NULL),
    ('c4ac1000-0000-0000-0000-000000000002', 'Chapitre 2 - Les équations', 2, 'c00f5000-0000-0000-0000-000000000001', NULL),
    ('c4ac1000-0000-0000-0000-000000000003', 'Chapitre 3 - Géométrie', 3, 'c00f5000-0000-0000-0000-000000000001', NULL),
    ('c4ac1000-0000-0000-0000-000000000004', 'Chapitre 1 - La conjugaison', 1, 'c00f5000-0000-0000-0000-000000000002', NULL),
    ('c4ac1000-0000-0000-0000-000000000005', 'Chapitre 2 - Analyse de texte', 2, 'c00f5000-0000-0000-0000-000000000002', NULL),
    ('c4ac1000-0000-0000-0000-000000000006', 'Chapitre 1 - Algorithmique', 1, 'c00f5000-0000-0000-0000-000000000003', NULL),
    ('c4ac1000-0000-0000-0000-000000000007', 'Chapitre 2 - Premiers programmes', 2, 'c00f5000-0000-0000-0000-000000000003', NULL),
    -- Sous-chapitre, pour démontrer l'arborescence par dossiers.
    ('c4ac1000-0000-0000-0000-000000000008', 'Fractions équivalentes', 1, 'c00f5000-0000-0000-0000-000000000001', 'c4ac1000-0000-0000-0000-000000000001');

INSERT INTO support (id, titre, type, url_ou_fichier, nom_fichier_original, ordre, chapitre_id, date_ajout) VALUES
    ('54bb0000-0000-0000-0000-000000000001', 'Cours - Les fractions', 'PDF', 'supports-cours/seed-fractions.pdf', 'fractions.pdf', 1, 'c4ac1000-0000-0000-0000-000000000001', now()),
    ('54bb0000-0000-0000-0000-000000000002', 'Exercices - Les fractions', 'EXERCICE', 'supports-cours/seed-exercices-fractions.pdf', 'exercices-fractions.pdf', 2, 'c4ac1000-0000-0000-0000-000000000001', now()),
    ('54bb0000-0000-0000-0000-000000000003', 'Vidéo - Simplifier une fraction', 'VIDEO', 'https://www.youtube.com/watch?v=exemple-fractions', NULL, 1, 'c4ac1000-0000-0000-0000-000000000008', now()),
    ('54bb0000-0000-0000-0000-000000000004', 'Cours - Les équations du premier degré', 'PDF', 'supports-cours/seed-equations.pdf', 'equations.pdf', 1, 'c4ac1000-0000-0000-0000-000000000002', now()),
    ('54bb0000-0000-0000-0000-000000000005', 'Site - Exercices interactifs', 'LIEN', 'https://exemple-exercices.test/equations', NULL, 2, 'c4ac1000-0000-0000-0000-000000000002', now()),
    ('54bb0000-0000-0000-0000-000000000006', 'Cours - La conjugaison au présent', 'PDF', 'supports-cours/seed-conjugaison.pdf', 'conjugaison.pdf', 1, 'c4ac1000-0000-0000-0000-000000000004', now()),
    ('54bb0000-0000-0000-0000-000000000007', 'Document - Fiche méthode analyse de texte', 'DOCUMENT', 'supports-cours/seed-methode-analyse.docx', 'methode-analyse.docx', 1, 'c4ac1000-0000-0000-0000-000000000005', now()),
    ('54bb0000-0000-0000-0000-000000000008', 'Cours - Notions d''algorithmique', 'PDF', 'supports-cours/seed-algo.pdf', 'algorithmique.pdf', 1, 'c4ac1000-0000-0000-0000-000000000006', now());
