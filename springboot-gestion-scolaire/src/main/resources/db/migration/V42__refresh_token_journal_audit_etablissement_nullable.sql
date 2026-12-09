-- Suite de V41 : depuis que Utilisateur.etablissement_id peut être NULL pour SUPER_ADMIN, toute
-- ligne créée pendant une session SUPER_ADMIN (connexion, audit, demande de réinitialisation de
-- mot de passe) doit pouvoir elle aussi être sans établissement - sinon l'insertion échoue sur la
-- contrainte NOT NULL de ces tables dès que ce rôle se connecte. Cf. RefreshToken.java,
-- JournalAudit.java, TokenReinitialisationMotDePasse.java (@AttributeOverride correspondants).
ALTER TABLE refresh_token ALTER COLUMN etablissement_id DROP NOT NULL;
ALTER TABLE journal_audit ALTER COLUMN etablissement_id DROP NOT NULL;
ALTER TABLE token_reinitialisation_mot_de_passe ALTER COLUMN etablissement_id DROP NOT NULL;
