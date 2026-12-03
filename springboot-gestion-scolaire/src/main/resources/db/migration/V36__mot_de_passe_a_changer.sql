-- Un compte créé avec un mot de passe généré automatiquement (cf. UtilisateurServiceImpl.
-- creerAvecMotDePasseGenere) doit en changer dès la première connexion - cf. JwtAuthenticationFilter.

ALTER TABLE utilisateur ADD COLUMN mot_de_passe_a_changer BOOLEAN NOT NULL DEFAULT FALSE;
