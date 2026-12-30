-- Ajoute des notes au lycée de démonstration, après ecoles.sql. N'efface et ne change rien : une note déjà là reste comme elle est.
--   1. Trimestre fini : la composition qui manquait est ajoutée, avec une note pour chaque élève.
--   2. Trimestre en cours : un devoir dans chaque matière de chaque classe, noté pour dix élèves. Les autres restent à saisir.
SET client_encoding = 'UTF8';

DO $notes$
DECLARE
    lycee   CONSTANT uuid := 'dddd0000-0000-0000-0000-0000000ec003';
    adresse inet := inet_server_addr();
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname IN ('neon_superuser', 'rds_superuser', 'cloudsqlsuperuser', 'azure_pg_admin', 'supabase_admin'))
        OR NOT (adresse IS NULL OR adresse <<= '127.0.0.0/8' OR adresse = '::1' OR adresse <<= '10.0.0.0/8'
                OR adresse <<= '172.16.0.0/12' OR adresse <<= '192.168.0.0/16') THEN
        RAISE EXCEPTION 'Cette base est en ligne : les données de test ne vont que dans une base locale. Rien n''a été modifié.';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM etablissement WHERE id = lycee) THEN
        RAISE EXCEPTION 'Le lycée de démonstration n''existe pas : lancez d''abord ecoles.sql. Rien n''a été modifié.';
    END IF;

    INSERT INTO evaluation (matiere_id, classe_id, enseignant_id, periode_id, type_evaluation, libelle, date, bareme, coefficient, etablissement_id)
    SELECT a.matiere_id, a.classe_id, a.enseignant_id, p.id, x.type, x.libelle, x.le, 20, 1, lycee
    FROM affectation_enseignant a JOIN periode p ON p.etablissement_id = lycee AND p.annee_scolaire_id = a.annee_scolaire_id,
         LATERAL (SELECT 'COMPOSITION' AS type, 'Composition' AS libelle, p.date_fin - 12 AS le WHERE p.date_fin < current_date
                  UNION ALL SELECT 'DEVOIR', 'Devoir 1', current_date WHERE current_date BETWEEN p.date_debut AND p.date_fin) x
    WHERE a.etablissement_id = lycee AND NOT EXISTS (SELECT 1 FROM evaluation v WHERE v.classe_id = a.classe_id AND v.matiere_id = a.matiere_id AND v.periode_id = p.id AND v.type_evaluation = x.type);

    -- Autour de la moyenne que l'élève a déjà dans toutes ses matières, au demi-point.
    INSERT INTO note (evaluation_id, eleve_id, statut, valeur, saisi_par_utilisateur_id, date_saisie, etablissement_id)
    SELECT v.id, e.eleve_id, 'NOTE', greatest(2, least(19, round((e.niveau - 3 + ('x' || substr(md5(e.eleve_id::text || v.id), 1, 7))::bit(28)::int % 13 / 2.0) * 2) / 2)),
           coalesce(p.utilisateur_id, (SELECT id FROM utilisateur WHERE login = 'direction.lycee' AND NOT supprime)), now(), lycee
    FROM evaluation v JOIN enseignant p ON p.id = v.enseignant_id JOIN periode t ON t.id = v.periode_id
        JOIN (SELECT i.eleve_id, i.classe_id, row_number() OVER (PARTITION BY i.classe_id ORDER BY l.nom, l.prenom) AS rang, coalesce((SELECT avg(n.valeur) FROM note n WHERE n.eleve_id = i.eleve_id AND n.statut = 'NOTE'), 11) AS niveau
              FROM inscription i JOIN eleve l ON l.id = i.eleve_id WHERE i.etablissement_id = lycee AND i.statut = 'VALIDE' AND l.statut_scolarite <> 'SORTI') e ON e.classe_id = v.classe_id
    WHERE v.etablissement_id = lycee AND (v.type_evaluation = 'COMPOSITION' AND t.date_fin < current_date OR v.type_evaluation = 'DEVOIR' AND v.libelle = 'Devoir 1' AND current_date BETWEEN t.date_debut AND t.date_fin AND e.rang <= 10)
        AND NOT EXISTS (SELECT 1 FROM note n WHERE n.evaluation_id = v.id AND n.eleve_id = e.eleve_id);
END
$notes$;

SELECT p.libelle AS "Trimestre", c.nom AS "Classe", count(DISTINCT v.matiere_id) AS "Matières", count(DISTINCT n.eleve_id) AS "Élèves notés", count(n.id) AS "Notes"
FROM evaluation v JOIN periode p ON p.id = v.periode_id JOIN classe c ON c.id = v.classe_id LEFT JOIN note n ON n.evaluation_id = v.id
WHERE v.etablissement_id = 'dddd0000-0000-0000-0000-0000000ec003' GROUP BY p.date_debut, p.libelle, c.nom ORDER BY p.date_debut, c.nom;
