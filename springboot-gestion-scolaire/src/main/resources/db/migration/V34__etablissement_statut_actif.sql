-- Écran plateforme SUPER_ADMIN : liste/activation/désactivation des établissements.
-- Un établissement désactivé bloque la connexion de tous ses comptes (cf. CustomUserDetailsService).

ALTER TABLE etablissement ADD COLUMN statut_actif BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE etablissement ADD COLUMN date_creation TIMESTAMP NOT NULL DEFAULT now();
