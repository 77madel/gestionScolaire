-- Données de test des écoles : une école primaire, un collège et un lycée de démonstration, avec leurs propres comptes.
--
-- Ne touche à aucun autre établissement. Relancer ce script efface ces trois écoles et les recrée à neuf,
-- avec des dates placées autour du jour courant. Tout est fait en une fois : en cas d'erreur, rien n'est enregistré.
-- Aucun message ne part : ces écoles sont en mode essai, et leurs numéros de téléphone n'existent pas.
-- Lancement : scripts/donnees-test/ecoles.cmd, ou l'outil de requête de pgAdmin sur la base locale.

SET client_encoding = 'UTF8';
SET client_min_messages = warning;

DO $demo$
DECLARE
    -- Mot de passe de tous les comptes : Password123!
    hache       CONSTANT text := '$2b$10$QByaXiYKMFODmuYRgEP4x.jL.DsDKuG1ov7kWvzOQBnPh6wh4rWhC';
    ecoles      CONSTANT uuid[] := ARRAY['dddd0000-0000-0000-0000-0000000ec001', 'dddd0000-0000-0000-0000-0000000ec002', 'dddd0000-0000-0000-0000-0000000ec003']::uuid[];
    adresse     inet := inet_server_addr();
    jour        date := current_date;
    premiere    int := extract(year FROM current_date)::int - CASE WHEN extract(month FROM current_date) >= 9 THEN 0 ELSE 1 END;
    debut_an    date;
    fin_an      date;
    ecole       uuid;
    suffixe     text;
    cycle_nom   text;
    primaire    boolean;
    note_max    int;
    annee       uuid;
    edt         uuid;
    grille      uuid;
    direction   uuid;
    secretaire  uuid;
    surveillant uuid;
    econome     uuid;
    parent      uuid;
    compte      uuid;
    cible       uuid;
    r           record;
    libre       record;
    n           bigint;
    i           int;
    mis         boolean;
    complet     boolean;
    reste       boolean;
    avance      boolean;
    jours       text[] := ARRAY['LUNDI','MARDI','MERCREDI','JEUDI','VENDREDI'];
    noms        text[] := ARRAY['Diallo','Traoré','Coulibaly','Keïta','Diarra','Sidibé','Koné','Touré','Sangaré','Cissé','Doumbia','Maïga','Dembélé','Camara','Sissoko','Kanté','Bagayoko','Sow','Fofana'];
    prenoms_f   text[] := ARRAY['Awa','Fatoumata','Mariam','Aïssata','Kadiatou','Oumou','Rokia','Djénéba','Hawa','Salimata','Nana'];
    prenoms_m   text[] := ARRAY['Moussa','Ibrahim','Seydou','Bakary','Amadou','Cheick','Boubacar','Modibo','Adama','Souleymane','Lassana'];
BEGIN
    -- 1. Jamais dans une base en ligne ---------------------------------------------------------------------------
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname IN ('neon_superuser', 'rds_superuser', 'cloudsqlsuperuser', 'azure_pg_admin', 'supabase_admin'))
        OR NOT (adresse IS NULL OR adresse <<= '127.0.0.0/8' OR adresse = '::1' OR adresse <<= '10.0.0.0/8'
                OR adresse <<= '172.16.0.0/12' OR adresse <<= '192.168.0.0/16') THEN
        RAISE EXCEPTION 'Cette base est en ligne : les données de test ne vont que dans une base locale. Rien n''a été modifié.';
    END IF;
    IF to_regclass('pointage_entree') IS NULL THEN
        RAISE EXCEPTION 'Des tables manquent dans cette base : démarrez DoniSo une fois sur cette base, puis relancez. Rien n''a été modifié.';
    END IF;

    -- 2. Efface les démonstrations précédentes, table par table, jusqu'à ce qu'il n'en reste rien ----------------
    UPDATE etablissement SET annee_scolaire_active_id = NULL WHERE id = ANY (ecoles);
    FOR passage IN 1..15 LOOP
        reste := false;
        avance := false;
        FOR r IN SELECT c.table_name FROM information_schema.columns c JOIN information_schema.tables t USING (table_schema, table_name)
                 WHERE c.table_schema = current_schema() AND c.column_name = 'etablissement_id' AND t.table_type = 'BASE TABLE' LOOP
            BEGIN
                EXECUTE format('DELETE FROM %I WHERE etablissement_id = ANY ($1)', r.table_name) USING ecoles;
                GET DIAGNOSTICS n = ROW_COUNT;
                avance := avance OR n > 0;
            EXCEPTION WHEN foreign_key_violation THEN
                reste := true;
            END;
        END LOOP;
        EXIT WHEN NOT reste OR NOT avance;
    END LOOP;
    IF reste THEN
        RAISE EXCEPTION 'La démonstration précédente ne peut pas être effacée entièrement. Rien n''a été modifié.';
    END IF;
    DELETE FROM etablissement WHERE id = ANY (ecoles);

    -- 3. Ce qui distingue les trois écoles -----------------------------------------------------------------------
    debut_an := make_date(premiere, 10, 1);
    fin_an := make_date(premiere + 1, 6, 30);

    -- Un nombre de 0 à 99, toujours le même pour le même texte : relancer le script redonne la même école.
    EXECUTE $f$CREATE OR REPLACE FUNCTION pg_temp.hasard(texte text) RETURNS int LANGUAGE sql IMMUTABLE AS 'SELECT (''x'' || substr(md5(texte), 1, 7))::bit(28)::int % 100'$f$;

    DROP TABLE IF EXISTS d_niveau, d_filiere, d_classe, d_programme, d_prof, d_lecon, d_eleve;
    CREATE TEMP TABLE d_niveau (pour int, ordre int, libelle text, cycle text, age int, inscription int, scolarite int) ON COMMIT DROP;
    INSERT INTO d_niveau VALUES
        (1,1,'1re année','FONDAMENTAL_1',7,5000,45000),(1,2,'2e année','FONDAMENTAL_1',8,5000,45000),(1,3,'3e année','FONDAMENTAL_1',9,5000,48000),
        (1,4,'4e année','FONDAMENTAL_1',10,5000,48000),(1,5,'5e année','FONDAMENTAL_1',11,5000,51000),(1,6,'6e année','FONDAMENTAL_1',12,5000,54000),
        (2,7,'7e année','FONDAMENTAL_2',13,7500,75000),(2,8,'8e année','FONDAMENTAL_2',14,7500,75000),(2,9,'9e année','FONDAMENTAL_2',15,7500,90000),
        (3,10,'10e année','SECONDAIRE',16,10000,120000),(3,11,'11e année','SECONDAIRE',17,10000,135000),(3,12,'Terminale','SECONDAIRE',18,10000,150000);

    CREATE TEMP TABLE d_filiere (code text, libelle text) ON COMMIT DROP;
    INSERT INTO d_filiere VALUES ('SE','Sciences exactes'),('LL','Langues et littérature'),('SECO','Sciences économiques');

    CREATE TEMP TABLE d_classe (pour int, rang int, nom text, ordre int, filiere text, id uuid DEFAULT gen_random_uuid()) ON COMMIT DROP;
    INSERT INTO d_classe (pour, rang, nom, ordre, filiere) VALUES
        (1,1,'1re A',1,NULL),(1,2,'2e A',2,NULL),(1,3,'3e A',3,NULL),(1,4,'4e A',4,NULL),(1,5,'5e A',5,NULL),(1,6,'6e A',6,NULL),
        (2,1,'7e A',7,NULL),(2,2,'7e B',7,NULL),(2,3,'8e A',8,NULL),(2,4,'8e B',8,NULL),(2,5,'9e A',9,NULL),(2,6,'9e B',9,NULL),
        (3,1,'10e A',10,NULL),(3,2,'10e B',10,NULL),(3,3,'11e SE',11,'SE'),(3,4,'11e LL',11,'LL'),(3,5,'11e SECO',11,'SECO'),
        (3,6,'Terminale SE',12,'SE'),(3,7,'Terminale LL',12,'LL'),(3,8,'Terminale SECO',12,'SECO');

    -- Programme : matière, niveaux de « du » à « au », filière, coefficient, heures par semaine (par cours de deux heures).
    CREATE TEMP TABLE d_programme (pour int, code text, matiere text, du int, au int, filiere text, coefficient int, heures int) ON COMMIT DROP;
    INSERT INTO d_programme VALUES
        (1,'LEC','Lecture et langage',1,6,NULL,3,4),(1,'ECR','Écriture et dictée',1,6,NULL,2,4),(1,'CAL','Calcul',1,6,NULL,3,6),(1,'SCO','Sciences d''observation',3,6,NULL,1,2),
        (1,'HG','Histoire et géographie',3,6,NULL,1,2),(1,'ECM','Éducation civique et morale',1,6,NULL,1,2),(1,'DES','Dessin et chant',1,6,NULL,1,2),(1,'EPS','Éducation physique',1,6,NULL,1,2),
        (2,'FR','Français',7,9,NULL,4,6),(2,'MATH','Mathématiques',7,9,NULL,3,6),(2,'PC','Physique-chimie',7,9,NULL,2,2),(2,'BIO','Biologie',7,9,NULL,2,2),
        (2,'HG','Histoire et géographie',7,9,NULL,2,2),(2,'ANG','Anglais',7,9,NULL,2,4),(2,'ECM','Éducation civique et morale',7,9,NULL,1,2),(2,'EPS','Éducation physique',7,9,NULL,1,2),
        (3,'FR','Français',10,10,NULL,3,4),(3,'MATH','Mathématiques',10,10,NULL,3,4),(3,'PC','Physique-chimie',10,10,NULL,3,4),(3,'BIO','Biologie',10,10,NULL,2,2),
        (3,'HG','Histoire et géographie',10,10,NULL,2,2),(3,'ANG','Anglais',10,10,NULL,2,4),(3,'ECM','Éducation civique et morale',10,10,NULL,1,2),(3,'EPS','Éducation physique',10,10,NULL,1,2),
        (3,'MATH','Mathématiques',11,12,'SE',5,6),(3,'PC','Physique-chimie',11,12,'SE',5,6),(3,'BIO','Biologie',11,12,'SE',2,2),(3,'FR','Français',11,12,'SE',2,2),
        (3,'PHI','Philosophie',11,12,'SE',2,2),(3,'ANG','Anglais',11,12,'SE',2,2),(3,'EPS','Éducation physique',11,12,'SE',1,2),
        (3,'FR','Français',11,12,'LL',5,6),(3,'PHI','Philosophie',11,12,'LL',4,4),(3,'ANG','Anglais',11,12,'LL',4,4),(3,'HG','Histoire et géographie',11,12,'LL',3,4),
        (3,'MATH','Mathématiques',11,12,'LL',1,2),(3,'EPS','Éducation physique',11,12,'LL',1,2),
        (3,'ECO','Économie',11,12,'SECO',5,6),(3,'CPT','Comptabilité',11,12,'SECO',4,4),(3,'MATH','Mathématiques',11,12,'SECO',3,4),(3,'FR','Français',11,12,'SECO',2,2),
        (3,'PHI','Philosophie',11,12,'SECO',2,2),(3,'ANG','Anglais',11,12,'SECO',2,2),(3,'HG','Histoire et géographie',11,12,'SECO',2,2),(3,'EPS','Éducation physique',11,12,'SECO',1,2);

    -- Enseignants : au primaire, un maître par classe. Ailleurs, « rang » parmi ceux de la même matière.
    CREATE TEMP TABLE d_prof (pour int, ordre int, prenom text, nom text, sexe text, codes text[], specialite text, contrat text, diplome text, id uuid DEFAULT gen_random_uuid()) ON COMMIT DROP;
    INSERT INTO d_prof (pour, ordre, prenom, nom, sexe, codes, specialite, contrat, diplome) VALUES
        (1,1,'Mariam','Sangaré','F',NULL,'Maîtresse','PERMANENT','Diplôme d''instituteur'),(1,2,'Drissa','Koné','M',NULL,'Maître','PERMANENT','Diplôme d''instituteur'),
        (1,3,'Assitan','Dembélé','F',NULL,'Maîtresse','PERMANENT','Diplôme d''instituteur'),(1,4,'Yacouba','Traoré','M',NULL,'Maître','PERMANENT','Diplôme d''instituteur'),
        (1,5,'Ramata','Diarra','F',NULL,'Maîtresse','VACATAIRE','Licence'),(1,6,'Issa','Coulibaly','M',NULL,'Maître','PERMANENT','Diplôme d''instituteur'),
        (2,1,'Oumar','Sidibé','M','{FR}','Français','PERMANENT','Maîtrise de lettres'),(2,2,'Binta','Cissé','F','{MATH}','Mathématiques','PERMANENT','Licence de mathématiques'),
        (2,3,'Hawa','Keïta','F','{FR}','Français','PERMANENT','Licence de lettres'),(2,4,'Mamadou','Doumbia','M','{MATH}','Mathématiques','VACATAIRE','Licence de mathématiques'),
        (2,5,'Salif','Touré','M','{PC,BIO}','Sciences','PERMANENT','Maîtrise de physique'),(2,6,'Kadidia','Maïga','F','{HG,ECM}','Histoire et géographie','PERMANENT','Licence d''histoire'),
        (2,7,'Abdou','Camara','M','{ANG}','Anglais','VACATAIRE','Licence d''anglais'),(2,8,'Seydou','Fofana','M','{EPS}','Éducation physique','VACATAIRE','Diplôme de l''INJS'),
        (3,1,'Fousseyni','Diallo','M','{MATH}','Mathématiques','PERMANENT','Maîtrise de mathématiques'),(3,2,'Aminata','Sissoko','F','{FR}','Français','PERMANENT','Maîtrise de lettres'),
        (3,3,'Boubacar','Kanté','M','{MATH}','Mathématiques','PERMANENT','Licence de mathématiques'),(3,4,'Nana','Bagayoko','F','{FR}','Français','PERMANENT','Licence de lettres'),
        (3,5,'Moctar','Sow','M','{PC}','Physique-chimie','PERMANENT','Maîtrise de physique'),(3,6,'Safiatou','Traoré','F','{BIO}','Biologie','VACATAIRE','Maîtrise de biologie'),
        (3,7,'Adama','Diarra','M','{HG,ECM}','Histoire et géographie','PERMANENT','Maîtrise d''histoire'),(3,8,'Rokia','Coulibaly','F','{ANG}','Anglais','PERMANENT','Maîtrise d''anglais'),
        (3,9,'Lamine','Keïta','M','{ANG}','Anglais','VACATAIRE','Licence d''anglais'),(3,10,'Djibril','Sangaré','M','{PHI}','Philosophie','PERMANENT','Maîtrise de philosophie'),
        (3,11,'Fanta','Koné','F','{ECO,CPT}','Économie et comptabilité','VACATAIRE','Maîtrise d''économie'),(3,12,'Souleymane','Dembélé','M','{EPS}','Éducation physique','PERMANENT','Diplôme de l''INJS');

    CREATE TEMP TABLE d_lecon (code text, titres text[], devoir text) ON COMMIT DROP;
    INSERT INTO d_lecon VALUES
        ('LEC',ARRAY['Lecture : la famille','Lecture : le marché','Lecture : le fleuve Niger'],'Relire le texte à la maison.'),
        ('ECR',ARRAY['Dictée préparée','Les lettres majuscules','Dictée : la saison des pluies'],'Recopier la dictée corrigée.'),
        ('CAL',ARRAY['L''addition avec retenue','La soustraction','La table de multiplication'],'Exercices 1 à 4 du livre.'),
        ('SCO',ARRAY['L''eau et la santé','Les plantes du jardin','Les animaux domestiques'],'Apporter une feuille d''arbre.'),
        ('DES',ARRAY['Dessin : ma maison','Chant : l''hymne national','Dessin : la carte du Mali'],NULL),
        ('FR',ARRAY['Le résumé de texte','L''accord du participe passé','Étude d''un texte d''Amadou Hampâté Bâ'],'Faire le résumé du texte étudié.'),
        ('MATH',ARRAY['Les équations','Le théorème de Pythagore','Les fonctions'],'Exercices 5 et 6 du livre.'),
        ('PC',ARRAY['La masse et le volume','Le circuit électrique','Les réactions chimiques'],'Apprendre les formules.'),
        ('BIO',ARRAY['La cellule','La respiration','Le paludisme et sa prévention'],'Dessiner et légender le schéma.'),
        ('HG',ARRAY['L''empire du Mali','Soundiata Keïta','Le relief du Mali'],'Compléter la carte.'),
        ('ANG',ARRAY['Present simple','My family','Going to the market'],'Learn the new words.'),
        ('ECM',ARRAY['Le respect des autres','Les symboles de la nation','Le code de la route'],NULL),
        ('EPS',ARRAY['Course de vitesse','Handball : les passes','Saut en longueur'],NULL),
        ('PHI',ARRAY['Qu''est-ce que la philosophie ?','La conscience','La liberté'],'Préparer l''introduction du sujet.'),
        ('ECO',ARRAY['Les agents économiques','Le marché et les prix','La monnaie'],'Répondre aux questions du chapitre.'),
        ('CPT',ARRAY['Le bilan','Le compte de résultat','Le journal'],'Terminer l''exercice du journal.');

    CREATE TEMP TABLE d_eleve (serie int, rang int, place int, eleve uuid, inscription uuid, classe uuid, sexe text, prenom text, nom text, tuteur uuid, admis boolean) ON COMMIT DROP;

    FOR numero IN 1..3 LOOP
        ecole := ecoles[numero];
        primaire := numero = 1;
        note_max := CASE WHEN primaire THEN 10 ELSE 20 END;
        suffixe := (ARRAY['primaire','college','lycee'])[numero];
        cycle_nom := (ARRAY['Premier cycle','Second cycle','Lycée'])[numero];
        TRUNCATE d_eleve;

        -- 4. École, comptes et réglages --------------------------------------------------------------------------
        INSERT INTO etablissement (id, nom, adresse, telephone, email, profil, bulletin_seuil_felicitations, bulletin_seuil_encouragements, bulletin_seuil_avertissement, carte_titre)
        VALUES (ecole, (ARRAY['École primaire de démonstration','Collège de démonstration','Lycée de démonstration'])[numero], (ARRAY['Hippodrome, Bamako','Kalaban Coura, Bamako','Badalabougou, Bamako'])[numero],
                '10 00 0' || numero || ' 00', NULL, (ARRAY['FONDAMENTAL','FONDAMENTAL','SECONDAIRE'])[numero], 16, 12, 8, 'Carte scolaire');

        INSERT INTO utilisateur (etablissement_id, nom, prenom, login, mot_de_passe_hash, role, telephone, date_creation)
        SELECT ecole, (ARRAY[x.n1,x.n2,x.n3])[numero], (ARRAY[x.p1,x.p2,x.p3])[numero], x.login || '.' || suffixe, hache, x.role, '10 00 0' || numero || ' 0' || x.k, now()
        FROM (VALUES (1,'direction','ADMINISTRATEUR','Traoré','Aminata','Keïta','Modibo','Diarra','Fatoumata'),(2,'etudes','RESPONSABLE_PEDAGOGIQUE','Maïga','Ousmane','Sow','Hawa','Camara','Ibrahim'),
                     (3,'secretaire','SECRETARIAT','Koné','Awa','Touré','Nana','Cissé','Rokia'),(4,'surveillant','SURVEILLANCE','Sidibé','Bakary','Fofana','Adama','Doumbia','Lassana'),
                     (5,'econome','ECONOME','Dembélé','Kadiatou','Sangaré','Cheick','Bagayoko','Salimata')) x(k, login, role, n1, p1, n2, p2, n3, p3);
        SELECT id INTO direction FROM utilisateur WHERE login = 'direction.' || suffixe;
        SELECT id INTO secretaire FROM utilisateur WHERE login = 'secretaire.' || suffixe;
        SELECT id INTO surveillant FROM utilisateur WHERE login = 'surveillant.' || suffixe;
        SELECT id INTO econome FROM utilisateur WHERE login = 'econome.' || suffixe;

        INSERT INTO reglage_message_ecole (etablissement_id, essai, sms_secours_minutes, cout_whatsapp, cout_sms, alerte_pct) VALUES (ecole, true, 60, 0, 0, 80);
        INSERT INTO reglage_bulletin (etablissement_id, seuil_tableau_honneur) VALUES (ecole, 14);
        INSERT INTO reglage_absence VALUES (ecole, true, true, 30, true, 15, 30, true, 5, 3);
        INSERT INTO reglage_frais (etablissement_id) VALUES (ecole);
        INSERT INTO reglage_inscription (etablissement_id, pieces, relances_actives, premiere_relance_jours, intervalle_jours, relances_max, rappel_validation_heures, duree_provisoire_jours, preinscription_ouverte)
        VALUES (ecole, 'EXTRAIT_NAISSANCE:TRANSFERES,CERTIFICAT_TRANSFERT:TRANSFERES', false, 7, 7, 3, 48, 90, true);

        -- 5. Année, trimestres et jours sans cours ---------------------------------------------------------------
        INSERT INTO annee_scolaire (libelle, date_debut, date_fin, statut, etablissement_id) VALUES (premiere || '-' || premiere + 1, debut_an, fin_an, 'ACTIVE', ecole) RETURNING id INTO annee;
        UPDATE etablissement SET annee_scolaire_active_id = annee WHERE id = ecole;
        INSERT INTO periode (libelle, annee_scolaire_id, date_debut, date_fin, date_limite_saisie_notes, periode_finale, etablissement_id) VALUES
            ('1er trimestre', annee, debut_an, make_date(premiere, 12, 22), make_date(premiere + 1, 1, 8), false, ecole),
            ('2e trimestre', annee, make_date(premiere, 12, 23), make_date(premiere + 1, 3, 31), make_date(premiere + 1, 4, 10), false, ecole),
            ('3e trimestre', annee, make_date(premiere + 1, 4, 1), fin_an, fin_an, true, ecole);
        INSERT INTO jour_non_travaille (id, etablissement_id, annee_scolaire_id, debut, fin, type, libelle)
        SELECT gen_random_uuid(), ecole, annee, make_date(premiere + x.a, x.m1, x.j1), make_date(premiere + x.b, x.m2, x.j2), x.type, x.libelle
        FROM (VALUES (0,12,23,1,1,3,'CONGE','Congé de fin d''année'),(1,1,20,1,1,20,'FERIE','Fête de l''Armée'),(1,3,26,1,3,26,'FERIE','Journée des Martyrs'),
                     (1,5,1,1,5,1,'FERIE','Fête du Travail'),(1,5,25,1,5,25,'FERIE','Journée de l''Afrique')) x(a, m1, j1, b, m2, j2, type, libelle);

        -- 6. Niveaux, matières, enseignants et classes -----------------------------------------------------------
        INSERT INTO niveau (libelle, ordre, cycle_libelle, cycle, etablissement_id) SELECT libelle, ordre, cycle_nom, cycle, ecole FROM d_niveau WHERE d_niveau.pour = numero;
        IF numero = 3 THEN
            INSERT INTO filiere (libelle, code, etablissement_id) SELECT f.libelle, f.code, ecole FROM d_filiere f;
        END IF;
        INSERT INTO matiere (libelle, code, etablissement_id) SELECT DISTINCT p.matiere, p.code, ecole FROM d_programme p WHERE p.pour = numero;
        INSERT INTO matiere_niveau (matiere_id, niveau_id, filiere_id, coefficient, volume_horaire_hebdo, etablissement_id)
        SELECT m.id, v.id, f.id, p.coefficient, p.heures, ecole FROM d_programme p JOIN matiere m ON m.code = p.code AND m.etablissement_id = ecoles[numero]
            JOIN niveau v ON v.etablissement_id = ecoles[numero] AND v.ordre BETWEEN p.du AND p.au LEFT JOIN filiere f ON f.code = p.filiere AND f.etablissement_id = ecoles[numero] WHERE p.pour = numero;

        INSERT INTO utilisateur (etablissement_id, nom, prenom, login, mot_de_passe_hash, role, date_creation)
        SELECT ecole, p.nom, p.prenom, 'enseignant' || CASE WHEN p.ordre = 1 THEN '' ELSE p.ordre::text END || '.' || suffixe, hache, 'ENSEIGNANT', now() FROM d_prof p WHERE p.pour = numero;
        INSERT INTO enseignant (id, utilisateur_id, matricule_enseignant, nom, prenom, sexe, specialite, telephone, date_embauche, statut, volume_horaire_max, type_personnel, diplome, etablissement_id)
        SELECT p.id, u.id, 'ENS-' || lpad(p.ordre::text, 3, '0'), p.nom, p.prenom, p.sexe, p.specialite, '10 1' || numero || ' 00 ' || lpad(p.ordre::text, 2, '0'), debut_an - 365 * (1 + p.ordre % 6), 'ACTIF', 24, p.contrat, p.diplome, ecole
        FROM d_prof p JOIN utilisateur u ON u.login = 'enseignant' || CASE WHEN p.ordre = 1 THEN '' ELSE p.ordre::text END || '.' || suffixe WHERE p.pour = numero;
        INSERT INTO contrat_personnel (etablissement_id, enseignant_id, type, date_debut, date_fin)
        SELECT ecole, p.id, CASE p.contrat WHEN 'PERMANENT' THEN 'CDI' ELSE 'VACATION' END, debut_an, CASE WHEN p.contrat = 'VACATAIRE' THEN greatest(jour + 20, debut_an + 90) END
        FROM d_prof p WHERE p.pour = numero;

        INSERT INTO salle (nom, capacite, etablissement_id) SELECT 'Salle ' || c.rang, 60, ecole FROM d_classe c WHERE c.pour = numero;
        INSERT INTO salle (nom, capacite, etablissement_id) VALUES ('Terrain de sport', 200, ecole);
        INSERT INTO classe (id, niveau_id, annee_scolaire_id, nom, effectif_max, professeur_principal_id, filiere_id, vacation, salle_id, etablissement_id)
        SELECT c.id, v.id, annee, c.nom, 50, p.id, f.id, 'JOURNEE', s.id, ecoles[numero] FROM d_classe c JOIN niveau v ON v.etablissement_id = ecoles[numero] AND v.ordre = c.ordre
            JOIN d_prof p ON p.pour = numero AND p.ordre = c.rang JOIN salle s ON s.etablissement_id = ecoles[numero] AND s.nom = 'Salle ' || c.rang
            LEFT JOIN filiere f ON f.etablissement_id = ecoles[numero] AND f.code = c.filiere WHERE c.pour = numero;

        -- Au primaire, le maître de la classe ; ailleurs, les enseignants d'une même matière se partagent les classes.
        INSERT INTO affectation_enseignant (enseignant_id, classe_id, matiere_id, annee_scolaire_id, volume_horaire, etablissement_id)
        SELECT x.prof, x.classe, m.id, annee, x.heures, ecoles[numero]
        FROM (SELECT c.id AS classe, p.code, p.heures, q.id AS prof, row_number() OVER (PARTITION BY c.id, p.code ORDER BY q.ordre) AS tour, count(*) OVER (PARTITION BY c.id, p.code) AS combien, c.rang
              FROM d_classe c JOIN d_programme p ON p.pour = c.pour AND c.ordre BETWEEN p.du AND p.au AND p.filiere IS NOT DISTINCT FROM c.filiere
                  JOIN d_prof q ON q.pour = c.pour AND CASE WHEN numero = 1 THEN q.ordre = c.rang ELSE p.code = ANY (q.codes) END WHERE c.pour = numero) x
            JOIN matiere m ON m.etablissement_id = ecoles[numero] AND m.code = x.code WHERE x.tour = 1 + x.rang % x.combien;

        -- 7. Emploi du temps : trois cours de deux heures par jour, sans qu'un enseignant soit à deux endroits ---
        INSERT INTO grille_horaire (id, etablissement_id, cycle, vacation, duree_minutes) VALUES (gen_random_uuid(), ecole, NULL, 'JOURNEE', 120) RETURNING id INTO grille;
        INSERT INTO plage_horaire (grille_id, jour, debut, fin) SELECT grille, j, h, h + interval '2 hours' FROM unnest(jours) j, unnest(ARRAY['08:00','10:15','15:00']::time[]) h;
        INSERT INTO emploi_du_temps (id, etablissement_id, annee_scolaire_id, version, statut, date_effet, cree_le, publie_le, publie_par_id)
        VALUES (gen_random_uuid(), ecole, annee, 1, 'PUBLIE', debut_an, debut_an - 10, debut_an - 5, direction) RETURNING id INTO edt;
        FOR essai IN 1..60 LOOP
            DELETE FROM creneau_edt WHERE emploi_du_temps_id = edt;
            complet := true;
            FOR r IN SELECT a.classe_id, a.matiere_id, a.enseignant_id, k.salle_id, m.code, bloc FROM affectation_enseignant a JOIN classe k ON k.id = a.classe_id JOIN matiere m ON m.id = a.matiere_id,
                         generate_series(1, (a.volume_horaire / 2)::int) bloc WHERE a.etablissement_id = ecoles[numero]
                     ORDER BY sum(a.volume_horaire) OVER (PARTITION BY a.enseignant_id) DESC, md5(essai || a.id::text || bloc) LOOP
                mis := false;
                -- D'abord un jour où la classe n'a pas encore cette matière, et le matin avant l'après-midi.
                FOR libre IN SELECT j, h FROM unnest(jours) j, unnest(ARRAY['08:00','10:15','15:00']::time[]) h
                         WHERE NOT EXISTS (SELECT 1 FROM creneau_edt c WHERE c.emploi_du_temps_id = edt AND c.jour_semaine = j AND c.heure_debut = h AND (c.classe_id = r.classe_id OR c.enseignant_id = r.enseignant_id))
                         ORDER BY EXISTS (SELECT 1 FROM creneau_edt c WHERE c.emploi_du_temps_id = edt AND c.jour_semaine = j AND c.classe_id = r.classe_id AND c.matiere_id = r.matiere_id),
                                  h = '15:00', md5(essai || r.classe_id::text || r.code || r.bloc || j || h) LIMIT 1 LOOP
                    INSERT INTO creneau_edt (classe_id, matiere_id, enseignant_id, salle_id, annee_scolaire_id, jour_semaine, heure_debut, heure_fin, etablissement_id, emploi_du_temps_id)
                    VALUES (r.classe_id, r.matiere_id, r.enseignant_id, CASE WHEN r.code = 'EPS' AND NOT primaire THEN (SELECT id FROM salle WHERE etablissement_id = ecoles[numero] AND nom = 'Terrain de sport') ELSE r.salle_id END,
                            annee, libre.j, libre.h, libre.h + interval '2 hours', ecole, edt);
                    mis := true;
                END LOOP;
                IF NOT mis THEN
                    complet := false;
                    EXIT;
                END IF;
            END LOOP;
            EXIT WHEN complet;
        END LOOP;
        IF NOT complet THEN
            RAISE EXCEPTION 'L''emploi du temps de la démonstration (%) n''a pas pu être construit. Rien n''a été modifié.', suffixe;
        END IF;

        -- 8. Élèves, responsables et inscriptions ----------------------------------------------------------------
        INSERT INTO d_eleve (serie, rang, place, eleve, inscription, classe, sexe, prenom, nom, tuteur, admis)
        SELECT s, c.rang, p, gen_random_uuid(), gen_random_uuid(), c.id, CASE WHEN s % 2 = 0 THEN 'F' ELSE 'M' END,
               CASE WHEN s % 2 = 0 THEN prenoms_f[1 + (s / 2) % 11] ELSE prenoms_m[1 + (s / 2) % 11] END, noms[1 + (s + s / 22 + numero * 5) % 19], gen_random_uuid(), p <= 14
        FROM d_classe c, generate_series(1, 15) p, LATERAL (SELECT (c.rang - 1) * 15 + p AS s) x WHERE c.pour = numero AND (p <= 14 OR c.rang <= 3);
        -- Des frères et sœurs : la même famille a un enfant dans deux classes.
        UPDATE d_eleve petit SET tuteur = grand.tuteur, nom = grand.nom FROM d_eleve grand WHERE petit.place = grand.place AND petit.place <= 3 AND petit.rang % 2 = 1 AND petit.rang > 1 AND petit.rang <= 5
            AND grand.rang = CASE WHEN petit.rang = 3 THEN 1 ELSE 2 END;

        INSERT INTO eleve (id, matricule, nom, prenom, date_naissance, lieu_naissance, sexe, nationalite, adresse, commune, nom_pere, nom_mere, statut_scolarite, statut_dossier, date_inscription_initiale, accord_donnees, accord_photo, accord_date, accord_par, etablissement_id)
        SELECT e.eleve, premiere || '-' || lpad(e.serie::text, 5, '0'), e.nom, e.prenom, make_date(premiere - v.age, 1 + pg_temp.hasard('m' || numero || e.serie) % 12, 1 + pg_temp.hasard('j' || numero || e.serie) % 28),
               (ARRAY['Bamako','Kati','Ségou','Sikasso','Koulikoro'])[1 + pg_temp.hasard('l' || numero || e.serie) % 5], e.sexe, 'Malienne', (ARRAY['Hippodrome','Kalaban Coura','Badalabougou','Lafiabougou','Sogoniko'])[1 + pg_temp.hasard('q' || numero || e.serie) % 5],
               (ARRAY['Commune II','Commune V','Commune V','Commune IV','Commune VI'])[1 + pg_temp.hasard('q' || numero || e.serie) % 5], prenoms_m[1 + pg_temp.hasard('p' || e.tuteur) % 11] || ' ' || e.nom,
               prenoms_f[1 + pg_temp.hasard('n' || e.tuteur) % 11] || ' ' || noms[1 + pg_temp.hasard('o' || e.tuteur) % 19], 'ACTIF', CASE WHEN e.admis THEN 'VALIDE' WHEN e.rang = 2 THEN 'INCOMPLET' ELSE 'EN_ATTENTE' END,
               CASE WHEN e.admis THEN debut_an - 20 ELSE jour END, true, pg_temp.hasard('ph' || numero || e.serie) >= 8, CASE WHEN e.admis THEN debut_an - 20 ELSE jour END, 'La famille', ecole
        FROM d_eleve e JOIN d_classe c ON c.id = e.classe JOIN d_niveau v ON v.pour = numero AND v.ordre = c.ordre;
        INSERT INTO tuteur (id, etablissement_id, nom, prenom, telephone, canal_prefere, langue, adresse)
        SELECT DISTINCT ON (e.tuteur) e.tuteur, ecole, e.nom, split_part(l.nom_pere, ' ', 1), '10 2' || numero || ' ' || lpad((e.serie / 100)::text, 2, '0') || ' ' || lpad((e.serie % 100)::text, 2, '0'), 'SMS', (ARRAY['Français','Bambara'])[1 + e.serie % 2], l.adresse
        FROM d_eleve e JOIN eleve l ON l.id = e.eleve ORDER BY e.tuteur, e.serie;
        INSERT INTO eleve_tuteur (eleve_id, tuteur_id, lien_parente, tuteur_principal, recoit_bulletin, recoit_alertes, responsable_paiement, etablissement_id)
        SELECT e.eleve, e.tuteur, 'Père', true, true, true, true, ecole FROM d_eleve e;
        INSERT INTO inscription (id, eleve_id, classe_id, annee_scolaire_id, type, origine, date_inscription, statut, frais_payes, saisi_par_id, soumis_le, decide_par_id, decide_le, etablissement_id)
        SELECT e.inscription, e.eleve, e.classe, annee, CASE WHEN e.admis AND pg_temp.hasard('t' || numero || e.serie) < 65 THEN 'REINSCRIPTION' ELSE 'NOUVELLE' END, 'FAMILLE',
               CASE WHEN e.admis THEN debut_an - 20 ELSE jour END, CASE WHEN e.admis THEN 'VALIDE' WHEN e.rang = 2 THEN 'INCOMPLET' ELSE 'EN_ATTENTE' END, e.admis, secretaire,
               CASE WHEN e.admis THEN debut_an - 20 ELSE jour END, CASE WHEN e.admis THEN direction END, CASE WHEN e.admis THEN debut_an - 18 END, ecole FROM d_eleve e;

        -- Le parent de démonstration a deux enfants : le premier élève de la première et de la troisième classe.
        SELECT tuteur INTO cible FROM d_eleve WHERE rang = 1 AND d_eleve.place = 1;
        INSERT INTO utilisateur (etablissement_id, nom, prenom, login, mot_de_passe_hash, role, telephone, date_creation)
        SELECT ecole, t.nom, t.prenom, 'parent.' || suffixe, hache, 'PARENT', t.telephone, now() FROM tuteur t WHERE t.id = cible RETURNING id INTO parent;
        UPDATE tuteur SET utilisateur_id = parent WHERE id = cible;
        IF NOT primaire THEN
            INSERT INTO utilisateur (etablissement_id, nom, prenom, login, mot_de_passe_hash, role, date_creation)
            SELECT ecole, e.nom, e.prenom, 'eleve.' || suffixe, hache, 'ELEVE', now() FROM d_eleve e WHERE e.rang = 1 AND e.place = 1 RETURNING id INTO compte;
            UPDATE eleve SET utilisateur_id = compte WHERE id = (SELECT e.eleve FROM d_eleve e WHERE e.rang = 1 AND e.place = 1);
        END IF;
        INSERT INTO carte_eleve (eleve_id, annee_scolaire_id, numero_version, qr_code_valeur, date_edition, date_validite, statut, etablissement_id)
        SELECT e.eleve, annee, 1, md5('carte' || e.eleve), debut_an, fin_an, 'ACTIVE', ecole FROM d_eleve e WHERE e.admis;

        -- 9. Frais, reçus, caisses et dépenses -------------------------------------------------------------------
        FOR r IN SELECT v.id, d.inscription, d.scolarite FROM d_niveau d JOIN niveau v ON v.etablissement_id = ecoles[numero] AND v.ordre = d.ordre WHERE d.pour = numero LOOP
            INSERT INTO grille_tarifaire (etablissement_id, niveau_id, annee_scolaire_id, montant_frais_inscription, montant_scolarite_annuelle) VALUES (ecole, r.id, annee, r.inscription, r.scolarite) RETURNING id INTO cible;
            INSERT INTO frais_annexe (id, etablissement_id, grille_id, type, libelle, montant, date_echeance) VALUES (gen_random_uuid(), ecole, cible, 'COTISATION_APE', 'Cotisation des parents d''élèves', 2000, debut_an + 14);
            INSERT INTO echeance_scolarite (etablissement_id, niveau_id, annee_scolaire_id, libelle, date_echeance, montant)
            VALUES (ecole, r.id, annee, '1re tranche', debut_an + 35, r.scolarite / 3), (ecole, r.id, annee, '2e tranche', make_date(premiere + 1, 1, 15), r.scolarite / 3), (ecole, r.id, annee, '3e tranche', make_date(premiere + 1, 3, 31), r.scolarite / 3);
        END LOOP;
        -- Chacun paie à sa façon : tout d'avance, à l'heure, la moitié, ou rien après l'inscription.
        DROP TABLE IF EXISTS d_paiement;
        CREATE TEMP TABLE d_paiement ON COMMIT DROP AS
        WITH payeur AS (SELECT e.eleve, e.serie, d.inscription, d.scolarite / 3 AS tranche, CASE WHEN e.rang = 1 AND e.place = 1 THEN 30 WHEN e.rang = 3 AND e.place = 1 THEN 70 ELSE pg_temp.hasard('f' || numero || e.serie) END AS facon
                        FROM d_eleve e JOIN d_classe c ON c.id = e.classe JOIN d_niveau d ON d.pour = numero AND d.ordre = c.ordre WHERE e.admis),
             verse AS (SELECT eleve, serie, facon, 0 AS tour, debut_an - 20 + serie % 15 AS le, inscription + 2000 AS montant, inscription FROM payeur
                       UNION ALL SELECT p.eleve, p.serie, p.facon, t.k, CASE WHEN p.facon < 12 THEN debut_an + 5 + t.k ELSE t.echeance - (p.serie % 9) END, CASE WHEN p.facon >= 60 THEN p.tranche / 2 ELSE p.tranche END, 0
                       FROM payeur p, (VALUES (1, debut_an + 35), (2, make_date(premiere + 1, 1, 15)), (3, make_date(premiere + 1, 3, 31))) t(k, echeance) WHERE p.facon < 60 OR p.facon < 82 AND t.k = 1)
        SELECT gen_random_uuid() AS id, eleve, tour, x.jour AS le, montant, inscription, CASE WHEN pg_temp.hasard('w' || serie || tour) < 60 THEN 'ESPECES' WHEN pg_temp.hasard('w' || serie || tour) < 85 THEN 'ORANGE_MONEY' WHEN pg_temp.hasard('w' || serie || tour) < 95 THEN 'MOOV_MONEY' ELSE 'WAVE' END AS mode,
               row_number() OVER (ORDER BY x.jour, serie, tour) AS recu
        FROM verse v, LATERAL (SELECT v.le + CASE extract(isodow FROM v.le) WHEN 6 THEN -1 WHEN 7 THEN 1 ELSE 0 END AS jour) x WHERE x.jour < current_date;
        INSERT INTO caisse_journee (id, etablissement_id, caissier_id, jour, statut, attendu, compte, comptee_le, validee_par_id, validee_le)
        SELECT gen_random_uuid(), ecole, econome, p.le, 'VALIDEE', sum(p.montant), sum(p.montant), p.le + time '16:30', direction, p.le + time '17:00' FROM d_paiement p WHERE p.mode = 'ESPECES' GROUP BY p.le;
        INSERT INTO paiement_scolarite (id, eleve_id, annee_scolaire_id, type, montant, date_paiement, statut, numero_recu, encaisse_par_id, mode, reference, enregistre_le, code_verification, caisse_id, etablissement_id)
        SELECT p.id, p.eleve, annee, CASE WHEN p.tour > 0 THEN 'TRANCHE_SCOLARITE' END, p.montant, p.le, 'PAYE', 'RECU-' || extract(year FROM p.le) || '-' || lpad(p.recu::text, 4, '0'), econome, p.mode,
               CASE WHEN p.mode <> 'ESPECES' THEN 'DEMO' || numero || lpad(p.recu::text, 6, '0') END, p.le + time '10:00', md5('recu' || p.id), k.id, ecole
        FROM d_paiement p LEFT JOIN caisse_journee k ON p.mode = 'ESPECES' AND k.etablissement_id = ecoles[numero] AND k.jour = p.le;
        INSERT INTO paiement_imputation (paiement_id, type, montant)
        SELECT id, 'TRANCHE_SCOLARITE', montant FROM d_paiement WHERE tour > 0 UNION ALL SELECT id, 'FRAIS_INSCRIPTION', d_paiement.inscription FROM d_paiement WHERE tour = 0 UNION ALL SELECT id, 'COTISATION_APE', 2000 FROM d_paiement WHERE tour = 0;
        INSERT INTO compteur_recu (etablissement_id, dernier) SELECT ecole, count(*) FROM d_paiement;
        INSERT INTO remise_scolarite (id, etablissement_id, inscription_id, type, frais, montant, organisme, motif, statut, demande_par_id, demande_le, decide_par_id, decide_le)
        SELECT gen_random_uuid(), ecole, e.inscription, CASE WHEN e.place = 8 THEN 'ONG' ELSE 'REMISE' END, 'TRANCHE_SCOLARITE', 10000, CASE WHEN e.place = 8 THEN 'Association Avenir' END,
               CASE WHEN e.place = 8 THEN 'Prise en charge d''une partie de la scolarité' ELSE 'Famille en difficulté' END, CASE WHEN e.place = 8 THEN 'ACCORDEE' ELSE 'DEMANDEE' END, econome,
               CASE WHEN e.place = 8 THEN debut_an + 3 ELSE jour END, CASE WHEN e.place = 8 THEN direction END, CASE WHEN e.place = 8 THEN debut_an + 4 END FROM d_eleve e WHERE e.rang = 2 AND e.place IN (8, 9);
        INSERT INTO depense (etablissement_id, annee_scolaire_id, categorie, libelle, montant, date_depense, beneficiaire)
        SELECT ecole, annee, x.categorie, x.libelle || ' ' || to_char(m, 'MM/YYYY'), x.montant * CASE WHEN x.categorie = 'SALAIRE' THEN numero ELSE 1 END, m::date + x.j, x.qui
        FROM generate_series(debut_an::timestamp, least(jour, fin_an)::timestamp, interval '1 month') m,
             (VALUES ('SALAIRE','Salaires',450000,27,'Personnel'),('FACTURE','Électricité',35000,9,'EDM-SA'),('FACTURE','Eau',12000,11,'SOMAGEP'),('FOURNITURE','Craies et cahiers',18000,4,'Librairie du quartier')) x(categorie, libelle, montant, j, qui)
        WHERE m::date + x.j <= jour;

        -- 10. Appels, absences et retards jusqu'à la veille -------------------------------------------------------
        -- Au primaire, un appel par demi-journée ; ailleurs, un par cours.
        INSERT INTO appel_classe (id, etablissement_id, classe_id, creneau_id, date_appel, demi_journee, statut, fait_par_id, fait_le, recu_le, effectif, version)
        SELECT gen_random_uuid(), ecoles[numero], x.classe_id, x.creneau, x.le, x.demi, 'FAIT', x.par, x.le + x.debut + interval '10 minutes', x.le + x.debut + interval '10 minutes', 14, 1
        FROM (SELECT DISTINCT ON (c.classe_id, d.le, CASE WHEN numero = 1 THEN CASE WHEN c.heure_debut < '12:30' THEN 'MATIN' ELSE 'APRES_MIDI' END ELSE c.id::text END)
                     c.classe_id, CASE WHEN numero <> 1 THEN c.id END AS creneau, d.le, CASE WHEN c.heure_debut < '12:30' THEN 'MATIN' ELSE 'APRES_MIDI' END AS demi, p.utilisateur_id AS par, c.heure_debut AS debut
              FROM creneau_edt c JOIN enseignant p ON p.id = c.enseignant_id
                  JOIN (SELECT g::date AS le FROM generate_series(debut_an::timestamp, least(jour - 1, fin_an)::timestamp, interval '1 day') g) d ON jours[extract(isodow FROM d.le)::int] = c.jour_semaine
              WHERE c.etablissement_id = ecoles[numero] AND NOT EXISTS (SELECT 1 FROM jour_non_travaille f WHERE f.etablissement_id = ecoles[numero] AND d.le BETWEEN f.debut AND f.fin)
              ORDER BY c.classe_id, d.le, CASE WHEN numero = 1 THEN CASE WHEN c.heure_debut < '12:30' THEN 'MATIN' ELSE 'APRES_MIDI' END ELSE c.id::text END, c.heure_debut) x;
        INSERT INTO absence (eleve_id, creneau_id, date, type, statut_justification, motif, type_motif, minutes_retard, saisi_par_utilisateur_id, date_saisie, appel_id, demi_journee, justifie_par_id, justifie_le, etablissement_id)
        SELECT x.eleve, x.creneau_id, x.date_appel, CASE WHEN x.retard THEN 'RETARD' ELSE 'ABSENCE' END, CASE WHEN x.excuse THEN 'JUSTIFIE' ELSE 'NON_JUSTIFIE' END,
               CASE WHEN x.excuse THEN CASE WHEN x.retard THEN 'Transport en panne' ELSE 'Malade' END END, CASE WHEN x.excuse THEN CASE WHEN x.retard THEN 'FAMILIAL' ELSE 'MALADIE' END END, CASE WHEN x.retard THEN 5 + x.h % 25 END,
               coalesce(x.fait_par_id, surveillant), x.fait_le, x.id, x.demi_journee, CASE WHEN x.excuse THEN surveillant END, CASE WHEN x.excuse THEN x.date_appel + 1 + time '09:00' END, ecoles[numero]
        FROM (SELECT a.*, e.eleve, pg_temp.hasard('r' || numero || e.serie || a.date_appel || a.demi_journee || coalesce(k.heure_debut::text, '')) AS h, pg_temp.hasard('x' || numero || e.serie || a.date_appel || coalesce(k.heure_debut::text, '')) < 30 AS retard,
                     -- Un élève par classe manque souvent, sans excuse : l'application doit le repérer.
                     e.place = 5 AS fragile, e.place <> 5 AND pg_temp.hasard('u' || numero || e.serie || a.date_appel) < 65 AS excuse, pg_temp.hasard('z' || numero || e.serie || a.date_appel || a.demi_journee || coalesce(k.heure_debut::text, '')) AS z
              FROM appel_classe a LEFT JOIN creneau_edt k ON k.id = a.creneau_id JOIN d_eleve e ON e.classe = a.classe_id AND e.admis WHERE a.etablissement_id = ecoles[numero]) x
        WHERE x.h < CASE WHEN x.fragile THEN 9 ELSE 3 END AND (x.fragile OR x.z < 60);
        INSERT INTO heure_effectuee (etablissement_id, enseignant_id, appel_id, date_cours, heure_debut, heure_fin, duree_heures, cours, statut, decidee_par_id, decidee_le)
        SELECT ecole, k.enseignant_id, a.id, a.date_appel, k.heure_debut, k.heure_fin, 2, m.libelle || ', ' || c.nom, CASE WHEN a.date_appel < date_trunc('month', jour) THEN 'VALIDEE' ELSE 'A_VALIDER' END,
               CASE WHEN a.date_appel < date_trunc('month', jour) THEN direction END, CASE WHEN a.date_appel < date_trunc('month', jour) THEN date_trunc('month', a.date_appel) + interval '1 month' END
        FROM appel_classe a JOIN creneau_edt k ON k.id = a.creneau_id JOIN matiere m ON m.id = k.matiere_id JOIN classe c ON c.id = a.classe_id WHERE a.etablissement_id = ecoles[numero];

        -- 11. Vie scolaire et cahier de textes -------------------------------------------------------------------
        INSERT INTO incident_discipline (eleve_id, date, motif, description, type, statut, saisi_par_utilisateur_id, date_saisie, traite_par_id, traite_le, etablissement_id)
        SELECT e.eleve, x.le, x.motif, x.description, x.type, x.statut, surveillant, x.le + time '11:00', CASE WHEN x.statut = 'TRAITE' THEN direction END, CASE WHEN x.statut = 'TRAITE' THEN x.le + time '16:00' END, ecole
        FROM d_eleve e JOIN (VALUES (1,5,debut_an + 20,'INCIDENT','TRAITE','Bagarre dans la cour','Séparés par le surveillant. La famille a été reçue.'),(2,5,debut_an + 34,'INCIDENT','TRAITE','Téléphone en classe','Téléphone rendu à la famille.'),
                                    (3,1,debut_an + 41,'FELICITATION','TRAITE','Très bonne participation','A aidé ses camarades à réviser.'),(4,6,least(jour, debut_an + 80),'INCIDENT','A_EXAMINER','Dispute avec un camarade','À voir avec la direction.')) x(rang, place, le, type, statut, motif, description)
            ON x.rang = e.rang AND x.place = e.place WHERE x.le <= jour;
        INSERT INTO lecon (etablissement_id, classe_id, matiere_id, enseignant_id, date_lecon, contenu, devoirs, devoirs_pour_le, avancement, saisie_le)
        SELECT ecole, x.classe_id, x.matiere_id, x.enseignant_id, x.date_appel, l.titres[4 - x.recent], CASE WHEN x.recent % 2 = 1 THEN l.devoir END, CASE WHEN x.recent % 2 = 1 AND l.devoir IS NOT NULL THEN x.date_appel + 7 END, 40 - 5 * x.recent::int, x.date_appel + time '18:00'
        FROM (SELECT k.classe_id, k.matiere_id, k.enseignant_id, d.date_appel, row_number() OVER (PARTITION BY k.classe_id, k.matiere_id ORDER BY d.date_appel DESC) AS recent
              FROM (SELECT DISTINCT classe_id, matiere_id, enseignant_id, jour_semaine FROM creneau_edt WHERE etablissement_id = ecoles[numero]) k
                  JOIN (SELECT DISTINCT classe_id, date_appel FROM appel_classe WHERE etablissement_id = ecoles[numero]) d ON d.classe_id = k.classe_id AND jours[extract(isodow FROM d.date_appel)::int] = k.jour_semaine) x
            JOIN matiere m ON m.id = x.matiere_id JOIN d_lecon l ON l.code = m.code WHERE x.recent <= 3;

        -- 12. Évaluations et notes, jusqu'au jour courant --------------------------------------------------------
        INSERT INTO evaluation (matiere_id, classe_id, enseignant_id, periode_id, type_evaluation, libelle, date, bareme, coefficient, etablissement_id)
        SELECT a.matiere_id, a.classe_id, a.enseignant_id, p.id, x.type, x.libelle, x.le, note_max, 1, ecole
        FROM affectation_enseignant a JOIN periode p ON p.etablissement_id = ecoles[numero],
             LATERAL (SELECT v.type, v.libelle, v.le + CASE extract(isodow FROM v.le) WHEN 6 THEN 2 WHEN 7 THEN 1 ELSE 0 END AS le
                      FROM (VALUES (CASE WHEN numero = 1 THEN 'COMPOSITION' ELSE 'DEVOIR' END, CASE WHEN numero = 1 THEN '1re composition mensuelle' ELSE 'Devoir 1' END, p.date_debut + 28),
                                   (CASE WHEN numero = 1 THEN 'COMPOSITION' ELSE 'DEVOIR' END, CASE WHEN numero = 1 THEN '2e composition mensuelle' ELSE 'Devoir 2' END, p.date_debut + 56),
                                   ('COMPOSITION', CASE WHEN numero = 1 THEN '3e composition mensuelle' ELSE 'Composition' END, p.date_fin - 12)) v(type, libelle, le)) x
        WHERE a.etablissement_id = ecoles[numero] AND x.le < jour
            -- Il manque une composition dans la dernière classe : la vérification des notes doit le dire.
            AND NOT (x.type = 'COMPOSITION' AND x.le > p.date_debut + 60 AND a.classe_id = (SELECT id FROM d_classe WHERE d_classe.pour = numero ORDER BY rang DESC LIMIT 1)
                     AND a.matiere_id = (SELECT id FROM matiere WHERE etablissement_id = ecoles[numero] AND code = CASE WHEN numero = 1 THEN 'CAL' ELSE 'MATH' END));
        INSERT INTO note (evaluation_id, eleve_id, statut, valeur, saisi_par_utilisateur_id, date_saisie, etablissement_id)
        SELECT v.id, e.eleve, CASE WHEN x.absent THEN 'ABSENT_JUSTIFIE' ELSE 'NOTE' END,
               -- Un niveau propre à l'élève, une matière plus ou moins aimée, et la part du jour. Au demi-point.
               CASE WHEN NOT x.absent THEN greatest(note_max * 0.1, least(note_max * 0.95, round(note_max * (0.28 + 0.0042 * CASE WHEN e.rang IN (1, 3) AND e.place = 1 THEN 80 WHEN e.place = 5 THEN 5 ELSE pg_temp.hasard('g' || numero || e.serie) END
                    + 0.0016 * pg_temp.hasard('s' || numero || e.serie || m.code) + 0.0016 * pg_temp.hasard('v' || numero || e.serie || m.code || v.date)) * 2) / 2)) END,
               coalesce(p.utilisateur_id, direction), v.date + interval '3 days', ecole
        FROM evaluation v JOIN matiere m ON m.id = v.matiere_id JOIN enseignant p ON p.id = v.enseignant_id JOIN d_eleve e ON e.classe = v.classe_id AND e.admis,
             LATERAL (SELECT v.type_evaluation = 'DEVOIR' AND pg_temp.hasard('a' || numero || e.serie || m.code || v.date) < 3 AS absent) x WHERE v.etablissement_id = ecoles[numero];

        -- 13. Bulletins des trimestres finis, avec le même calcul que l'application ------------------------------
        -- La dernière classe reste à calculer, l'avant-dernière à publier : la direction peut essayer.
        FOR r IN SELECT p.id, p.date_debut, p.date_fin, p.periode_finale FROM periode p WHERE p.etablissement_id = ecoles[numero] AND p.date_fin < jour ORDER BY p.date_debut LOOP
            DROP TABLE IF EXISTS d_ligne, d_bulletin;
            CREATE TEMP TABLE d_ligne ON COMMIT DROP AS
            SELECT e.eleve, e.classe, m.id AS matiere, mn.coefficient, x.note_classe, x.note_composition, t.prenom || ' ' || t.nom AS enseignant,
                   CASE WHEN x.note_classe IS NULL OR x.note_composition IS NULL THEN coalesce(x.note_classe, x.note_composition) WHEN numero = 1 THEN x.note_composition ELSE round((x.note_classe + 2 * x.note_composition) / 3, 6) END AS moyenne
            FROM d_eleve e JOIN classe k ON k.id = e.classe JOIN matiere_niveau mn ON mn.niveau_id = k.niveau_id AND mn.filiere_id IS NOT DISTINCT FROM k.filiere_id JOIN matiere m ON m.id = mn.matiere_id
                JOIN affectation_enseignant a ON a.classe_id = k.id AND a.matiere_id = m.id JOIN enseignant t ON t.id = a.enseignant_id
                LEFT JOIN LATERAL (SELECT round(avg(o.valeur) FILTER (WHERE v.type_evaluation = 'DEVOIR'), 6) AS note_classe, round(avg(o.valeur) FILTER (WHERE v.type_evaluation = 'COMPOSITION'), 6) AS note_composition
                                   FROM note o JOIN evaluation v ON v.id = o.evaluation_id WHERE o.eleve_id = e.eleve AND v.matiere_id = m.id AND v.periode_id = r.id AND o.statut = 'NOTE') x ON true
            WHERE e.admis AND e.rang < (SELECT max(rang) FROM d_eleve);
            CREATE TEMP TABLE d_bulletin ON COMMIT DROP AS
            SELECT gen_random_uuid() AS id, x.*, round(x.points / x.coefficients, 2) AS moyenne
            FROM (SELECT l.eleve, l.classe, c.conduite, sum(l.moyenne * l.coefficient) FILTER (WHERE l.moyenne IS NOT NULL) + c.conduite AS points, sum(l.coefficient) FILTER (WHERE l.moyenne IS NOT NULL) + 1 AS coefficients
                  FROM d_ligne l, LATERAL (SELECT round(greatest(0, 18 - 2 * ((SELECT count(*) FROM absence b WHERE b.eleve_id = l.eleve AND b.type = 'ABSENCE' AND b.statut_justification <> 'JUSTIFIE' AND b.date BETWEEN r.date_debut AND r.date_fin)
                      + (SELECT count(*) FROM incident_discipline d WHERE d.eleve_id = l.eleve AND d.type = 'INCIDENT' AND d.statut = 'TRAITE' AND d.date BETWEEN r.date_debut AND r.date_fin))) * note_max / 20.0, 2) AS conduite) c
                  GROUP BY l.eleve, l.classe, c.conduite) x WHERE x.points IS NOT NULL;
            INSERT INTO bulletin (id, eleve_id, classe_id, periode_id, moyenne_generale, rang, ex_aequo, taux_assiduite, appreciation_generale, decision_conseil, statut, version, date_generation, note_conduite, total_points, total_coefficients,
                                  moyenne_classe, moyenne_max, moyenne_min, moyenne_annuelle, effectif_classe, heures_absence, nombre_retards, publie_par_id, publie_le, libere_le, code_verification, etat_remise, etablissement_id)
            SELECT x.id, x.eleve, x.classe, r.id, x.moyenne, rank() OVER c, count(*) OVER (PARTITION BY x.classe, x.moyenne) > 1, coalesce(greatest(0, round(100 * (1 - s.sans_excuse::numeric / nullif(s.cours, 0)), 2)), 100),
                   CASE WHEN x.sur20 >= 16 THEN 'Excellent trimestre, continuez.' WHEN x.sur20 >= 14 THEN 'Très bon trimestre.' WHEN x.sur20 >= 12 THEN 'Bon travail.' WHEN x.sur20 >= 10 THEN 'Résultats justes, il faut travailler plus régulièrement.' ELSE 'Trimestre difficile. La famille est invitée à rencontrer l''école.' END,
                   CASE WHEN x.sur20 >= 16 THEN 'Félicitations' WHEN x.sur20 >= 14 THEN 'Tableau d''honneur' WHEN x.sur20 >= 12 THEN 'Encouragements' WHEN x.sur20 < 8 THEN 'Avertissement' END,
                   CASE WHEN x.publie THEN 'PUBLIE' ELSE 'BROUILLON' END, 1, least(now(), r.date_fin + 3 + time '10:00'), x.conduite, round(x.points, 4), x.coefficients, round(avg(x.moyenne) OVER (PARTITION BY x.classe), 2), max(x.moyenne) OVER (PARTITION BY x.classe),
                   min(x.moyenne) OVER (PARTITION BY x.classe),
                   CASE WHEN r.periode_finale THEN round((x.moyenne + (SELECT sum(z.moyenne_generale) FROM bulletin z WHERE z.eleve_id = x.eleve)) / (1 + (SELECT count(*) FROM bulletin z WHERE z.eleve_id = x.eleve)), 2) END,
                   count(*) OVER (PARTITION BY x.classe), s.heures, s.retards, CASE WHEN x.publie THEN direction END, CASE WHEN x.publie THEN least(now(), r.date_fin + 4 + time '10:00') END, CASE WHEN x.publie THEN least(now(), r.date_fin + 4 + time '10:00') END,
                   CASE WHEN x.publie THEN md5('bulletin' || x.id) END, CASE WHEN x.publie THEN 'LIBERE' ELSE 'NON_PUBLIE' END, ecole
            FROM (SELECT q.*, q.moyenne * 20 / note_max AS sur20, k.rang < (SELECT max(rang) FROM d_eleve) - 1 AS publie FROM d_bulletin q JOIN d_classe k ON k.id = q.classe) x,
                 LATERAL (SELECT (SELECT count(*) FROM appel_classe a WHERE a.classe_id = x.classe AND a.date_appel BETWEEN r.date_debut AND r.date_fin) AS cours, count(*) FILTER (WHERE b.type = 'ABSENCE' AND b.statut_justification <> 'JUSTIFIE') AS sans_excuse,
                                 count(*) FILTER (WHERE b.type = 'RETARD') AS retards,
                                 coalesce(sum(CASE WHEN b.creneau_id IS NOT NULL THEN 2 ELSE 2 * (SELECT count(*) FROM creneau_edt h WHERE h.classe_id = x.classe AND h.jour_semaine = jours[extract(isodow FROM b.date)::int] AND (h.heure_debut < '12:30') = (b.demi_journee = 'MATIN')) END) FILTER (WHERE b.type = 'ABSENCE'), 0) AS heures
                          FROM absence b WHERE b.eleve_id = x.eleve AND b.date BETWEEN r.date_debut AND r.date_fin) s
            WINDOW c AS (PARTITION BY x.classe ORDER BY x.moyenne DESC);
            INSERT INTO bulletin_matiere (bulletin_id, matiere_id, note_classe, note_composition, moyenne_matiere, coefficient, total_points, rang, enseignant, appreciation_matiere, etablissement_id)
            SELECT q.id, l.matiere, l.note_classe, l.note_composition, l.moyenne, l.coefficient, round(l.moyenne * l.coefficient, 4), CASE WHEN l.moyenne IS NOT NULL THEN rank() OVER (PARTITION BY l.classe, l.matiere ORDER BY round(l.moyenne, 2) DESC NULLS LAST) END, l.enseignant,
                   CASE WHEN l.moyenne * 20 / note_max >= 16 THEN 'Très bien' WHEN l.moyenne * 20 / note_max >= 14 THEN 'Bien' WHEN l.moyenne * 20 / note_max >= 12 THEN 'Assez bien' WHEN l.moyenne * 20 / note_max >= 10 THEN 'Passable' ELSE 'Doit progresser' END, ecole
            FROM d_ligne l JOIN d_bulletin q ON q.eleve = l.eleve;
        END LOOP;

        -- 14. Annonces et examens blancs -------------------------------------------------------------------------
        FOR r IN SELECT * FROM (VALUES ('Réunion des parents','Les parents sont invités à la réunion de rentrée, samedi à 9 h, dans la cour de l''école.', debut_an + 6),
                                       ('Congé de fin d''année','Les cours s''arrêtent le 22 décembre au soir et reprennent le 4 janvier.', make_date(premiere, 12, 18))) x(titre, texte, le) WHERE x.le < jour LOOP
            INSERT INTO annonce (expediteur_utilisateur_id, portee, titre, message, date_envoi, nombre_destinataires, etablissement_id)
            SELECT direction, 'ETABLISSEMENT', r.titre, r.texte, r.le + time '09:00', count(DISTINCT e.tuteur), ecole FROM d_eleve e WHERE e.admis RETURNING id INTO cible;
            INSERT INTO message_famille (id, etablissement_id, tuteur_id, utilisateur_id, eleve_id, annonce_id, type, canal, adresse, objet, contenu, statut, cree_le, prevu_le, envoye_le)
            SELECT DISTINCT ON (t.id) gen_random_uuid(), ecoles[numero], t.id, t.utilisateur_id, e.eleve, cible, 'ANNONCE', CASE WHEN t.utilisateur_id IS NULL THEN 'SMS' ELSE 'APPLICATION' END, CASE WHEN t.utilisateur_id IS NULL THEN t.telephone END, r.titre, r.texte,
                   CASE WHEN t.utilisateur_id IS NULL THEN 'ESSAI' ELSE 'DELIVRE' END, r.le + time '09:00', r.le + time '09:00', r.le + time '09:00' FROM d_eleve e JOIN tuteur t ON t.id = e.tuteur WHERE e.admis ORDER BY t.id, e.serie;
            INSERT INTO notification_interne (destinataire_utilisateur_id, type, titre, message, lue, date_creation, etablissement_id) VALUES (parent, 'INFO', r.titre, r.texte, false, r.le + time '09:00', ecole);
        END LOOP;
        IF NOT primaire THEN
            INSERT INTO session_examen (etablissement_id, annee_scolaire_id, type, libelle, date_debut, date_fin, date_limite_dossiers, centre)
            VALUES (ecole, annee, 'BLANC', CASE WHEN numero = 2 THEN 'DEF blanc' ELSE 'BAC blanc' END, make_date(premiere + 1, 3, 8), make_date(premiere + 1, 3, 12), make_date(premiere + 1, 2, 15), 'Dans l''école') RETURNING id INTO cible;
            INSERT INTO session_examen_classe (session_id, classe_id) SELECT cible, c.id FROM d_classe c WHERE c.pour = numero AND c.ordre IN (9, 12);
        END IF;
    END LOOP;
END
$demo$;

-- Ce qui vient d'être créé.
SELECT e.nom AS "École", (SELECT count(*) FROM classe c WHERE c.etablissement_id = e.id) AS "Classes", (SELECT count(*) FROM eleve l WHERE l.etablissement_id = e.id) AS "Élèves",
       (SELECT count(*) FROM enseignant p WHERE p.etablissement_id = e.id) AS "Enseignants", (SELECT count(*) FROM note n WHERE n.etablissement_id = e.id) AS "Notes",
       (SELECT count(*) FROM bulletin b WHERE b.etablissement_id = e.id) AS "Bulletins", (SELECT count(*) FROM paiement_scolarite p WHERE p.etablissement_id = e.id) AS "Reçus", (SELECT count(*) FROM absence a WHERE a.etablissement_id = e.id) AS "Absences"
FROM etablissement e WHERE e.id IN ('dddd0000-0000-0000-0000-0000000ec001', 'dddd0000-0000-0000-0000-0000000ec002', 'dddd0000-0000-0000-0000-0000000ec003') ORDER BY e.id;
