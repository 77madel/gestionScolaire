-- SUPER_ADMIN est un rôle plateforme (cf. docs/MULTI_ETABLISSEMENT.md) : son rattachement à un
-- établissement (posé en V32 pour satisfaire la contrainte NOT NULL alors en vigueur) n'a pas de
-- sens métier. Le lien devient facultatif pour cette seule table - cf. Utilisateur.java
-- (@AttributeOverride), aucune autre entité EntiteEtablissement n'est concernée par ce changement.
ALTER TABLE utilisateur ALTER COLUMN etablissement_id DROP NOT NULL;
