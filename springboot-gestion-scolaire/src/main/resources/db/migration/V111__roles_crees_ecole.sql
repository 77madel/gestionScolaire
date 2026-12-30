-- Écoles : la direction crée ses propres rôles et choisit leurs droits.
-- base : type de compte dont le rôle est parti ; il décide de l'accueil et de ce que SecurityConfig ouvre par défaut.
CREATE TABLE ecole_role (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement(id),
    base VARCHAR(30) NOT NULL CHECK (base IN ('SECRETARIAT', 'RESPONSABLE_PEDAGOGIQUE', 'SURVEILLANCE', 'ECONOME')),
    nom VARCHAR(60) NOT NULL,
    droits TEXT NOT NULL
);
CREATE UNIQUE INDEX uq_ecole_role_nom ON ecole_role (etablissement_id, lower(nom));

-- principal : remplace les droits du type de compte ; sinon, le rôle s'ajoute à celui du compte.
CREATE TABLE ecole_role_cree_compte (
    id UUID PRIMARY KEY,
    etablissement_id UUID NOT NULL REFERENCES etablissement(id),
    utilisateur_id UUID NOT NULL REFERENCES utilisateur(id),
    role_id UUID NOT NULL REFERENCES ecole_role(id),
    principal BOOLEAN NOT NULL,
    UNIQUE (utilisateur_id, role_id)
);
CREATE UNIQUE INDEX uq_ecole_role_cree_principal ON ecole_role_cree_compte (utilisateur_id) WHERE principal;
CREATE INDEX idx_ecole_role_cree_role ON ecole_role_cree_compte (role_id);
