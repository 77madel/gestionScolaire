-- Écoles : surveillance générale et économe, droits par rôle et par personne, fin d'accès, codes par SMS.
ALTER TABLE utilisateur DROP CONSTRAINT ck_utilisateur_role;
ALTER TABLE utilisateur ADD CONSTRAINT ck_utilisateur_role CHECK (role IN
    ('ADMINISTRATEUR', 'SECRETARIAT', 'RESPONSABLE_PEDAGOGIQUE', 'SURVEILLANCE', 'ECONOME', 'ENSEIGNANT', 'PARENT', 'ELEVE', 'BIBLIOTHECAIRE', 'SUPER_ADMIN'));

-- Dernier jour d'accès, connu d'avance ; vide : pas de fin.
ALTER TABLE utilisateur ADD COLUMN fin_acces DATE;
-- Un code provisoire reçu par SMS ne sert plus après cette date ; vide une fois le mot de passe choisi.
ALTER TABLE utilisateur ADD COLUMN code_provisoire_expire_le TIMESTAMP;

-- Droits d'un rôle quand la direction les a changés ; sans ligne, ceux par défaut.
CREATE TABLE ecole_droits_role (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement(id),
    role VARCHAR(30) NOT NULL,
    droits TEXT NOT NULL,
    UNIQUE (etablissement_id, role)
);

-- Rôles ajoutés à celui du compte.
CREATE TABLE ecole_role_compte (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement(id),
    utilisateur_id UUID NOT NULL REFERENCES utilisateur(id),
    role VARCHAR(30) NOT NULL,
    UNIQUE (utilisateur_id, role)
);

-- Droit ouvert ou fermé à une personne, sans limite ou jusqu'à un jour donné.
CREATE TABLE ecole_droit_compte (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement(id),
    utilisateur_id UUID NOT NULL REFERENCES utilisateur(id),
    droit VARCHAR(40) NOT NULL,
    ouvert BOOLEAN NOT NULL,
    jusqu_au DATE,
    motif VARCHAR(300) NOT NULL,
    accorde_par_id UUID REFERENCES utilisateur(id),
    accorde_le TIMESTAMP NOT NULL,
    UNIQUE (utilisateur_id, droit)
);
CREATE INDEX idx_ecole_droit_compte_etab ON ecole_droit_compte(etablissement_id);

-- Code à usage unique envoyé au téléphone d'un parent. Le numéro se réduit à ses huit derniers chiffres.
CREATE TABLE code_connexion (
    id UUID PRIMARY KEY,
    telephone VARCHAR(8) NOT NULL,
    empreinte VARCHAR(64),
    adresse VARCHAR(45),
    cree_le TIMESTAMP NOT NULL,
    expire_le TIMESTAMP NOT NULL,
    essais INTEGER NOT NULL DEFAULT 0,
    utilise BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE INDEX idx_code_connexion_telephone ON code_connexion(telephone, cree_le);
CREATE INDEX idx_code_connexion_adresse ON code_connexion(adresse, cree_le);
CREATE INDEX idx_tuteur_fin_telephone ON tuteur (RIGHT(REGEXP_REPLACE(telephone, '\D', '', 'g'), 8));
