-- Un seul appareil connecté à la fois par compte : chaque connexion crée une nouvelle session
-- (identifiant porté par le JWT, claim "sid") et remplace la précédente. NULL = aucune connexion
-- depuis cette évolution (les jetons sans "sid" restent alors acceptés, cf. JwtAuthenticationFilter).
ALTER TABLE utilisateur ADD COLUMN session_id UUID;
