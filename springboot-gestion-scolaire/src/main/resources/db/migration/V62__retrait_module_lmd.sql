-- Retrait du module université (LMD) de l'étape 8 : les universités auront leur propre
-- application, bâtie sur le même socle. Le type d'établissement « Université » reste disponible.
-- V59 reste dans l'historique Flyway (déjà appliquée sur certaines bases) ; ses tables sont
-- supprimées ici. Une copie du code du module est conservée dans les fichiers du projet (etape-8).
DROP TABLE IF EXISTS lmd_note;
DROP TABLE IF EXISTS lmd_ecue;
DROP TABLE IF EXISTS lmd_ue;
DROP TABLE IF EXISTS lmd_semestre;
DROP TABLE IF EXISTS lmd_parcours_classe;
DROP TABLE IF EXISTS lmd_parcours;
DROP TABLE IF EXISTS lmd_parametres;
