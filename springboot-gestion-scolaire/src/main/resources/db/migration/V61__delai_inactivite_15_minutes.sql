-- Déconnexion après 3 minutes d'inactivité : trop court, un enseignant pouvait perdre sa saisie
-- de notes. Le délai par défaut passe à 15 minutes (le plan conseille 15 à 30). Les établissements
-- restés sur l'ancienne valeur par défaut (3) passent aussi à 15 ; une autre valeur choisie est conservée.
ALTER TABLE etablissement ALTER COLUMN delai_inactivite_minutes SET DEFAULT 15;
UPDATE etablissement SET delai_inactivite_minutes = 15 WHERE delai_inactivite_minutes = 3;
