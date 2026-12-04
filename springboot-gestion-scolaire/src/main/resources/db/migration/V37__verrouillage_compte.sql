ALTER TABLE utilisateur ADD COLUMN tentatives_echouees_connexion INT NOT NULL DEFAULT 0;
ALTER TABLE utilisateur ADD COLUMN verrouille_jusqua TIMESTAMP;
