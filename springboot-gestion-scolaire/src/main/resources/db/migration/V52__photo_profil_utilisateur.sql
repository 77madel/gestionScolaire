-- Photo de profil, modifiable par l'utilisateur lui-même depuis "Mon compte" - cf. signalement
-- "l'utilisateur doit pouvoir modifier la photo de son profil".
ALTER TABLE utilisateur ADD COLUMN photo VARCHAR(255);
