-- Données de test de l'espace université : « Université de démonstration », avec ses propres comptes.
--
-- Ne touche à aucun autre établissement. Relancer ce script efface la démonstration et la recrée à neuf,
-- avec des dates placées autour du jour courant. Tout est fait en une fois : en cas d'erreur, rien n'est enregistré.
-- Lancement : scripts/donnees-test/universite.cmd, ou l'outil de requête de pgAdmin sur la base locale.

SET client_encoding = 'UTF8';
SET client_min_messages = warning;

DO $demo$
DECLARE
    -- Mot de passe de tous les comptes : Password123!
    hache       CONSTANT text := '$2b$10$QByaXiYKMFODmuYRgEP4x.jL.DsDKuG1ov7kWvzOQBnPh6wh4rWhC';
    univ        CONSTANT uuid := 'dddd0000-0000-0000-0000-00000000de30';
    adresse     inet := inet_server_addr();
    jour        date := current_date;
    premiere    int;
    parite      int;
    sem         int;
    lundi       date;
    annee       uuid;
    precedente  uuid;
    debut_an    date;
    fin_an      date;
    direction   uuid;
    responsable uuid;
    scolarite   uuid;
    compte      uuid;
    faculte     uuid;
    unite       uuid;
    cible       uuid;
    r           record;
    i           int;
    reste       boolean;
    avance      boolean;
    n           bigint;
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
    IF to_regclass('univ_syllabus') IS NULL OR NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_utilisateur_role' AND pg_get_constraintdef(oid) LIKE '%BIBLIOTHECAIRE%') THEN
        RAISE EXCEPTION 'Les tables ou les rôles de l''espace université manquent dans cette base : démarrez DoniSo une fois sur cette base, puis relancez. Rien n''a été modifié.';
    END IF;

    -- 2. Efface la démonstration précédente, table par table, jusqu'à ce qu'il n'en reste rien -------------------
    UPDATE etablissement SET annee_scolaire_active_id = NULL WHERE id = univ;
    FOR passage IN 1..15 LOOP
        reste := false;
        avance := false;
        FOR r IN SELECT c.table_name FROM information_schema.columns c JOIN information_schema.tables t USING (table_schema, table_name)
                 WHERE c.table_schema = current_schema() AND c.column_name = 'etablissement_id' AND t.table_type = 'BASE TABLE' LOOP
            BEGIN
                EXECUTE format('DELETE FROM %I WHERE etablissement_id = $1', r.table_name) USING univ;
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
    DELETE FROM etablissement WHERE id = univ;

    -- 3. Université, comptes et réglages --------------------------------------------------------------------------
    INSERT INTO etablissement (id, nom, adresse, telephone, profil, carte_afficher_photo)
    VALUES (univ, 'Université de démonstration', 'Bamako, Mali', '20 00 00 00', 'UNIVERSITE', false);
    INSERT INTO utilisateur (etablissement_id, nom, prenom, login, mot_de_passe_hash, role, date_creation)
    VALUES (univ, 'Traoré', 'Aminata', 'direction.demo', hache, 'ADMINISTRATEUR', now()) RETURNING id INTO direction;
    INSERT INTO utilisateur (etablissement_id, nom, prenom, login, mot_de_passe_hash, role, date_creation)
    VALUES (univ, 'Keïta', 'Oumar', 'responsable.demo', hache, 'RESPONSABLE_PEDAGOGIQUE', now()) RETURNING id INTO responsable;
    INSERT INTO utilisateur (etablissement_id, nom, prenom, login, mot_de_passe_hash, role, date_creation)
    VALUES (univ, 'Coulibaly', 'Fanta', 'scolarite.demo', hache, 'SECRETARIAT', now()) RETURNING id INTO scolarite;
    -- Une aide saisie, ou un paiement reçu, par la première direction se valide ou s'annule par la seconde.
    INSERT INTO utilisateur (etablissement_id, nom, prenom, login, mot_de_passe_hash, role, date_creation)
    VALUES (univ, 'Konaté', 'Moussa', 'direction2.demo', hache, 'ADMINISTRATEUR', now());
    INSERT INTO utilisateur (etablissement_id, nom, prenom, login, mot_de_passe_hash, role, date_creation)
    VALUES (univ, 'Sissoko', 'Mariam', 'bibliothecaire.demo', hache, 'BIBLIOTHECAIRE', now());
    INSERT INTO univ_reglage_presence (etablissement_id, delai_heures, seuil_alerte, seuil_exclusion) VALUES (univ, 0, 10, 25);

    -- 4. Structure et maquettes -----------------------------------------------------------------------------------
    CREATE TEMP TABLE d_formation (code text PRIMARY KEY, prefixe text, id uuid, maquette uuid) ON COMMIT DROP;
    INSERT INTO univ_unite (etablissement_id, type, code, intitule) VALUES (univ, 'FACULTE', 'FST', 'Sciences et techniques') RETURNING id INTO faculte;
    INSERT INTO univ_unite (etablissement_id, parent_id, type, code, intitule) VALUES (univ, faculte, 'DEPARTEMENT', 'INFO', 'Informatique') RETURNING id INTO unite;
    INSERT INTO univ_formation (etablissement_id, unite_id, code, intitule, diplome, domaine, nombre_semestres)
    VALUES (univ, unite, 'L-INFO', 'Licence en informatique', 'LICENCE', 'Sciences et technologies', 6) RETURNING id INTO cible;
    INSERT INTO d_formation VALUES ('L-INFO', 'INF', cible, gen_random_uuid());
    INSERT INTO univ_formation (etablissement_id, unite_id, code, intitule, diplome, domaine, nombre_semestres)
    VALUES (univ, unite, 'LP-RES', 'Licence professionnelle réseaux', 'LICENCE_PRO', 'Sciences et technologies', 2) RETURNING id INTO cible;
    INSERT INTO d_formation VALUES ('LP-RES', 'RES', cible, gen_random_uuid());
    INSERT INTO univ_unite (etablissement_id, type, code, intitule) VALUES (univ, 'FACULTE', 'FSEG', 'Sciences économiques et de gestion') RETURNING id INTO faculte;
    INSERT INTO univ_unite (etablissement_id, parent_id, type, code, intitule) VALUES (univ, faculte, 'DEPARTEMENT', 'GEST', 'Gestion') RETURNING id INTO unite;
    INSERT INTO univ_formation (etablissement_id, unite_id, code, intitule, diplome, domaine, nombre_semestres)
    VALUES (univ, unite, 'L-GEST', 'Licence en gestion', 'LICENCE', 'Économie et gestion', 6) RETURNING id INTO cible;
    INSERT INTO d_formation VALUES ('L-GEST', 'GES', cible, gen_random_uuid());

    INSERT INTO univ_maquette (id, etablissement_id, formation_id, version, promotion, statut, soumise_par_id, soumise_le, validee_par_id, validee_le)
    SELECT maquette, univ, id, 1, 'Promotion ' || extract(year FROM jour)::int - 1, CASE code WHEN 'LP-RES' THEN 'SOUMISE' ELSE 'VALIDEE' END,
           responsable, now(), CASE code WHEN 'LP-RES' THEN NULL ELSE direction END, CASE code WHEN 'LP-RES' THEN NULL ELSE now() END
    FROM d_formation;

    -- Cinq UE de 6 crédits par semestre. Les deux dernières matières de chaque ligne sont les deux choix d'une même option.
    CREATE TEMP TABLE d_cours (formation text, semestre int, rang int, ue uuid DEFAULT gen_random_uuid(), ec uuid DEFAULT gen_random_uuid(), intitule text) ON COMMIT DROP;
    INSERT INTO d_cours (formation, semestre, rang, intitule)
    SELECT m.formation, m.semestre, x.rang, x.intitule
    FROM (VALUES
        ('L-INFO', 1, ARRAY['Algorithmique', 'Analyse', 'Architecture des ordinateurs', 'Techniques d''expression', 'Anglais technique', 'Arabe']),
        ('L-INFO', 2, ARRAY['Programmation en C', 'Algèbre linéaire', 'Systèmes d''exploitation', 'Probabilités', 'Anglais technique', 'Arabe']),
        ('L-INFO', 3, ARRAY['Structures de données', 'Bases de données', 'Réseaux', 'Statistiques', 'Développement web', 'Électronique']),
        ('L-INFO', 4, ARRAY['Programmation orientée objet', 'Administration de bases de données', 'Réseaux avancés', 'Recherche opérationnelle', 'Développement mobile', 'Infographie']),
        ('L-INFO', 5, ARRAY['Génie logiciel', 'Sécurité informatique', 'Compilation', 'Gestion de projet', 'Intelligence artificielle', 'Systèmes embarqués']),
        ('L-INFO', 6, ARRAY['Projet de fin d''études', 'Systèmes répartis', 'Droit du numérique', 'Entrepreneuriat', 'Science des données', 'Informatique en nuage']),
        ('L-GEST', 1, ARRAY['Comptabilité générale', 'Introduction à l''économie', 'Mathématiques financières', 'Techniques d''expression', 'Anglais des affaires', 'Arabe']),
        ('L-GEST', 2, ARRAY['Comptabilité des sociétés', 'Microéconomie', 'Statistiques descriptives', 'Droit des affaires', 'Anglais des affaires', 'Arabe']),
        ('L-GEST', 3, ARRAY['Comptabilité analytique', 'Macroéconomie', 'Marketing', 'Droit du travail', 'Informatique de gestion', 'Sociologie']),
        ('L-GEST', 4, ARRAY['Fiscalité', 'Gestion financière', 'Ressources humaines', 'Théorie des organisations', 'Commerce international', 'Logistique']),
        ('L-GEST', 5, ARRAY['Contrôle de gestion', 'Audit', 'Management stratégique', 'Gestion de projet', 'Finance islamique', 'Microfinance']),
        ('L-GEST', 6, ARRAY['Mémoire de fin d''études', 'Gestion de trésorerie', 'Éthique des affaires', 'Entrepreneuriat', 'Marchés financiers', 'Assurances']),
        ('LP-RES', 1, ARRAY['Administration système', 'Réseaux locaux', 'Sécurité des réseaux', 'Communication', 'Téléphonie IP', 'Fibre optique']),
        ('LP-RES', 2, ARRAY['Stage en entreprise', 'Supervision', 'Virtualisation', 'Gestion de projet', 'Réseaux sans fil', 'Informatique en nuage'])
    ) AS m (formation, semestre, cours) CROSS JOIN LATERAL unnest(m.cours) WITH ORDINALITY AS x (intitule, rang);
    INSERT INTO univ_ue (id, etablissement_id, maquette_id, semestre, code, intitule, nature, credits, groupe_option)
    SELECT c.ue, univ, f.maquette, c.semestre, f.prefixe || c.semestre || '0' || c.rang, c.intitule,
           CASE WHEN c.rang >= 5 THEN 'OPTIONNELLE' WHEN c.rang = 4 THEN 'TRANSVERSALE' ELSE 'FONDAMENTALE' END, 6, CASE WHEN c.rang >= 5 THEN 'Option ' || c.semestre END
    FROM d_cours c JOIN d_formation f ON f.code = c.formation;
    INSERT INTO univ_ec (id, etablissement_id, maquette_id, ue_id, code, intitule, coefficient, heures_cm, heures_td, heures_tpe)
    SELECT c.ec, univ, f.maquette, c.ue, 'EC-' || f.prefixe || c.semestre || '0' || c.rang, c.intitule, 1,
           CASE c.rang WHEN 1 THEN 30 ELSE 20 END, CASE c.rang WHEN 1 THEN 30 ELSE 20 END, 20
    FROM d_cours c JOIN d_formation f ON f.code = c.formation;

    -- 5. Années académiques : l'année en cours est ouverte, la précédente est clôturée ----------------------------
    premiere := extract(year FROM jour)::int - CASE WHEN extract(month FROM jour) >= 10 THEN 0 ELSE 1 END;
    FOR k IN 0..1 LOOP
        debut_an := make_date(premiere - 1 + k, 10, 1);
        fin_an := make_date(premiere + k, 7, 31);
        INSERT INTO annee_scolaire (etablissement_id, libelle, date_debut, date_fin, statut)
        VALUES (univ, (premiere - 1 + k) || '-' || (premiere + k), debut_an, fin_an, CASE k WHEN 1 THEN 'ACTIVE' ELSE 'ARCHIVEE' END) RETURNING id INTO annee;
        INSERT INTO univ_annee VALUES (annee, univ, CASE k WHEN 1 THEN 'OUVERTE' ELSE 'CLOTUREE' END);
        INSERT INTO univ_periode (etablissement_id, annee_id, semestre, type, debut, fin)
        SELECT univ, annee, p.semestre, p.type, make_date(premiere + k - p.recul, p.m1, p.j1), make_date(premiere + k, p.m2, p.j2)
        FROM (VALUES (1, 'COURS', 1, 10, 1, 1, 31), (1, 'SESSION_NORMALE', 0, 2, 1, 2, 14), (1, 'RATTRAPAGE', 0, 2, 20, 2, 27),
                     (2, 'COURS', 0, 3, 1, 6, 20), (2, 'SESSION_NORMALE', 0, 6, 22, 7, 5), (2, 'RATTRAPAGE', 0, 7, 15, 7, 25)
             ) AS p (semestre, type, recul, m1, j1, m2, j2);
        INSERT INTO univ_tarif (etablissement_id, annee_id, formation_id, niveau, montant, minimum)
        SELECT univ, annee, id, niveau, 150000, 50000 FROM d_formation, generate_series(1, CASE code WHEN 'LP-RES' THEN 1 ELSE 3 END) AS niveau;
        IF k = 0 THEN
            precedente := annee;
        END IF;
    END LOOP;
    UPDATE etablissement SET annee_scolaire_active_id = annee WHERE id = univ;
    parite := CASE WHEN extract(month FROM jour) BETWEEN 3 AND 9 THEN 2 ELSE 1 END;
    INSERT INTO univ_jour_ferie (etablissement_id, libelle, debut, fin)
    VALUES (univ, 'Noël', make_date(premiere, 12, 25), make_date(premiere, 12, 25)), (univ, 'Nouvel An', make_date(premiere + 1, 1, 1), make_date(premiere + 1, 1, 1)),
           (univ, 'Fête du Travail', make_date(premiere + 1, 5, 1), make_date(premiere + 1, 5, 1));

    -- 6. Étudiants ------------------------------------------------------------------------------------------------
    -- 1 à 20 : informatique, année 1 ; 21 à 28 : informatique, année 2 ; 29 à 40 : gestion, année 1 ; 41 à 45 : pas encore réinscrits.
    CREATE TEMP TABLE d_etudiant ON COMMIT DROP AS
    SELECT num, gen_random_uuid() AS id, gen_random_uuid() AS inscription, 'DEMO-' || lpad(num::text, 4, '0') AS matricule, noms[1 + (num - 1) % 19] AS nom,
           CASE num % 2 WHEN 1 THEN prenoms_f[1 + (num / 2) % 11] ELSE prenoms_m[1 + (num / 2 - 1) % 11] END AS prenom, CASE num % 2 WHEN 1 THEN 'F' ELSE 'M' END AS sexe,
           CASE WHEN num BETWEEN 29 AND 40 THEN 'L-GEST' ELSE 'L-INFO' END AS formation, CASE WHEN num BETWEEN 21 AND 28 THEN 2 WHEN num > 40 THEN NULL ELSE 1 END AS niveau,
           CASE WHEN num IN (19, 20) THEN 'EN_ATTENTE' ELSE 'VALIDEE' END AS statut
    FROM generate_series(1, 45) AS num;
    INSERT INTO eleve (id, etablissement_id, matricule, nom, prenom, date_naissance, lieu_naissance, sexe, adresse, statut_scolarite, statut_dossier, date_inscription_initiale)
    SELECT id, univ, matricule, nom, prenom, make_date(premiere - 19 - num % 4, 1 + num % 12, 1 + num % 28), (ARRAY['Bamako', 'Ségou', 'Sikasso', 'Kayes', 'Mopti'])[1 + num % 5], sexe,
           'Bamako', CASE num WHEN 40 THEN 'SORTI' ELSE 'ACTIF' END, CASE statut WHEN 'VALIDEE' THEN 'VALIDE' ELSE 'EN_ATTENTE' END,
           least(jour, make_date(premiere - CASE WHEN num BETWEEN 21 AND 28 OR num > 40 THEN 1 ELSE 0 END, 10, 1))
    FROM d_etudiant;
    INSERT INTO univ_coordonnees (eleve_id, etablissement_id, telephone, garant_nom, garant_lien, garant_telephone, mise_a_jour_le)
    SELECT id, univ, '70 00 00 ' || lpad(num::text, 2, '0'), 'Parent de ' || prenom, 'PERE', '60 00 00 ' || lpad(num::text, 2, '0'), now() FROM d_etudiant;
    FOR r IN SELECT * FROM d_etudiant WHERE num IN (1, 2, 33) ORDER BY num LOOP
        INSERT INTO utilisateur (etablissement_id, nom, prenom, login, mot_de_passe_hash, role, date_creation)
        VALUES (univ, r.nom, r.prenom, CASE r.num WHEN 1 THEN 'etudiant.demo' WHEN 2 THEN 'etudiant2.demo' ELSE 'etudiant3.demo' END, hache, 'ELEVE', now()) RETURNING id INTO compte;
        UPDATE eleve SET utilisateur_id = compte WHERE id = r.id;
    END LOOP;

    -- L'année précédente explique le passage en année 2 et la liste des étudiants à réinscrire.
    INSERT INTO univ_inscription (etablissement_id, annee_id, formation_id, maquette_id, eleve_id, niveau, type, statut, date_inscription, justification, montant, minimum, validee_par_id, validee_le)
    SELECT univ, precedente, f.id, f.maquette, e.id, 1, 'REPRISE', 'VALIDEE', make_date(premiere - 1, 10, 5), 'Données de test', 150000, 50000, scolarite, make_date(premiere - 1, 10, 5)
    FROM d_etudiant e JOIN d_formation f ON f.code = e.formation WHERE e.num BETWEEN 21 AND 28 OR e.num > 40;
    INSERT INTO univ_inscription (id, etablissement_id, annee_id, formation_id, maquette_id, eleve_id, niveau, type, statut, date_inscription, justification, montant, minimum,
                                  derogation_motif, derogation_echeance, derogation_par_id, validee_par_id, validee_le)
    SELECT e.inscription, univ, annee, f.id, f.maquette, e.id, e.niveau, CASE e.niveau WHEN 2 THEN 'PASSAGE' ELSE 'REPRISE' END, e.statut, make_date(premiere, 10, 1),
           CASE e.niveau WHEN 2 THEN 'Admis en année 2' ELSE 'Données de test' END, 150000, 50000, CASE e.num WHEN 18 THEN 'Bourse en attente de versement' END,
           CASE e.num WHEN 18 THEN least(jour + 30, fin_an) END, CASE e.num WHEN 18 THEN direction END, CASE e.statut WHEN 'VALIDEE' THEN scolarite END,
           CASE e.statut WHEN 'VALIDEE' THEN make_date(premiere, 10, 1) + time '10:00' END
    FROM d_etudiant e JOIN d_formation f ON f.code = e.formation WHERE e.niveau IS NOT NULL;
    INSERT INTO univ_inscription_ue (etablissement_id, inscription_id, ue_id)
    SELECT univ, e.inscription, c.ue FROM d_etudiant e JOIN d_cours c ON c.formation = e.formation AND c.semestre IN (2 * e.niveau - 1, 2 * e.niveau)
    WHERE c.rang < 5 OR c.rang = CASE WHEN e.num % 4 = 0 THEN 6 ELSE 5 END;
    -- 18 a une dérogation, 19 n'a versé qu'une partie du minimum, 20 n'a rien versé.
    INSERT INTO univ_versement (etablissement_id, inscription_id, numero, montant, mode, reference, date_versement, date_operation, recu_par_id)
    SELECT univ, inscription, 'V-' || extract(year FROM jour)::int || '-' || lpad(row_number() OVER (ORDER BY num)::text, 5, '0'),
           CASE WHEN num = 19 THEN 20000 WHEN num % 3 = 0 THEN 150000 WHEN num % 3 = 1 THEN 75000 ELSE 50000 END, CASE num % 2 WHEN 0 THEN 'ESPECES' ELSE 'MOBILE_MONEY' END,
           CASE num % 2 WHEN 1 THEN 'OM-' || 1000 + num END, make_date(premiere, 10, 1) + time '09:30', make_date(premiere, 10, 1), scolarite
    FROM d_etudiant WHERE niveau IS NOT NULL AND num NOT IN (18, 20);

    -- Finances : 40 % en novembre, 30 % en janvier, 30 % en avril ; les étrangers ont leurs propres frais, le numéro 16 en est un.
    INSERT INTO univ_reglage_finance (etablissement_id, statuts, caisse_exigee, relance_auto, relance_delai, relance_frequence,
                                      journal, compte_etudiants, compte_especes, compte_mobile_money, compte_virement, compte_cheque)
    VALUES (univ, E'Normal\nÉtranger', true, false, 7, 15,
            'ENC', '411', '571', '552', '521', '513');
    INSERT INTO univ_tranche (etablissement_id, annee_id, echeance, part)
    VALUES (univ, annee, make_date(premiere, 11, 15), 40), (univ, annee, make_date(premiere + 1, 1, 31), 30), (univ, annee, make_date(premiere + 1, 4, 30), 30);
    INSERT INTO univ_tarif (etablissement_id, annee_id, formation_id, niveau, montant, minimum, statut)
    SELECT univ, annee, formation_id, niveau, 250000, 50000, 'Étranger' FROM univ_tarif WHERE annee_id = annee AND statut = 'Normal';
    UPDATE univ_inscription SET statut_tarif = 'Étranger', montant = 250000 WHERE id = (SELECT inscription FROM d_etudiant WHERE num = 16);
    -- La caisse de la rentrée a été fermée avec 5 000 FCFA de moins.
    INSERT INTO univ_caisse (etablissement_id, caissier_id, jour, fond, ouverte_le, fermee_le, fermee_par_id, attendu, compte, explication)
    SELECT univ, scolarite, make_date(premiere, 10, 1), 10000, make_date(premiere, 10, 1) + time '08:00', make_date(premiere, 10, 1) + time '16:30', scolarite,
           10000 + sum(montant), 5000 + sum(montant), 'Erreur de monnaie rendue'
    FROM univ_versement WHERE etablissement_id = univ AND mode = 'ESPECES' RETURNING id INTO cible;
    UPDATE univ_versement SET caisse_id = cible WHERE etablissement_id = univ AND mode = 'ESPECES';
    -- La bourse du numéro 4 attend la direction ; la prise en charge du numéro 22 est validée. Leurs décisions n'ont pas de vrai fichier.
    INSERT INTO univ_remise (etablissement_id, inscription_id, type, pourcentage, montant, organisme, motif, fichier, nom_fichier, statut, saisie_le, saisie_par_id, decidee_le, decidee_par_id)
    SELECT univ, inscription, 'BOURSE', 50, 75000, 'CENOU', 'Liste des boursiers, décision n° 12', 'universite/remises/demonstration.pdf', 'decision-12.pdf', 'A_VALIDER', now(), scolarite, NULL::timestamp, NULL::uuid
    FROM d_etudiant WHERE num = 4
    UNION ALL
    SELECT univ, inscription, 'PRISE_EN_CHARGE', NULL, 60000, 'Entreprise de démonstration', 'Convention d''entreprise', 'universite/remises/demonstration.pdf', 'convention.pdf', 'VALIDEE', now(), scolarite, now(), direction
    FROM d_etudiant WHERE num = 22;
    -- Relevé mobile : la référence du numéro 3 a un autre montant, celle du numéro 5 manque, et deux paiements n'ont pas de reçu.
    INSERT INTO univ_paiement_mobile (etablissement_id, reference, montant, jour, telephone, matricule, importe_le)
    SELECT univ, v.reference, CASE e.num WHEN 3 THEN 140000 ELSE v.montant END, v.date_operation, '70 00 00 ' || lpad(e.num::text, 2, '0'), e.matricule, now()
    FROM univ_versement v JOIN d_etudiant e ON e.inscription = v.inscription_id WHERE v.mode = 'MOBILE_MONEY' AND e.num <> 5
    UNION ALL SELECT univ, 'OM-2001', 60000, jour, '70 00 00 18', 'DEMO-0018', now()
    UNION ALL SELECT univ, 'OM-2002', 25000, jour, '76 12 34 56', NULL, now();

    -- Réinscriptions autorisées ; 41 a déjà reçu son code : DEMO-CODE-TEST.
    INSERT INTO univ_reinscription (etablissement_id, annee_id, eleve_id, formation_id, niveau, decision, limite, code_empreinte)
    SELECT univ, annee, e.id, f.id, CASE e.num WHEN 43 THEN 1 ELSE 2 END, CASE e.num WHEN 43 THEN 'Redoublement, jury de juillet' ELSE 'Admis en année 2, jury de juillet' END,
           least(jour + 30, fin_an), CASE e.num WHEN 41 THEN encode(sha256(convert_to('DEMOCODETEST', 'UTF8')), 'hex') END
    FROM d_etudiant e JOIN d_formation f ON f.code = e.formation WHERE e.num BETWEEN 41 AND 43;

    -- Cartes imprimées pour dix étudiants ; celle du numéro 10 est déclarée perdue.
    INSERT INTO univ_carte (etablissement_id, inscription_id, version, code, etat, contenu, editee_le, editee_par_id)
    SELECT univ, e.inscription, 1, upper(substr(x.h, 1, 4) || '-' || substr(x.h, 5, 4) || '-' || substr(x.h, 9, 4)), CASE e.num WHEN 10 THEN 'PERDUE' ELSE 'ACTIVE' END,
           concat_ws(E'\n', e.matricule, e.nom, e.prenom, s.date_naissance::text, 'Licence en informatique', e.niveau, a.libelle, a.date_fin::text, ''), now(), scolarite
    FROM d_etudiant e JOIN eleve s ON s.id = e.id JOIN annee_scolaire a ON a.id = annee CROSS JOIN LATERAL (SELECT md5(e.inscription::text) AS h) x WHERE e.num <= 10;

    INSERT INTO univ_depart (etablissement_id, eleve_id, type, date_effet, retour_prevu, decision, saisi_par_id, saisi_le)
    SELECT univ, id, 'SUSPENSION', greatest(jour - 10, make_date(premiere, 10, 1)), jour + 60, 'Raison de santé, demande de l''étudiant', scolarite, now() FROM d_etudiant WHERE num = 39;
    INSERT INTO univ_depart (etablissement_id, eleve_id, type, motif, date_effet, decision, saisi_par_id, saisi_le)
    SELECT univ, id, 'SORTIE', 'ABANDON', greatest(jour - 15, make_date(premiere, 10, 1)), 'Lettre d''abandon reçue', scolarite, now() FROM d_etudiant WHERE num = 40;

    -- 7. Campagnes et candidatures --------------------------------------------------------------------------------
    INSERT INTO univ_campagne (etablissement_id, annee_id, formation_id, niveau, debut, fin, capacite, en_ligne)
    SELECT univ, annee, id, 1, make_date(premiere, 7, 1), make_date(premiere, 9, 30), 60, false FROM d_formation WHERE code = 'L-INFO';
    INSERT INTO univ_campagne (etablissement_id, annee_id, formation_id, niveau, debut, fin, capacite, en_ligne)
    SELECT univ, annee, id, 1, make_date(premiere, 7, 1), greatest(make_date(premiere, 10, 31), least(jour + 45, fin_an)), 40, true FROM d_formation WHERE code = 'L-GEST' RETURNING id INTO cible;
    INSERT INTO univ_campagne_piece (etablissement_id, campagne_id, intitule, obligatoire) VALUES (univ, cible, 'Copie du diplôme', false), (univ, cible, 'Extrait de naissance', false);
    INSERT INTO univ_candidature (etablissement_id, campagne_id, numero, statut, nom, prenom, date_naissance, lieu_naissance, sexe, nationalite, telephone, garant_nom, garant_lien,
                                  garant_telephone, diplome, diplome_numero, diplome_serie, diplome_annee, diplome_mention, diplome_moyenne, motif_decision, creee_par_id, decidee_par_id, decidee_le, creee_le)
    SELECT univ, cible, 'C-' || extract(year FROM jour)::int || '-0000' || c.k, c.statut, c.nom, c.prenom, make_date(premiere - 19, c.k, 10 + c.k), 'Bamako', c.sexe, 'Malienne', '76 00 00 0' || c.k,
           'Parent de ' || c.prenom, 'MERE', '66 00 00 0' || c.k, 'Baccalauréat', 'BAC-' || 4000 + c.k, 'Sciences économiques', premiere, c.mention, c.moyenne, c.motif, scolarite,
           CASE WHEN c.statut IN ('ADMISE', 'LISTE_ATTENTE', 'REFUSEE') THEN responsable END, CASE WHEN c.statut IN ('ADMISE', 'LISTE_ATTENTE', 'REFUSEE') THEN now() END, now()
    FROM (VALUES (1, 'SOUMISE', 'Ballo', 'Assitan', 'F', 'Bien', 14.5, NULL), (2, 'SOUMISE', 'Samaké', 'Issa', 'M', 'Passable', 10.8, NULL),
                 (3, 'SOUMISE', 'Diabaté', 'Mamadou', 'M', 'Assez bien', 12.7, NULL), (4, 'BROUILLON', 'Tounkara', 'Bintou', 'F', 'Passable', 11.2, NULL),
                 (5, 'ADMISE', 'Kouyaté', 'Ramata', 'F', 'Bien', 15.1, 'Très bon dossier'), (6, 'LISTE_ATTENTE', 'Berthé', 'Yacouba', 'M', 'Passable', 11.0, 'Places limitées'),
                 (7, 'REFUSEE', 'Konaté', 'Drissa', 'M', 'Passable', 10.0, 'Série non acceptée')) AS c (k, statut, nom, prenom, sexe, mention, moyenne, motif);

    -- 8. Groupes, enseignants et salles ---------------------------------------------------------------------------
    CREATE TEMP TABLE d_groupe (formation text, niveau int, semestre int, code text, id uuid DEFAULT gen_random_uuid()) ON COMMIT DROP;
    INSERT INTO d_groupe (formation, niveau, semestre, code)
    SELECT g.formation, g.niveau, 2 * g.niveau - 2 + p, g.code
    FROM (VALUES ('L-INFO', 1, 'CM1'), ('L-INFO', 1, 'TD1'), ('L-INFO', 1, 'TD2'), ('L-INFO', 2, 'CM1'), ('L-INFO', 2, 'TD1'), ('L-GEST', 1, 'CM1'), ('L-GEST', 1, 'TD1')) AS g (formation, niveau, code),
         generate_series(1, 2) AS p;
    INSERT INTO univ_groupe (id, etablissement_id, annee_id, formation_id, semestre, type, code, capacite)
    SELECT g.id, univ, annee, f.id, g.semestre, left(g.code, 2), g.code, CASE left(g.code, 2) WHEN 'CM' THEN 100 ELSE 30 END FROM d_groupe g JOIN d_formation f ON f.code = g.formation;
    INSERT INTO univ_groupe_membre (etablissement_id, groupe_id, inscription_id)
    SELECT univ, g.id, e.inscription FROM d_groupe g JOIN d_etudiant e ON e.formation = g.formation AND e.niveau = g.niveau
    WHERE e.statut = 'VALIDEE' AND e.num < 39 AND (g.code = 'CM1' OR g.formation <> 'L-INFO' OR g.niveau <> 1 OR g.code = CASE WHEN e.num <= 9 THEN 'TD1' ELSE 'TD2' END);

    CREATE TEMP TABLE d_enseignant (num int, id uuid) ON COMMIT DROP;
    FOR r IN SELECT * FROM (VALUES (1, 'Sidibé', 'Moussa', 'Informatique'), (2, 'Diarra', 'Mariam', 'Mathématiques'), (3, 'Maïga', 'Abdoulaye', 'Réseaux'),
                                   (4, 'Cissé', 'Salif', 'Lettres'), (5, 'Dembélé', 'Hawa', 'Comptabilité'), (6, 'Sanogo', 'Karim', 'Économie')) AS x (num, nom, prenom, specialite) LOOP
        compte := NULL;
        IF r.num <= 2 THEN
            INSERT INTO utilisateur (etablissement_id, nom, prenom, login, mot_de_passe_hash, role, date_creation)
            VALUES (univ, r.nom, r.prenom, CASE r.num WHEN 1 THEN 'enseignant.demo' ELSE 'enseignant2.demo' END, hache, 'ENSEIGNANT', now()) RETURNING id INTO compte;
        END IF;
        INSERT INTO enseignant (etablissement_id, utilisateur_id, matricule_enseignant, nom, prenom, specialite, telephone, date_embauche, statut)
        VALUES (univ, compte, 'DEMO-E' || r.num, r.nom, r.prenom, r.specialite, '75 00 00 0' || r.num, make_date(premiere - 5, 10, 1), 'ACTIF') RETURNING id INTO cible;
        INSERT INTO d_enseignant VALUES (r.num, cible);
    END LOOP;
    INSERT INTO univ_indisponibilite (etablissement_id, enseignant_id, debut, fin, jour, motif) SELECT univ, id, debut_an, fin_an, 3, 'Autre établissement' FROM d_enseignant WHERE num = 3;
    INSERT INTO salle (etablissement_id, nom, capacite, type_equipement)
    VALUES (univ, 'Amphi A', 200, 'Vidéoprojecteur'), (univ, 'Amphi B', 120, 'Vidéoprojecteur'), (univ, 'Salle 101', 40, NULL), (univ, 'Salle 102', 40, NULL), (univ, 'Salle 103', 40, 'Ordinateurs');

    -- 9. Emploi du temps publié : de trois semaines avant à trois semaines après aujourd'hui ----------------------
    CREATE TEMP TABLE d_modele ON COMMIT DROP AS
    SELECT gen_random_uuid() AS serie, m.*, c.ec, g.id AS groupe, t.id AS enseignant, s.id AS salle_id
    FROM (VALUES (1, 8, 'L-INFO', 1, 'CM1', 1, 1, 'Amphi A'), (1, 10, 'L-INFO', 1, 'CM1', 2, 2, 'Amphi A'), (1, 14, 'L-INFO', 1, 'TD1', 1, 1, 'Salle 101'), (1, 14, 'L-INFO', 1, 'TD2', 2, 2, 'Salle 102'),
                 (2, 8, 'L-INFO', 1, 'CM1', 3, 3, 'Amphi A'), (2, 10, 'L-INFO', 1, 'TD1', 2, 2, 'Salle 101'), (2, 10, 'L-INFO', 1, 'TD2', 1, 1, 'Salle 102'),
                 (3, 8, 'L-INFO', 1, 'CM1', 4, 4, 'Amphi A'), (3, 10, 'L-INFO', 1, 'CM1', 1, 1, 'Amphi A'),
                 (4, 8, 'L-INFO', 1, 'TD1', 3, 3, 'Salle 101'), (4, 10, 'L-INFO', 1, 'TD1', 1, 1, 'Salle 101'), (4, 14, 'L-INFO', 1, 'CM1', 5, 6, 'Amphi A'),
                 (5, 8, 'L-INFO', 1, 'TD2', 1, 1, 'Salle 102'), (5, 10, 'L-INFO', 1, 'TD1', 4, 4, 'Salle 101'),
                 (1, 14, 'L-INFO', 2, 'CM1', 2, 4, 'Amphi B'), (2, 8, 'L-INFO', 2, 'CM1', 1, 1, 'Amphi B'), (3, 8, 'L-INFO', 2, 'CM1', 3, 2, 'Amphi B'), (4, 8, 'L-INFO', 2, 'TD1', 2, 4, 'Salle 103'),
                 (5, 14, 'L-INFO', 2, 'CM1', 4, 5, 'Amphi B'), (6, 8, 'L-INFO', 2, 'CM1', 1, 1, 'Amphi B'), (6, 10, 'L-INFO', 2, 'TD1', 1, 1, 'Salle 103'),
                 (1, 8, 'L-GEST', 1, 'CM1', 1, 5, 'Amphi B'), (2, 10, 'L-GEST', 1, 'CM1', 2, 6, 'Amphi B'), (3, 10, 'L-GEST', 1, 'TD1', 1, 5, 'Salle 101'), (4, 8, 'L-GEST', 1, 'CM1', 3, 6, 'Amphi B'),
                 (5, 8, 'L-GEST', 1, 'CM1', 4, 5, 'Amphi B'), (6, 8, 'L-GEST', 1, 'TD1', 2, 6, 'Salle 101')) AS m (jour_semaine, heure, formation, niveau, code, rang, prof, salle)
         JOIN d_cours c ON c.formation = m.formation AND c.semestre = 2 * m.niveau - 2 + parite AND c.rang = m.rang
         JOIN d_groupe g ON g.formation = m.formation AND g.semestre = c.semestre AND g.code = m.code
         JOIN d_enseignant t ON t.num = m.prof JOIN salle s ON s.etablissement_id = univ AND s.nom = m.salle;
    INSERT INTO univ_affectation (etablissement_id, enseignant_id, ec_id, groupe_id) SELECT DISTINCT univ, enseignant, ec, groupe FROM d_modele;

    lundi := jour - (extract(isodow FROM jour)::int - 1);
    CREATE TEMP TABLE d_seance ON COMMIT DROP AS
    SELECT gen_random_uuid() AS id, row_number() OVER (ORDER BY x.date_cours, m.heure, m.formation, m.niveau, m.code) AS num, m.*, x.date_cours + make_time(m.heure, 0, 0) AS debut,
           x.date_cours + make_time(m.heure + 2, 0, 0) AS fin, m.formation = 'L-GEST' AND m.jour_semaine = 2 AND x.semaine = 1 AS reportee
    FROM d_modele m CROSS JOIN LATERAL (SELECT semaine, lundi + 7 * semaine + m.jour_semaine - 1 AS date_cours FROM generate_series(-3, 3) AS semaine) x
    WHERE NOT EXISTS (SELECT 1 FROM univ_jour_ferie j WHERE j.etablissement_id = univ AND x.date_cours BETWEEN j.debut AND j.fin)
      AND EXISTS (SELECT 1 FROM univ_periode p WHERE p.annee_id = annee AND p.type = 'COURS' AND p.semestre = parite AND x.date_cours BETWEEN p.debut AND p.fin);
    -- Les séances des dernières 24 heures restent sans appel, pour l'essayer ; celles de l'enseignant 6 ne l'ont jamais.
    ALTER TABLE d_seance ADD COLUMN appel boolean;
    UPDATE d_seance SET appel = fin < now() - interval '24 hours' AND prof <> 6;
    INSERT INTO univ_seance (id, etablissement_id, annee_id, serie_id, ec_id, enseignant_id, salle_id, type, debut, fin, statut, occupe, publiee, motif)
    SELECT id, univ, annee, serie, ec, enseignant, salle_id, left(code, 2), debut, fin, CASE WHEN reportee THEN 'REPORTEE' WHEN appel THEN 'FAITE' ELSE 'PLANIFIEE' END, NOT reportee, true,
           CASE WHEN reportee THEN 'Enseignant en mission' END FROM d_seance;
    INSERT INTO univ_seance_groupe (etablissement_id, seance_id, groupe_id, debut, fin, occupe) SELECT univ, id, groupe, debut, fin, NOT reportee FROM d_seance;

    -- 10. Appels, absences et justificatifs -----------------------------------------------------------------------
    INSERT INTO univ_appel (seance_id, etablissement_id, version, fait_le, fait_par_id)
    SELECT s.id, univ, 1, s.debut + interval '10 minutes', coalesce(t.utilisateur_id, scolarite) FROM d_seance s JOIN enseignant t ON t.id = s.enseignant WHERE s.appel;
    -- L'étudiant 1 approche du seuil dans le premier cours, le 5 le dépasse ; les autres sont rarement absents.
    INSERT INTO univ_presence (etablissement_id, seance_id, inscription_id, statut, minutes_retard, saisie_le)
    SELECT univ, x.seance, x.inscription, x.statut, CASE x.statut WHEN 'RETARD' THEN 15 END, x.debut + interval '10 minutes'
    FROM (SELECT s.id AS seance, s.debut, e.inscription, CASE
                     WHEN e.num = 5 AND s.rang = 1 THEN 'ABSENT'
                     WHEN e.num = 1 THEN CASE WHEN s.rang = 1 AND s.jour_semaine = 1 AND s.code = 'CM1' THEN 'ABSENT' ELSE 'PRESENT' END
                     WHEN (s.num * 37 + e.num * e.num * 11 + s.num * e.num) % 100 < 5 THEN 'ABSENT'
                     WHEN (s.num * 37 + e.num * e.num * 11 + s.num * e.num) % 100 < 10 THEN 'RETARD'
                     WHEN (s.num * 37 + e.num * e.num * 11 + s.num * e.num) % 100 = 10 THEN 'DISPENSE'
                     ELSE 'PRESENT' END AS statut
          FROM d_seance s JOIN univ_groupe_membre m ON m.groupe_id = s.groupe JOIN d_etudiant e ON e.inscription = m.inscription_id
          WHERE s.appel AND (s.rang < 5 OR e.num % 4 <> 0)) x;
    INSERT INTO univ_justificatif (etablissement_id, eleve_id, debut, fin, motif, statut, depose_le, depose_par_id)
    SELECT univ, e.id, max(s.debut)::date, max(s.debut)::date, 'Consultation médicale, papier remis au guichet', 'DEPOSE', now(), scolarite
    FROM d_etudiant e JOIN univ_presence p ON p.inscription_id = e.inscription AND p.statut = 'ABSENT' JOIN d_seance s ON s.id = p.seance_id WHERE e.num = 1 GROUP BY e.id;
    INSERT INTO univ_justificatif (etablissement_id, eleve_id, debut, fin, motif, statut, depose_le, depose_par_id, decide_le, decide_par_id)
    SELECT univ, e.id, min(s.debut)::date, min(s.debut)::date, 'Décès dans la famille', 'ACCEPTE', now(), scolarite, now(), scolarite
    FROM d_etudiant e JOIN univ_presence p ON p.inscription_id = e.inscription AND p.statut = 'ABSENT' JOIN d_seance s ON s.id = p.seance_id WHERE e.num = 5 GROUP BY e.id;

    -- 11. Règles de calcul, épreuves et notes du semestre en cours -------------------------------------------------
    INSERT INTO univ_reglage_evaluation (etablissement_id, credits_par_semestre, poids_controle_continu, poids_examen, seuil_validation, compensation_dans_ue, compensation_entre_ue,
                                         absence_justifiee, ec_conserves, rattrapage_remplace, note_retenue, arrondi, delai_saisie_jours, saisie_par_personnel)
    VALUES (univ, 30, 40, 60, 10, true, false, 'A_REMPLACER', true, 'EXAMEN', 'MEILLEURE', 'CENTIEME', 15, false);
    -- La gestion suit d'autres règles que l'informatique : contrôle continu seul, compensation entre UE à partir de 8.
    UPDATE univ_maquette SET poids_controle_continu = 100, poids_examen = 0, compensation_entre_ue = true, moyenne_ue_minimum = 8, rattrapage_remplace = 'MOYENNE_EC', credits_dette_max = 12
    WHERE id = (SELECT maquette FROM d_formation WHERE code = 'L-GEST');
    -- En informatique, la quatrième matière n'a pas d'examen.
    UPDATE univ_ec SET poids_controle_continu = 100 WHERE id IN (SELECT ec FROM d_cours WHERE formation = 'L-INFO' AND rang = 4);

    -- etat : A_SAISIR (aucune note), PARTIELLE (il en manque), COMPLETE. jours : ancienneté de l'épreuve.
    CREATE TEMP TABLE d_epreuve ON COMMIT DROP AS
    SELECT gen_random_uuid() AS id, m.*, c.ec, c.ue, 'EC-' || f.prefixe || c.semestre || '0' || c.rang AS code, CASE WHEN m.type = 'EXAMEN' AND m.jours = 0 THEN x.debut + 2 * m.rang - 1 ELSE least(greatest(jour - m.jours, p.debut), p.fin) END AS date_epreuve
    FROM (VALUES ('L-INFO', 1, 1, 1, 'DEVOIR', 'Devoir 1', 40, 20, 'PARTIELLE', 21), ('L-INFO', 1, 1, 2, 'TP', 'Travaux pratiques', 60, 20, 'COMPLETE', 3), ('L-INFO', 1, 1, 3, 'EXAMEN', 'Examen final', 100, 20, 'A_SAISIR', 0),
                 ('L-INFO', 1, 2, 1, 'INTERROGATION', 'Interrogation 1', 50, 10, 'COMPLETE', 24), ('L-INFO', 1, 2, 2, 'DEVOIR', 'Devoir', 50, 20, 'COMPLETE', 10), ('L-INFO', 1, 2, 3, 'EXAMEN', 'Examen final', 100, 20, 'A_SAISIR', 0),
                 ('L-INFO', 1, 3, 1, 'DEVOIR', 'Devoir', 100, 20, 'COMPLETE', 12), ('L-INFO', 1, 5, 1, 'INTERROGATION', 'Interrogation orale', 100, 20, 'COMPLETE', 15), ('L-INFO', 1, 6, 1, 'INTERROGATION', 'Interrogation orale', 100, 20, 'COMPLETE', 15),
                 ('L-INFO', 1, 4, 1, 'DEVOIR', 'Devoir', 40, 20, 'COMPLETE', 22), ('L-INFO', 1, 4, 2, 'EXPOSE', 'Exposé', 60, 20, 'COMPLETE', 9),
                 ('L-INFO', 2, 1, 1, 'PROJET', 'Mini-projet', 100, 20, 'COMPLETE', 8), ('L-INFO', 2, 1, 2, 'EXAMEN', 'Examen anticipé', 100, 20, 'PARTIELLE', 4), ('L-INFO', 2, 4, 1, 'DEVOIR', 'Devoir', 100, 20, 'COMPLETE', 11),
                 ('L-INFO', 2, 2, 1, 'TP', 'Travaux pratiques', 100, 20, 'COMPLETE', 13), ('L-INFO', 2, 3, 1, 'DEVOIR', 'Devoir', 100, 20, 'COMPLETE', 16), ('L-INFO', 2, 5, 1, 'PROJET', 'Site web', 100, 20, 'COMPLETE', 10), ('L-INFO', 2, 6, 1, 'TP', 'Travaux pratiques', 100, 20, 'COMPLETE', 10),
                 ('L-GEST', 1, 1, 1, 'DEVOIR', 'Devoir 1', 50, 20, 'COMPLETE', 23), ('L-GEST', 1, 1, 2, 'DEVOIR', 'Devoir 2', 50, 20, 'COMPLETE', 9),
                 ('L-GEST', 1, 2, 1, 'DEVOIR', 'Devoir', 100, 20, 'COMPLETE', 14), ('L-GEST', 1, 3, 1, 'DEVOIR', 'Devoir', 100, 20, 'COMPLETE', 13), ('L-GEST', 1, 4, 1, 'EXPOSE', 'Exposé', 100, 20, 'COMPLETE', 10),
                 ('L-GEST', 1, 5, 1, 'DEVOIR', 'Devoir', 100, 20, 'COMPLETE', 12), ('L-GEST', 1, 6, 1, 'DEVOIR', 'Devoir', 100, 20, 'COMPLETE', 12)
         ) AS m (formation, niveau, rang, ordre, type, intitule, poids, bareme, etat, jours)
         JOIN d_formation f ON f.code = m.formation
         JOIN d_cours c ON c.formation = m.formation AND c.semestre = 2 * m.niveau - 2 + parite AND c.rang = m.rang
         JOIN univ_periode p ON p.annee_id = annee AND p.semestre = parite AND p.type = 'COURS'
         JOIN univ_periode x ON x.annee_id = annee AND x.semestre = parite AND x.type = 'SESSION_NORMALE';
    UPDATE d_epreuve SET date_epreuve = date_epreuve + CASE WHEN date_epreuve < jour THEN 1 ELSE -1 END WHERE extract(isodow FROM date_epreuve) = 7 AND (type <> 'EXAMEN' OR jours > 0);
    INSERT INTO univ_evaluation (id, etablissement_id, annee_id, ec_id, ec_code, type, intitule, date_epreuve, poids, bareme)
    SELECT id, univ, annee, ec, code, type, intitule, date_epreuve, poids, bareme FROM d_epreuve;

    -- En gestion, l'étudiant 33 a deux UE trop basses pour être compensées, le 36 en a une compensée. En informatique, le 3 a une absence justifiée à remplacer.
    INSERT INTO univ_note (etablissement_id, evaluation_id, inscription_id, etat, valeur, version, saisie_le, saisie_par_id)
    SELECT univ, n.epreuve, n.inscription, n.etat, CASE n.etat WHEN 'NOTE' THEN n.valeur END, 1, n.date_epreuve + time '18:00', n.auteur
    FROM (SELECT v.id AS epreuve, e.inscription, v.date_epreuve, (SELECT t.utilisateur_id FROM univ_affectation a JOIN enseignant t ON t.id = a.enseignant_id WHERE a.ec_id = v.ec AND t.utilisateur_id IS NOT NULL LIMIT 1) AS auteur,
                 CASE WHEN v.formation = 'L-INFO' AND v.rang = 3 AND e.num = 3 THEN 'ABSENT_JUSTIFIE' WHEN v.formation = 'L-INFO' AND v.rang = 2 AND v.ordre = 1 AND e.num = 5 THEN 'ABSENT'
                      WHEN v.formation = 'L-INFO' AND v.rang = 4 AND v.ordre = 2 AND e.num = 7 THEN 'NON_REMISE' ELSE 'NOTE' END AS etat,
                 v.bareme / 20.0 * CASE WHEN e.num = 33 AND v.rang IN (1, 2) THEN 7 + v.ordre * 0.5 WHEN e.num = 36 THEN CASE v.rang WHEN 2 THEN 9 ELSE 13 END
                                        ELSE CASE v.formation WHEN 'L-GEST' THEN 10 ELSE 7 END + (e.num * e.num * 7 + e.num * 3 + v.rang * 13 + v.ordre * 5) % 17 / 2.0 END AS valeur
          FROM d_epreuve v JOIN univ_inscription_ue u ON u.ue_id = v.ue JOIN d_etudiant e ON e.inscription = u.inscription_id
          WHERE e.statut = 'VALIDEE' AND e.num < 39 AND (v.etat = 'COMPLETE' OR v.etat = 'PARTIELLE' AND e.num % 5 <> 0)) n;

    INSERT INTO univ_controle_notes (etablissement_id, annee_id, ec_code, session, statut, transmis_par_id, transmis_le, verrouille_par_id, verrouille_le)
    SELECT univ, annee, code, 1, CASE WHEN formation = 'L-INFO' AND niveau = 2 THEN 'TRANSMIS' ELSE 'VERROUILLE' END, NULL, now() - interval '2 days',
           CASE WHEN formation = 'L-INFO' AND niveau = 2 THEN NULL ELSE responsable END, CASE WHEN formation = 'L-INFO' AND niveau = 2 THEN NULL ELSE now() - interval '1 day' END
    FROM (SELECT DISTINCT formation, niveau, code FROM d_epreuve WHERE formation = 'L-GEST' OR rang = 4) c;
    -- L'enseignant s'est trompé sur une note déjà verrouillée : la correction attend une décision.
    INSERT INTO univ_correction_note (etablissement_id, evaluation_id, inscription_id, ancien_etat, ancienne_valeur, nouvel_etat, nouvelle_valeur, motif, statut, demandee_par_id, demandee_le)
    SELECT univ, v.id, e.inscription, n.etat, n.valeur, 'NOTE', least(n.valeur + 2, 20), 'Erreur d''addition sur la copie', 'DEMANDEE', scolarite, now()
    FROM d_epreuve v JOIN d_etudiant e ON e.num = 2 JOIN univ_note n ON n.evaluation_id = v.id AND n.inscription_id = e.inscription WHERE v.formation = 'L-INFO' AND v.niveau = 1 AND v.rang = 4 AND v.ordre = 1;

    -- Deux examens organisés : l'examen final de la première matière, convocations envoyées, et un examen anticipé déjà passé dont les copies
    -- anonymes sont en partie corrigées. Celui de la deuxième matière reste à organiser.
    CREATE TEMP TABLE d_examen ON COMMIT DROP AS
    SELECT v.*, s.id AS salle_id FROM d_epreuve v JOIN salle s ON s.etablissement_id = univ AND s.nom = CASE v.niveau WHEN 1 THEN 'Amphi A' ELSE 'Salle 103' END
    WHERE v.formation = 'L-INFO' AND v.rang = 1 AND v.type = 'EXAMEN';
    INSERT INTO univ_examen (evaluation_id, etablissement_id, debut, fin, anonyme, publie_le)
    SELECT id, univ, date_epreuve + time '16:00', date_epreuve + time '18:00', true, least(now(), date_epreuve - interval '10 days') FROM d_examen;
    INSERT INTO univ_examen_salle (etablissement_id, evaluation_id, salle_id, places) SELECT univ, id, salle_id, CASE niveau WHEN 1 THEN 60 ELSE 30 END FROM d_examen;
    INSERT INTO univ_examen_surveillant (etablissement_id, evaluation_id, salle_id, enseignant_id)
    SELECT univ, x.id, x.salle_id, t.id FROM d_examen x JOIN d_enseignant t ON t.num IN (2, CASE x.niveau WHEN 1 THEN 1 ELSE 4 END);
    INSERT INTO univ_examen_place (etablissement_id, evaluation_id, inscription_id, salle_id, numero, copie)
    SELECT univ, x.id, e.inscription, x.salle_id, row_number() OVER (PARTITION BY x.id ORDER BY e.nom, e.prenom, e.num), upper(translate(left(md5('copie' || x.niveau || '-' || e.num), 5), '0158b', 'GHJKM'))
    FROM d_examen x JOIN univ_inscription_ue u ON u.ue_id = x.ue JOIN d_etudiant e ON e.inscription = u.inscription_id WHERE e.statut = 'VALIDEE' AND e.num < 39;

    -- 12. Année précédente, entièrement notée et verrouillée --------------------------------------------------------
    -- 24 et 44 repassent une matière, 43 en repasse trois et redouble ; les autres ont tout validé.
    INSERT INTO univ_inscription_ue (etablissement_id, inscription_id, ue_id)
    SELECT univ, i.id, c.ue FROM univ_inscription i JOIN d_etudiant e ON e.id = i.eleve_id JOIN d_cours c ON c.formation = e.formation AND c.semestre IN (1, 2)
    WHERE i.annee_id = precedente AND (c.rang < 5 OR c.rang = CASE WHEN e.num % 4 = 0 THEN 6 ELSE 5 END);
    CREATE TEMP TABLE d_echec ON COMMIT DROP AS
    SELECT * FROM (VALUES (24, 1, 2, 13), (44, 2, 3, 8), (43, 1, 1, 7), (43, 1, 2, 9), (43, 2, 1, 6)) AS x (num, semestre, rang, rattrapage);
    CREATE TEMP TABLE d_ancienne ON COMMIT DROP AS
    SELECT gen_random_uuid() AS id, c.ec, c.ue, c.semestre, c.rang, 'EC-INF' || c.semestre || '0' || c.rang AS code, t.type, t.intitule, t.poids,
           CASE t.type WHEN 'DEVOIR' THEN p.debut + 45 + c.rang WHEN 'EXAMEN' THEN p.debut + c.rang ELSE p.debut + 1 END AS date_epreuve
    FROM d_cours c CROSS JOIN (VALUES ('DEVOIR', 'Devoir', 100, 'COURS'), ('EXAMEN', 'Examen final', 100, 'SESSION_NORMALE'), ('RATTRAPAGE', 'Rattrapage', NULL, 'RATTRAPAGE')) AS t (type, intitule, poids, periode)
         JOIN univ_periode p ON p.annee_id = precedente AND p.semestre = c.semestre AND p.type = t.periode
    WHERE c.formation = 'L-INFO' AND c.semestre <= 2 AND (t.type <> 'EXAMEN' OR c.rang <> 4)
      AND (t.type <> 'RATTRAPAGE' OR EXISTS (SELECT 1 FROM d_echec x WHERE x.semestre = c.semestre AND x.rang = c.rang));
    INSERT INTO univ_evaluation (id, etablissement_id, annee_id, ec_id, ec_code, type, intitule, date_epreuve, poids, bareme)
    SELECT id, univ, precedente, ec, code, type, intitule, date_epreuve, poids, 20 FROM d_ancienne;
    INSERT INTO univ_note (etablissement_id, evaluation_id, inscription_id, etat, valeur, version, saisie_le)
    SELECT univ, a.id, i.id, 'NOTE', CASE WHEN a.type = 'RATTRAPAGE' THEN x.rattrapage WHEN x.num IS NOT NULL THEN CASE a.type WHEN 'DEVOIR' THEN 8 ELSE 6.5 END
                                          ELSE 10 + (e.num * e.num * 5 + e.num * 3 + a.rang * 7 + a.semestre * 11 + length(a.type) * 5) % 15 / 2.0 END, 1, a.date_epreuve + time '18:00'
    FROM d_ancienne a JOIN univ_inscription_ue u ON u.ue_id = a.ue JOIN univ_inscription i ON i.id = u.inscription_id AND i.annee_id = precedente JOIN d_etudiant e ON e.id = i.eleve_id
         LEFT JOIN d_echec x ON x.num = e.num AND x.semestre = a.semestre AND x.rang = a.rang
    WHERE a.type <> 'RATTRAPAGE' OR x.num IS NOT NULL;
    INSERT INTO univ_controle_notes (etablissement_id, annee_id, ec_code, session, statut, transmis_le, verrouille_par_id, verrouille_le)
    SELECT univ, precedente, code, CASE type WHEN 'RATTRAPAGE' THEN 2 ELSE 1 END, 'VERROUILLE', max(date_epreuve) + time '18:00', responsable, max(date_epreuve) + 1 + time '10:00'
    FROM d_ancienne GROUP BY code, CASE type WHEN 'RATTRAPAGE' THEN 2 ELSE 1 END;

    -- 13. Le jury de gestion est constitué et toutes ses notes sont verrouillées : son président, le responsable, peut l'ouvrir ---------
    INSERT INTO univ_jury (etablissement_id, annee_id, formation_id, semestre, session, statut, president_id)
    SELECT univ, annee, id, 1, 1, 'PREPARE', responsable FROM d_formation WHERE code = 'L-GEST' RETURNING id INTO cible;
    INSERT INTO univ_jury_membre (etablissement_id, jury_id, utilisateur_id)
    SELECT univ, cible, id FROM utilisateur WHERE etablissement_id = univ AND login IN ('direction.demo', 'enseignant.demo');

    -- 14. Quatre étudiants ont fini la licence en gestion l'année précédente ---------------------------------------
    -- 46 est prêt, 47 attend le quitus de la bibliothèque, 48 doit encore des frais, 49 a ses deux premières années à faire reconnaître.
    CREATE TEMP TABLE d_diplome ON COMMIT DROP AS
    SELECT x.*, gen_random_uuid() AS id, gen_random_uuid() AS inscription, 'DEMO-' || lpad(num::text, 4, '0') AS matricule
    FROM (VALUES (46, 'Diarra', 'Aïssata', 'F', 14.5), (47, 'Coulibaly', 'Moussa', 'M', 12.25), (48, 'Sangaré', 'Kadiatou', 'F', 11), (49, 'Touré', 'Seydou', 'M', 13)) AS x (num, nom, prenom, sexe, moyenne);
    INSERT INTO eleve (id, etablissement_id, matricule, nom, prenom, date_naissance, lieu_naissance, sexe, adresse, statut_scolarite, statut_dossier, date_inscription_initiale)
    SELECT id, univ, matricule, nom, prenom, make_date(premiere - 23, num % 12 + 1, num % 28 + 1), 'Bamako', sexe, 'Bamako', 'ACTIF', 'VALIDE', make_date(premiere - 1, 10, 1) FROM d_diplome;
    INSERT INTO utilisateur (etablissement_id, nom, prenom, login, mot_de_passe_hash, role, date_creation)
    SELECT univ, nom, prenom, 'diplome.demo', hache, 'ELEVE', now() FROM d_diplome WHERE num = 46 RETURNING id INTO compte;
    UPDATE eleve SET utilisateur_id = compte WHERE id = (SELECT id FROM d_diplome WHERE num = 46);
    INSERT INTO univ_inscription (id, etablissement_id, annee_id, formation_id, maquette_id, eleve_id, niveau, type, statut, date_inscription, justification, montant, minimum, validee_par_id, validee_le)
    SELECT d.inscription, univ, precedente, f.id, f.maquette, d.id, 3, 'REPRISE', 'VALIDEE', make_date(premiere - 1, 10, 5), 'Données de test', 150000, 50000, scolarite, make_date(premiere - 1, 10, 5)
    FROM d_diplome d JOIN d_formation f ON f.code = 'L-GEST';
    INSERT INTO univ_inscription_ue (etablissement_id, inscription_id, ue_id)
    SELECT univ, d.inscription, c.ue FROM d_diplome d JOIN d_cours c ON c.formation = 'L-GEST' AND c.semestre IN (5, 6) AND c.rang <= 5;
    INSERT INTO univ_versement (etablissement_id, inscription_id, numero, montant, mode, date_versement, date_operation, recu_par_id)
    SELECT univ, inscription, 'V-' || premiere - 1 || '-' || lpad((num - 45)::text, 5, '0'), CASE num WHEN 48 THEN 125000 ELSE 150000 END, 'ESPECES', make_date(premiere - 1, 10, 5) + time '09:30', make_date(premiere - 1, 10, 5), scolarite FROM d_diplome;
    FOR sem IN 5..6 LOOP
        INSERT INTO univ_jury (etablissement_id, annee_id, formation_id, semestre, session, statut, president_id, ouvert_le)
        SELECT univ, precedente, id, sem, 1, 'SIGNE', responsable, make_date(premiere, CASE sem WHEN 5 THEN 2 ELSE 7 END, 16) + time '09:00' FROM d_formation WHERE code = 'L-GEST' RETURNING id INTO cible;
        INSERT INTO univ_jury_membre (etablissement_id, jury_id, utilisateur_id) VALUES (univ, cible, direction);
        INSERT INTO univ_pv (etablissement_id, jury_id, version, numero, entete, signe_le, signe_par_id, en_vigueur, publication_le, prevenus)
        SELECT univ, cible, 1, 'PV-' || premiere || '-' || lpad((sem - 4)::text, 5, '0'),
               json_build_object('universite', 'Université de démonstration', 'formation', 'Licence en gestion', 'annee', premiere - 1 || '-' || premiere, 'semestre', sem, 'session', 1, 'ouvertLe', j.ouvert_le,
                                 'president', 'Oumar Keïta', 'membres', json_build_array('Aminata Traoré'), 'regles', json_build_array())::text,
               j.ouvert_le + interval '2 hours', responsable, true, CASE sem WHEN 5 THEN j.ouvert_le + interval '3 hours' ELSE now() - interval '5 days' END, true
        FROM univ_jury j WHERE j.id = cible RETURNING id INTO compte;
        INSERT INTO univ_pv_ligne (etablissement_id, pv_id, inscription_id, eleve_id, decision, detail)
        SELECT univ, compte, d.inscription, d.id, 'VALIDE',
               json_build_object('inscriptionId', d.inscription, 'matricule', d.matricule, 'nom', d.nom, 'prenom', d.prenom, 'points', json_build_array(), 'manquants', 0, 'proposee', 'VALIDE', 'decision', 'VALIDE',
                                 'resultat', json_build_object('moyenne', d.moyenne, 'creditsAcquis', 30, 'credits', 30, 'complet', true, 'ues',
                                                               (SELECT json_agg(json_build_object('ueId', c.ue, 'code', 'GES' || sem || '0' || c.rang, 'intitule', c.intitule, 'credits', 6, 'moyenne', d.moyenne,
                                                                                                  'etat', 'VALIDEE', 'ecs',
                                                                                                  json_build_array(json_build_object('ecId', c.ec, 'code', 'EC-GES' || sem || '0' || c.rang, 'intitule', c.intitule,
                                                                                                                                     'coefficient', 1, 'moyenne', d.moyenne, 'etat', 'REUSSI', 'aRepasser', false))) ORDER BY c.rang)
                                                                FROM d_cours c WHERE c.formation = 'L-GEST' AND c.semestre = sem AND c.rang <= 5)))::text
        FROM d_diplome d;
    END LOOP;
    INSERT INTO univ_semestre_reconnu (etablissement_id, eleve_id, formation_id, semestre, moyenne, reference, reconnu_le, reconnu_par_id)
    SELECT univ, d.id, f.id, x.semestre, d.moyenne, 'Relevés papier des deux premières années', now(), responsable
    FROM d_diplome d JOIN d_formation f ON f.code = 'L-GEST' CROSS JOIN generate_series(1, 4) AS x(semestre) WHERE d.num <> 49;
    INSERT INTO univ_quitus (etablissement_id, eleve_id, formation_id, service, donne_le, enregistre_par_id)
    SELECT univ, d.id, f.id, 'Bibliothèque', now(), scolarite FROM d_diplome d JOIN d_formation f ON f.code = 'L-GEST' WHERE d.num <> 47;
    UPDATE univ_formation SET competences = E'Tenir et analyser la comptabilité d''une entreprise.\nPréparer un budget et suivre la trésorerie.\nPrésenter un dossier de gestion à l''oral et à l''écrit.'
    WHERE id = (SELECT id FROM d_formation WHERE code = 'L-GEST');
    -- Les modèles de l'attestation et du diplôme sont validés ; celui du supplément reste à valider.
    INSERT INTO univ_modele_document (etablissement_id, type, entete, titre, corps, signataire, fonction, paysage, valide_par_id, valide_le)
    VALUES (univ, 'ATTESTATION', E'République du Mali\nUn Peuple, Un But, Une Foi', 'ATTESTATION DE RÉUSSITE',
            E'L''université atteste que\n# {prenom} {nom}\n{ne} le {date_naissance} à {lieu_naissance}\nmatricule {matricule}\na obtenu le diplôme de\n# {diplome}\n{formation}\nDomaine : {domaine}\nAnnée académique {annee}, {credits} crédits\nMention : {mention}\nCette attestation est délivrée pour servir et valoir ce que de droit.',
            'Aminata Traoré', 'La Directrice', false, direction, now()),
           (univ, 'DIPLOME', E'République du Mali\nUn Peuple, Un But, Une Foi', 'DIPLÔME',
            E'Vu les procès-verbaux des jurys, le diplôme de\n# {diplome}\n{formation}\nDomaine : {domaine}\nest décerné à\n# {prenom} {nom}\n{ne} le {date_naissance} à {lieu_naissance}\nau titre de l''année académique {annee}\nMention : {mention}',
            'Aminata Traoré', 'La Directrice', true, direction, now());

    -- 15. Demandes et réclamations, à différentes étapes ------------------------------------------------------------
    CREATE TEMP TABLE d_type ON COMMIT DROP AS
    SELECT gen_random_uuid() AS id, x.* FROM (VALUES
        (0, 'Attestation d''inscription', 'SIMPLE', 3, 'SCOLARITE', NULL), (1, 'Attestation de réussite', 'SIMPLE', 5, 'SCOLARITE', NULL), (2, 'Relevé de notes', 'SIMPLE', 5, 'SCOLARITE', NULL),
        (3, 'Duplicata d''un document', 'SIMPLE', 7, 'SCOLARITE', 'Déclaration de perte'), (4, 'Contestation d''une note', 'CONTESTATION', 10, 'ENSEIGNANT,PEDAGOGIE', NULL),
        (5, 'Changement de filière', 'CHANGEMENT_FILIERE', 15, 'PEDAGOGIE,SCOLARITE,DIRECTION', NULL), (6, 'Transfert vers un autre établissement', 'TRANSFERT', 15, 'SCOLARITE,DIRECTION', NULL),
        (7, 'Mes données personnelles (consultation, correction, opposition)', 'SIMPLE', 30, 'SCOLARITE,DIRECTION', NULL)
    ) AS x (position, intitule, nature, delai, circuit, piece);
    INSERT INTO univ_type_demande (id, etablissement_id, position, intitule, nature, delai_jours, circuit, piece, actif) SELECT id, univ, position, intitule, nature, delai, circuit, piece, true FROM d_type;
    INSERT INTO univ_reglage_demande (etablissement_id, contestation_jours, remontee_jours) VALUES (univ, 15, 5);
    -- L'enseignant qui a donné le premier cours du dernier semestre de gestion répond à la contestation de ce cours.
    INSERT INTO univ_groupe (etablissement_id, annee_id, formation_id, semestre, type, code, capacite) SELECT univ, precedente, id, 6, 'CM', 'CM1', 100 FROM d_formation WHERE code = 'L-GEST' RETURNING id INTO cible;
    INSERT INTO univ_affectation (etablissement_id, enseignant_id, ec_id, groupe_id)
    SELECT univ, t.id, c.ec, cible FROM d_cours c JOIN d_enseignant t ON t.num = 1 WHERE c.formation = 'L-GEST' AND c.semestre = 6 AND c.rang = 1;
    INSERT INTO univ_demande (etablissement_id, numero, type_id, eleve_id, message, cible, formation_id, statut, deposee_le, echeance, circuit, etape, etape_depuis, remontee_le, reponse, close_le, close_par_id)
    SELECT univ, 'DEM-' || extract(year FROM jour) || '-' || lpad(x.n::text, 5, '0'), t.id, e.id, x.message, CASE t.nature WHEN 'CHANGEMENT_FILIERE' THEN 'Licence en gestion' WHEN 'TRANSFERT' THEN 'Université de Ségou' END,
           CASE t.nature WHEN 'CHANGEMENT_FILIERE' THEN (SELECT id FROM d_formation WHERE code = 'L-GEST') END, x.statut, now() - x.age * interval '1 day', jour - x.age + t.delai, t.circuit, x.etape,
           now() - x.age_etape * interval '1 day', CASE WHEN x.remontee THEN now() - interval '1 day' END, x.reponse, CASE WHEN x.close THEN now() - interval '1 day' END,
           CASE WHEN x.close THEN CASE x.statut WHEN 'RETIREE' THEN (SELECT utilisateur_id FROM eleve WHERE id = e.id) ELSE scolarite END END
    FROM (VALUES (1, 3, 6, 'Ma famille déménage à Ségou.', 'RETIREE', 12, 0, 12, false, NULL, true), (2, 2, 2, 'Pour une demande de bourse.', 'EN_COURS', 8, 0, 8, true, NULL, false),
                 (3, 1, 0, 'Pour ouvrir un compte à la banque.', 'ACCEPTEE', 6, 0, 6, false, 'Passez la retirer au guichet, de 8 h à 12 h.', true),
                 (4, 3, 5, 'La gestion correspond mieux à mon projet professionnel.', 'EN_COURS', 3, 1, 1, false, NULL, false),
                 (5, 1, 2, 'Pour un dossier de stage.', 'RECUE', 1, 0, 1, false, NULL, false)) AS x (n, num, type, message, statut, age, etape, age_etape, remontee, reponse, close)
         JOIN d_type t ON t.position = x.type JOIN d_etudiant e ON e.num = x.num;
    INSERT INTO univ_demande_avis (etablissement_id, demande_id, etape, favorable, commentaire, donne_le, donne_par_id)
    SELECT univ, id, 0, true, 'Bon dossier : il reste des places en gestion.', now() - interval '1 day', responsable FROM univ_demande WHERE etablissement_id = univ AND etape = 1;
    INSERT INTO univ_demande (etablissement_id, numero, type_id, eleve_id, message, cible, pv_id, ec_id, statut, deposee_le, echeance, circuit, etape, etape_depuis)
    SELECT univ, 'DEM-' || extract(year FROM jour) || '-00006', t.id, d.id, 'La deuxième partie de ma copie ne semble pas avoir été comptée.',
           c.intitule || ' : ' || replace(to_char(d.moyenne, 'FM90.00'), '.', ',') || ', semestre 6, première session, ' || premiere - 1 || '-' || premiere, compte, c.ec, 'RECUE', now(), jour + t.delai, t.circuit, 0, now()
    FROM d_type t JOIN d_diplome d ON d.num = 46 JOIN d_cours c ON c.formation = 'L-GEST' AND c.semestre = 6 AND c.rang = 1 WHERE t.nature = 'CONTESTATION';

    -- 16. Stages et mémoires : deux étudiants en dernière année de gestion, dont un thème qui ressemble à l'autre ------
    CREATE TEMP TABLE d_stagiaire ON COMMIT DROP AS
    SELECT x.*, gen_random_uuid() AS id, gen_random_uuid() AS inscription, 'DEMO-' || lpad(num::text, 4, '0') AS matricule
    FROM (VALUES (50, 'Koné', 'Djénéba', 'F'), (51, 'Sissoko', 'Bakary', 'M')) AS x (num, nom, prenom, sexe);
    INSERT INTO eleve (id, etablissement_id, matricule, nom, prenom, date_naissance, lieu_naissance, sexe, adresse, statut_scolarite, statut_dossier, date_inscription_initiale)
    SELECT id, univ, matricule, nom, prenom, make_date(premiere - 22, 3, num - 40), 'Bamako', sexe, 'Bamako', 'ACTIF', 'VALIDE', debut_an FROM d_stagiaire;
    INSERT INTO utilisateur (etablissement_id, nom, prenom, login, mot_de_passe_hash, role, date_creation)
    SELECT univ, nom, prenom, 'stagiaire.demo', hache, 'ELEVE', now() FROM d_stagiaire WHERE num = 50 RETURNING id INTO compte;
    UPDATE eleve SET utilisateur_id = compte WHERE id = (SELECT id FROM d_stagiaire WHERE num = 50);
    INSERT INTO univ_inscription (id, etablissement_id, annee_id, formation_id, maquette_id, eleve_id, niveau, type, statut, date_inscription, justification, montant, minimum, validee_par_id, validee_le)
    SELECT d.inscription, univ, annee, f.id, f.maquette, d.id, 3, 'REPRISE', 'VALIDEE', debut_an, 'Données de test', 150000, 50000, scolarite, debut_an FROM d_stagiaire d JOIN d_formation f ON f.code = 'L-GEST';
    INSERT INTO univ_inscription_ue (etablissement_id, inscription_id, ue_id) SELECT univ, d.inscription, c.ue FROM d_stagiaire d JOIN d_cours c ON c.formation = 'L-GEST' AND c.semestre IN (5, 6) AND c.rang <= 5;
    INSERT INTO univ_semestre_reconnu (etablissement_id, eleve_id, formation_id, semestre, moyenne, reference, reconnu_le, reconnu_par_id)
    SELECT univ, d.id, f.id, x.semestre, 12, 'Relevés papier des deux premières années', now(), responsable FROM d_stagiaire d JOIN d_formation f ON f.code = 'L-GEST' CROSS JOIN generate_series(1, 4) AS x(semestre);
    INSERT INTO univ_versement (etablissement_id, inscription_id, numero, montant, mode, date_versement, date_operation, recu_par_id)
    SELECT univ, inscription, 'V-' || premiere || '-9' || lpad(num::text, 4, '0'), 150000, 'ESPECES', debut_an + time '09:30', debut_an, scolarite FROM d_stagiaire;
    INSERT INTO univ_entreprise (etablissement_id, nom, secteur, adresse, representant, telephone, archivee)
    VALUES (univ, 'Pharmacie du Fleuve', 'Santé', 'ACI 2000, Bamako', 'Fatou Coulibaly', '20 00 00 11', false), (univ, 'Pharmacie Djoliba', 'Santé', 'Angoulême, Ségou', 'Mamadou Kanté', '20 00 00 12', false),
           (univ, 'Cabinet Niger Conseil', 'Conseil', 'Hippodrome, Bamako', 'Rokia Sow', '20 00 00 13', false);
    INSERT INTO univ_stage (etablissement_id, numero, inscription_id, entreprise_id, encadreur_id, sujet, debut, fin, maitre, maitre_telephone, signe_etudiant, signe_entreprise, signe_universite, cree_le, cree_par_id)
    SELECT univ, 'STG-' || extract(year FROM jour) || '-' || lpad((d.num - 49)::text, 5, '0'), d.inscription, e.id, t.id, x.sujet, least(jour + 15, fin_an - 45), least(jour + 75, fin_an), x.maitre, '70 00 01 0' || d.num - 49,
           jour, CASE d.num WHEN 50 THEN jour END, CASE d.num WHEN 50 THEN jour END, now(), scolarite
    FROM (VALUES (50, 'Pharmacie du Fleuve', 1, 'Suivre les entrées et les sorties de médicaments.', 'Seydou Fofana'),
                 (51, 'Pharmacie Djoliba', 5, 'Préparer les commandes et contrôler les livraisons.', 'Oumou Camara')) AS x (num, entreprise, enseignant, sujet, maitre)
         JOIN d_stagiaire d ON d.num = x.num JOIN univ_entreprise e ON e.etablissement_id = univ AND e.nom = x.entreprise JOIN d_enseignant t ON t.num = x.enseignant;
    INSERT INTO univ_memoire (etablissement_id, inscription_id, genre, theme, resume, directeur_souhaite_id, statut, propose_le, decide_le, decide_par_id, ec_id, directeur_id)
    SELECT univ, d.inscription, 'MEMOIRE', x.theme, x.resume, t.id, x.statut, now() - x.age * interval '1 day', CASE x.statut WHEN 'VALIDE' THEN now() - interval '9 days' END,
           CASE x.statut WHEN 'VALIDE' THEN responsable END, CASE x.statut WHEN 'VALIDE' THEN c.ec END, CASE x.statut WHEN 'VALIDE' THEN t.id END
    FROM (VALUES (50, 1, 'VALIDE', 12, 'Gestion des stocks de médicaments dans les pharmacies de Bamako', 'Des médicaments manquent ou se périment. Le travail compare trois pharmacies et propose une méthode de commande.'),
                 (51, 5, 'PROPOSE', 1, 'La gestion du stock de médicaments dans une pharmacie de Ségou', 'La pharmacie veut réduire les pertes de médicaments périmés.')) AS x (num, enseignant, statut, age, theme, resume)
         JOIN d_stagiaire d ON d.num = x.num JOIN d_enseignant t ON t.num = x.enseignant JOIN d_cours c ON c.formation = 'L-GEST' AND c.semestre = 6 AND c.rang = 1;
    INSERT INTO univ_memoire_rendez_vous (etablissement_id, memoire_id, jour, compte_rendu, prochain, note_le, note_par_id)
    SELECT univ, m.id, jour - x.age, x.texte, jour - x.age + 7, now(), (SELECT utilisateur_id FROM enseignant WHERE id = m.directeur_id)
    FROM univ_memoire m CROSS JOIN (VALUES (8, 'Plan discuté. Choisir les trois pharmacies à visiter.'), (1, 'Plan accepté. Rédiger la première partie.')) AS x (age, texte) WHERE m.etablissement_id = univ AND m.statut = 'VALIDE';
    -- 17. Bibliothèque : catalogue, livres sortis dont un en retard, une réservation et deux mémoires remis --------------
    CREATE TEMP TABLE d_ouvrage ON COMMIT DROP AS
    SELECT gen_random_uuid() AS id, x.* FROM (VALUES
        (1, 'LIVRE', 'Introduction à l''algorithmique', 'Département d''informatique', 'Algorithmes, structures de données', '004 INF', 'Presses de démonstration', 2021, false, NULL, 2),
        (2, 'LIVRE', 'Comptabilité générale : cours et exercices', 'Département de gestion', 'Comptabilité, bilan', '657 GES', 'Presses de démonstration', 2023, false, NULL, 1),
        (3, 'LIVRE', 'Statistiques pour la gestion', 'Département de gestion', 'Statistiques, probabilités', '519 GES', 'Presses de démonstration', 2020, false, NULL, 3),
        (4, 'LIVRE', 'Dictionnaire économique', 'Collectif', 'Économie, vocabulaire', '330 DIC', 'Presses de démonstration', 2019, true, NULL, 1),
        (5, 'REVUE', 'Revue malienne de gestion, numéro 12', 'Collectif', 'Gestion, entreprises maliennes', 'REV 12', 'Presses de démonstration', 2025, true, NULL, 1),
        (6, 'MEMOIRE', 'Le microcrédit et les commerçantes de Bamako', 'Anciens étudiants', 'Microcrédit, commerce', 'MEM 2019-04', NULL, 2019, false, 'Mémoire sur papier, soutenu avant DoniSo.', 1),
        (7, 'NUMERIQUE', 'Statistiques nationales du Mali', 'Institut national de la statistique', 'Statistiques, population, économie', 'NUM 1', NULL, NULL, false, 'Site de l''institut national de la statistique.', 0)
    ) AS x (num, genre, titre, auteurs, sujets, cote, editeur, parution, sur_place, resume, exemplaires);
    INSERT INTO univ_ouvrage (id, etablissement_id, genre, titre, auteurs, sujets, cote, editeur, annee, resume, sur_place, lien, diffusion, archive, recherche, cree_le)
    SELECT id, univ, genre, titre, auteurs, sujets, cote, editeur, parution, resume, sur_place, CASE num WHEN 7 THEN 'https://www.instat-mali.org' END, 'LIBRE', false,
           translate(lower(concat_ws(' ', titre, auteurs, sujets, cote)), 'àâäçéèêëîïôöùûü', 'aaaceeeeiioouuu'), now() FROM d_ouvrage;
    INSERT INTO univ_exemplaire (etablissement_id, ouvrage_id, code, etat, ajoute_le)
    SELECT univ, o.id, 'DEMO-' || o.num || chr(64 + x.rang), 'EN_SERVICE', now() FROM d_ouvrage o CROSS JOIN LATERAL generate_series(1, o.exemplaires) AS x(rang);
    -- Le diplômé sans quitus a encore un livre ; le seul exemplaire de comptabilité est attendu.
    INSERT INTO univ_pret (etablissement_id, exemplaire_id, eleve_id, enseignant_id, sorti_le, sorti_par_id, echeance, prolongations)
    SELECT univ, e.id, x.eleve, x.enseignant, now() - x.age * interval '1 day', scolarite, jour + x.reste, 0
    FROM (VALUES ('DEMO-1A', (SELECT id FROM d_etudiant WHERE num = 1), NULL::uuid, 12, 2), ('DEMO-2A', (SELECT id FROM d_etudiant WHERE num = 2), NULL, 5, 9),
                 ('DEMO-3A', (SELECT id FROM d_diplome WHERE num = 47), NULL, 20, -6), ('DEMO-3B', NULL, (SELECT id FROM d_enseignant WHERE num = 1), 10, 20)) AS x (code, eleve, enseignant, age, reste)
         JOIN univ_exemplaire e ON e.etablissement_id = univ AND e.code = x.code;
    INSERT INTO univ_reservation (etablissement_id, ouvrage_id, eleve_id, demandee_le, statut)
    SELECT univ, o.id, d.id, now() - interval '1 day', 'EN_ATTENTE' FROM d_ouvrage o CROSS JOIN d_stagiaire d WHERE o.num = 2 AND d.num = 50;
    INSERT INTO univ_memoire (etablissement_id, inscription_id, genre, theme, resume, statut, propose_le, ec_id, directeur_id, diffusion, accord_le, transmis_le, transmis_par_id)
    SELECT univ, d.inscription, 'MEMOIRE', x.theme, x.resume, 'SOUTENU', now() - interval '300 days', c.ec, t.id, 'CONFIDENTIEL', now() - interval '20 days', now() - interval '15 days', scolarite
    FROM (VALUES (46, 'Contrôle interne d''une entreprise de transport', 'Le travail décrit les contrôles de caisse et de carburant.'),
                 (48, 'Trésorerie d''une coopérative de coton', 'Le travail suit les entrées et les sorties d''argent pendant une campagne.')) AS x (num, theme, resume)
         JOIN d_diplome d ON d.num = x.num JOIN d_enseignant t ON t.num = 1 JOIN d_cours c ON c.formation = 'L-GEST' AND c.semestre = 6 AND c.rang = 1;
    INSERT INTO univ_ouvrage (etablissement_id, genre, titre, auteurs, sujets, cote, annee, resume, sur_place, memoire_id, archive, recherche, cree_le)
    SELECT univ, 'MEMOIRE', m.theme, d.prenom || ' ' || d.nom, 'Contrôle, transport', 'MEM ' || premiere || '-01', premiere, m.resume, false, m.id, false,
           translate(lower(concat_ws(' ', m.theme, d.prenom, d.nom, 'Contrôle, transport', 'MEM ' || premiere || '-01')), 'àâäçéèêëîïôöùûü', 'aaaceeeeiioouuu'), now()
    FROM univ_memoire m JOIN d_diplome d ON d.inscription = m.inscription_id WHERE d.num = 46;
    -- 18. Cours : liens, cahier de textes à jour sauf les dernières séances, et devoirs à remettre. ----------------
    -- Aucun fichier : un script de base de données ne peut pas en ranger sur le disque.
    INSERT INTO univ_support (etablissement_id, annee_id, ec_code, groupe_id, titre, description, lien, publie_le, annonce_le, auteur_id, cree_le)
    SELECT univ, annee, ec.code, CASE x.num WHEN 2 THEN s.groupe END, x.titre, x.description, x.lien, now() + x.age * interval '1 day', CASE WHEN x.age <= 0 THEN now() END, t.utilisateur_id, now() - interval '12 days'
    FROM (SELECT DISTINCT ON (ec) ec, enseignant, groupe FROM d_seance WHERE formation = 'L-INFO' AND niveau = 1 AND rang <= 2 ORDER BY ec, code = 'TD1' DESC) s
         JOIN univ_ec ec ON ec.id = s.ec JOIN enseignant t ON t.id = s.enseignant
         CROSS JOIN (VALUES (1, 'Lecture conseillée : introduction au cours', 'À lire avant le deuxième chapitre.', 'https://fr.wikipedia.org/wiki/Informatique', -12),
                            (2, 'Aide pour les exercices', 'Pour préparer les travaux dirigés.', 'https://fr.wikiversity.org/wiki/D%C3%A9partement:Informatique', -5),
                            (3, 'Corrigé du premier devoir', 'Visible après la date limite.', 'https://fr.wikibooks.org/wiki/Accueil', 6)) AS x (num, titre, description, lien, age);
    INSERT INTO univ_cahier_texte (etablissement_id, annee_id, ec_code, seance_id, jour, contenu, travail, travail_pour, auteur_id, cree_le)
    SELECT univ, annee, ec.code, s.id, s.debut::date, 'Chapitre ' || s.ordre || CASE left(s.code, 2) WHEN 'TD' THEN ' : exercices 1 à 4, corrigés au tableau.' ELSE ' : définitions, deux exemples et questions des étudiants.' END,
           CASE WHEN left(s.code, 2) = 'TD' THEN 'Terminer l''exercice 5 du chapitre ' || s.ordre || '.' END, CASE WHEN left(s.code, 2) = 'TD' THEN s.debut::date + 7 END, t.utilisateur_id, s.fin
    FROM (SELECT d.*, row_number() OVER (PARTITION BY ec, groupe ORDER BY debut) AS ordre, row_number() OVER (PARTITION BY ec ORDER BY debut DESC) AS depuis
          FROM d_seance d WHERE NOT reportee AND debut < now()) s
         JOIN univ_ec ec ON ec.id = s.ec JOIN enseignant t ON t.id = s.enseignant WHERE s.depuis > 2 AND s.prof <> 6;
    INSERT INTO univ_devoir (etablissement_id, annee_id, ec_code, titre, consigne, publie_le, limite, retard_accepte, annonce_le, rappele_le, auteur_id, cree_le)
    SELECT univ, annee, ec.code, x.titre, x.consigne, now() - x.age * interval '1 day', jour + x.reste + time '18:00', x.retard, now(), CASE WHEN x.reste < 0 THEN now() END, t.utilisateur_id, now() - x.age * interval '1 day'
    FROM (SELECT DISTINCT ec, enseignant, rang FROM d_seance WHERE formation = 'L-INFO' AND niveau = 1 AND rang <= 2) s
         JOIN univ_ec ec ON ec.id = s.ec JOIN enseignant t ON t.id = s.enseignant
         JOIN (VALUES (1, 'Premier devoir : exercices du chapitre 1', 'Faites les exercices 1 à 6. Rendez un seul fichier, en PDF ou en photo lisible.', 6, 5, true),
                      (1, 'Fiche de lecture', 'Une page sur la lecture conseillée.', 12, -3, false),
                      (2, 'Problème à rédiger', 'Rédigez la solution complète du problème vu en cours.', 4, 8, false)) AS x (rang, titre, consigne, age, reste, retard) ON x.rang = s.rang;
    -- 19. Service des enseignants : règles, prix, contrats, heures contrôlées et états de vacation. ----------------
    -- Les heures et les prix sont des exemples. Les pièces manquent toutes : ce sont des fichiers.
    INSERT INTO univ_reglage_vacation (etablissement_id, poids_cm, poids_td, poids_tp, alerte_jours) VALUES (univ, 150, 100, 100, 30);
    INSERT INTO univ_regle_service (etablissement_id, statut, heures_dues, heures_max, contrat_exige, retenue, pieces)
    VALUES (univ, 'PERMANENT', 150, 300, false, 0, 'IDENTITE,DIPLOME'), (univ, 'VACATAIRE', 0, 200, true, 5, 'IDENTITE,DIPLOME'), (univ, 'MISSIONNAIRE', 0, 100, true, 0, 'IDENTITE,DIPLOME,AUTORISATION');
    INSERT INTO univ_taux_vacation (etablissement_id, grade, type, montant, depuis)
    VALUES (univ, NULL, NULL, 5000, debut_an), (univ, 'Assistant', NULL, 6000, debut_an), (univ, 'Assistant', 'CM', 7500, debut_an), (univ, 'Assistant', 'CM', 8000, jour - 10), (univ, 'Maître de conférences', NULL, 10000, debut_an);
    INSERT INTO univ_dossier_enseignant (enseignant_id, etablissement_id, statut, grade, diplome, organisme, adresse, paiement, heures_dues)
    SELECT t.id, univ, x.statut, x.grade, x.diplome, x.organisme, 'Bamako', x.paiement, x.dues
    FROM (VALUES (1, 'PERMANENT', 'Assistant', 'Master en informatique', NULL, 'Mobile money 75 00 00 01', 40), (2, 'PERMANENT', 'Maître de conférences', 'Doctorat en mathématiques', NULL, NULL, NULL),
                 (3, 'VACATAIRE', NULL, 'Diplôme d''ingénieur', 'Entreprise de télécommunications', 'Mobile money 75 00 00 03', NULL), (4, 'VACATAIRE', 'Assistant', 'Master de lettres', NULL, 'Mobile money 75 00 00 04', NULL),
                 (5, 'VACATAIRE', 'Assistant', 'Master de comptabilité', 'Cabinet comptable', 'Mobile money 75 00 00 05', NULL), (6, 'MISSIONNAIRE', 'Maître de conférences', 'Doctorat d''économie', 'Université partenaire', NULL, NULL))
         AS x (num, statut, grade, diplome, organisme, paiement, dues) JOIN d_enseignant t USING (num);
    INSERT INTO univ_contrat (etablissement_id, enseignant_id, numero, objet, debut, fin, heures, cree_le)
    SELECT univ, t.id, 'CTR-' || extract(year FROM jour)::int || '-0000' || x.rang, x.objet, debut_an, least(x.fin, fin_an), x.heures, debut_an
    FROM (VALUES (1, 3, 'Cours et travaux dirigés de réseaux', fin_an, 120), (2, 4, 'Cours de communication', jour + 20, 100), (3, 5, 'Cours de comptabilité', fin_an, 100)) AS x (rang, num, objet, fin, heures) JOIN d_enseignant t USING (num);
    INSERT INTO univ_heure_validee (seance_id, etablissement_id, annee_id, enseignant_id, validee_le, validee_par_id, approuvee_le, approuvee_par_id)
    SELECT id, univ, annee, enseignant, fin + interval '1 day', responsable, CASE WHEN debut < jour - 10 THEN fin + interval '2 days' END, CASE WHEN debut < jour - 10 THEN direction END
    FROM d_seance WHERE appel AND NOT reportee AND debut < jour - 5;
    INSERT INTO univ_etat_vacation (etablissement_id, annee_id, enseignant_id, numero, jusqu_au, statut, brut, taux_retenue, retenue, cree_le, cree_par_id, paye_le, paye_par_id, mode, reference)
    SELECT univ, annee, s.enseignant, 'VAC-' || extract(year FROM jour)::int || CASE s.prof WHEN 3 THEN '-00001' ELSE '-00002' END, jour - 11, CASE s.prof WHEN 3 THEN 'PAYE' ELSE 'A_PAYER' END,
           sum(p.montant), 5, round(sum(p.montant) * 0.05), jour - 6 + time '10:00', scolarite, CASE s.prof WHEN 3 THEN jour - 4 END, CASE s.prof WHEN 3 THEN direction END,
           CASE s.prof WHEN 3 THEN 'MOBILE_MONEY' END, CASE s.prof WHEN 3 THEN 'DEMO-PAIEMENT-1' END
    FROM d_seance s JOIN univ_heure_validee h ON h.seance_id = s.id AND h.approuvee_le IS NOT NULL CROSS JOIN LATERAL (SELECT 2 * CASE WHEN s.prof = 3 THEN 5000 WHEN left(s.code, 2) = 'CM' THEN 7500 ELSE 6000 END AS montant) p
    WHERE s.prof IN (3, 5) AND s.debut < jour - 10 GROUP BY s.enseignant, s.prof;
    INSERT INTO univ_etat_ligne (etablissement_id, etat_id, seance_id, contrat_id, service, payees, taux, montant, active)
    SELECT univ, v.id, s.id, c.id, 0, 120, p.taux, 2 * p.taux, true
    FROM univ_etat_vacation v JOIN d_seance s ON s.enseignant = v.enseignant_id JOIN univ_heure_validee h ON h.seance_id = s.id AND h.approuvee_le IS NOT NULL JOIN univ_contrat c ON c.enseignant_id = v.enseignant_id
         CROSS JOIN LATERAL (SELECT CASE WHEN s.prof = 3 THEN 5000 WHEN left(s.code, 2) = 'CM' THEN 7500 ELSE 6000 END AS taux) p
    WHERE v.etablissement_id = univ AND s.debut < jour - 10;
    -- 20. Avis des étudiants : une enquête terminée, dont un niveau n'a pas assez de réponses, et une enquête ouverte. ----
    CREATE TEMP TABLE d_enquete (rang int, id uuid DEFAULT gen_random_uuid()) ON COMMIT DROP;
    INSERT INTO d_enquete (rang) VALUES (1), (2);
    INSERT INTO univ_reglage_enquete (etablissement_id, questions, minimum, commentaires)
    VALUES (univ, concat_ws(E'\n', 'Les objectifs du cours ont été présentés clairement.', 'Les explications sont claires.', 'Les documents et les exemples aident à comprendre.', 'Les séances ont lieu aux heures prévues.',
                             'Dans l''ensemble, je suis satisfait de cet enseignement.'), 5, true);
    INSERT INTO univ_enquete (id, etablissement_id, annee_id, titre, formation_id, semestre, debut, fin, questions, minimum, commentaires, annoncee_le, rappelee_le, conclue_le, cree_le)
    SELECT e.id, univ, annee, x.titre, CASE e.rang WHEN 1 THEN (SELECT id FROM d_formation WHERE code = 'L-INFO') END, parite, jour + x.debut, jour + x.fin, reg.questions, reg.minimum, reg.commentaires,
           (jour + x.debut) + time '07:45', CASE e.rang WHEN 1 THEN (jour + x.fin - 1) + time '07:45' END, CASE e.rang WHEN 1 THEN (jour + x.fin + 1) + time '07:45' END, (jour + x.debut) + time '07:00'
    FROM d_enquete e JOIN (VALUES (1, 'Avis sur les premières semaines', -18, -6), (2, 'Avis sur les cours du semestre', -2, 10)) AS x (rang, titre, debut, fin) USING (rang)
         JOIN univ_reglage_enquete reg ON reg.etablissement_id = univ;
    CREATE TEMP TABLE d_avis ON COMMIT DROP AS
    SELECT DISTINCT q.rang AS enquete, q.id AS enquete_id, ec.code, m.enseignant, m.prof, e.num, e.inscription
    FROM d_enquete q CROSS JOIN d_modele m JOIN univ_ec ec ON ec.id = m.ec JOIN univ_groupe_membre g ON g.groupe_id = m.groupe JOIN d_etudiant e ON e.inscription = g.inscription_id
    WHERE m.formation = 'L-INFO' AND e.num > 3 AND CASE WHEN q.rang = 2 THEN m.niveau = 1 AND e.num % 2 = 0 WHEN m.niveau = 1 THEN e.num % 5 <> 0 ELSE e.num % 4 = 1 END;
    INSERT INTO univ_enquete_participation (etablissement_id, enquete_id, ec_code, enseignant_id, inscription_id) SELECT univ, enquete_id, code, enseignant, inscription FROM d_avis WHERE enquete = 2;
    INSERT INTO univ_enquete_compte (etablissement_id, enquete_id, ec_code, enseignant_id, question, note, nombre)
    SELECT univ, enquete_id, code, enseignant, q, least(5, 2 + (num * 7 + q * 3 + prof) % 4 + CASE prof % 3 WHEN 1 THEN 1 ELSE 0 END), count(*) FROM d_avis CROSS JOIN generate_series(0, 4) AS q GROUP BY 2, 3, 4, 5, 6;
    INSERT INTO univ_enquete_commentaire (etablissement_id, enquete_id, ec_code, enseignant_id, texte)
    SELECT univ, a.enquete_id, a.code, a.enseignant, x.texte FROM (SELECT DISTINCT enquete_id, code, enseignant, prof FROM d_avis WHERE enquete = 1) a
         JOIN (VALUES (1, 'Les exemples au tableau aident beaucoup.'), (1, 'Il faudrait plus d''exercices corrigés.'), (2, 'Le cours va un peu vite.')) AS x (prof, texte) USING (prof);
    -- 21. Statistiques : nationalités (deux étudiants ne l'ont pas encore), heures d'ouverture et états de la tutelle. ----
    INSERT INTO univ_etat_civil (eleve_id, etablissement_id, nationalite)
    SELECT id, univ, CASE num % 11 WHEN 3 THEN 'Sénégalaise' WHEN 7 THEN 'Burkinabè' ELSE 'Malienne' END FROM d_etudiant WHERE num NOT IN (12, 34);
    INSERT INTO univ_reglage_statistique (etablissement_id, ouverture, fermeture, creneau, jours) VALUES (univ, '08:00', '18:00', 120, '1,2,3,4,5,6');
    INSERT INTO univ_modele_etat (etablissement_id, titre, entete, lignes, sous_lignes, colonnes, unite_id) VALUES
        (univ, 'Étudiants par formation et par sexe', E'Ministère de l''enseignement supérieur\nService des statistiques', 'FORMATION', 'ANNEE_ETUDES', 'SEXE', NULL),
        (univ, 'Étudiants par nationalité et par âge', NULL, 'NATIONALITE', NULL, 'AGE', NULL),
        (univ, 'Étudiants de sciences et techniques', NULL, 'DEPARTEMENT', 'FORMATION', 'TYPE_INSCRIPTION', (SELECT id FROM univ_unite WHERE etablissement_id = univ AND code = 'FST'));
    -- 22. Messages : une limite de SMS, deux annonces et l'historique des envois. Rien n'est en attente : aucun message ne part vraiment. ----
    INSERT INTO univ_reglage_message (etablissement_id, sms_plafond, sms_alerte) VALUES (univ, 500, 80);
    INSERT INTO univ_annonce (etablissement_id, annee_id, titre, texte, cible, cible_libelle, etudiants, enseignants, par_email, par_sms, destinataires, auteur_id, publiee_le)
    SELECT univ, annee, 'Bienvenue sur DoniSo', E'Bonjour,\n\nVos cours, vos notes et vos paiements se suivent maintenant ici.', 'UNIVERSITE', 'Toute l''université', true, true, false, false,
           (SELECT count(*) FROM d_etudiant WHERE statut = 'VALIDEE' AND niveau IS NOT NULL AND num <> 40) + (SELECT count(*) FROM enseignant WHERE etablissement_id = univ), direction, (jour - 12) + time '09:00';
    INSERT INTO univ_annonce (etablissement_id, annee_id, titre, texte, cible, formation_id, niveau, cible_libelle, etudiants, enseignants, par_email, par_sms, destinataires, auteur_id, publiee_le)
    SELECT univ, annee, 'Changement de salle', 'Demain, le cours de 8 h a lieu dans l''amphi A.', 'FORMATION', f.id, 2, f.intitule || ', année 2', true, false, false, true,
           (SELECT count(*) FROM d_etudiant WHERE niveau = 2), scolarite, (jour - 1) + time '15:00'
    FROM univ_formation f WHERE f.etablissement_id = univ AND f.code = 'L-INFO';
    -- Le numéro 23 n'a pas répondu, le numéro 26 n'avait pas donné son téléphone.
    INSERT INTO univ_message (etablissement_id, type, canal, destinataire, eleve_id, formation_id, annonce_id, adresse, contenu, segments, statut, erreur, tentatives, cree_le, envoye_le)
    SELECT univ, 'ANNONCE', 'SMS', e.prenom || ' ' || e.nom, e.id, a.formation_id, a.id, CASE WHEN e.num <> 26 THEN '70 00 00 ' || e.num END, a.titre || ' : ' || a.texte || ' Université de démonstration', 1,
           CASE e.num WHEN 23 THEN 'ECHEC' WHEN 26 THEN 'SANS_ADRESSE' ELSE 'ENVOYE' END,
           CASE e.num WHEN 23 THEN 'Le service d''envoi a refusé le message ou n''a pas répondu, 3 fois.' END, CASE e.num WHEN 23 THEN 3 WHEN 26 THEN 0 ELSE 1 END,
           a.publiee_le, CASE WHEN e.num NOT IN (23, 26) THEN a.publiee_le + interval '1 minute' END
    FROM d_etudiant e CROSS JOIN univ_annonce a WHERE a.titre = 'Changement de salle' AND a.etablissement_id = univ AND e.niveau = 2;
    INSERT INTO univ_message (etablissement_id, type, canal, destinataire, eleve_id, formation_id, adresse, objet, contenu, segments, statut, tentatives, cree_le, envoye_le)
    SELECT univ, 'RELANCE', 'EMAIL', e.prenom || ' ' || e.nom, e.id, f.id, 'etudiant' || e.num || '@exemple.test', 'Frais de scolarité en retard',
           'Bonjour ' || e.prenom || ' ' || e.nom || E',\n\nVos frais de scolarité sont en retard. Merci de passer à la scolarité.\n\nUniversité de démonstration', 0, 'ENVOYE', 1,
           (jour - 5) + time '10:00', (jour - 5) + time '10:01'
    FROM d_etudiant e JOIN univ_formation f ON f.etablissement_id = univ AND f.code = e.formation WHERE e.num IN (5, 8, 11);
    -- 23. Garants : garant.demo suit les numéros 1, qui a donné son accord, et 2, qui n'a pas encore choisi. Le numéro 5 est mineur ; le compte de son garant n'est pas activé. ----
    INSERT INTO utilisateur (etablissement_id, nom, prenom, login, email, telephone, mot_de_passe_hash, role, date_creation)
    SELECT univ, nom, 'Sékou', 'garant.demo', 'garant@exemple.test', '60000001', hache, 'PARENT', now() FROM d_etudiant WHERE num = 1 RETURNING id INTO compte;
    INSERT INTO univ_garant (etablissement_id, eleve_id, utilisateur_id, lien, resultats, paiements, absences, accord_le, accord_par_id, cree_le)
    SELECT univ, e.id, compte, CASE d.num WHEN 1 THEN 'PERE' ELSE 'TUTEUR_LEGAL' END, d.num = 1, d.num = 1, false, CASE d.num WHEN 1 THEN now() END, CASE d.num WHEN 1 THEN e.utilisateur_id END, now()
    FROM d_etudiant d JOIN eleve e ON e.id = d.id WHERE d.num IN (1, 2);
    UPDATE eleve SET date_naissance = (jour - interval '17 years 2 months')::date WHERE id = (SELECT id FROM d_etudiant WHERE num = 5);
    INSERT INTO utilisateur (etablissement_id, nom, prenom, login, email, telephone, mot_de_passe_hash, mot_de_passe_a_changer, role, date_creation)
    SELECT univ, nom, 'Fanta', 'garant2.demo', 'garant2@exemple.test', '60000005', hache, true, 'PARENT', now() FROM d_etudiant WHERE num = 5 RETURNING id INTO compte;
    INSERT INTO univ_garant (etablissement_id, eleve_id, utilisateur_id, lien, resultats, paiements, absences, cree_le)
    SELECT univ, id, compte, 'MERE', false, false, false, now() FROM d_etudiant WHERE num = 5;
    -- 24. Dossier de l'étudiant : pièces (sans vrai fichier) dont une expirée, sanctions, dossiers en double et anciens étudiants à archiver. ----
    INSERT INTO univ_piece_etudiant (etablissement_id, eleve_id, libelle, fichier, nom_fichier, valable_jusqu_au, deposee_le, deposee_par_id, rappelee_le)
    SELECT univ, e.id, x.libelle, 'demo/' || e.num || '-' || x.rang || '.pdf', x.nom, jour + x.jours, debut_an + time '09:00', scolarite, CASE WHEN x.jours < 0 THEN (jour + x.jours - 30) + time '07:20' END
    FROM d_etudiant e JOIN (VALUES (1, 1, 'Carte d''identité', 'carte-identite.pdf', -8), (1, 2, 'Acte de naissance', 'acte-de-naissance.pdf', NULL), (2, 1, 'Carte d''identité', 'carte-identite.pdf', 20),
         (3, 1, 'Carte de séjour', 'carte-de-sejour.pdf', 12), (4, 1, 'Carte d''identité', 'carte-identite.pdf', 900)) AS x (num, rang, libelle, nom, jours) USING (num);
    INSERT INTO univ_modification_identite (etablissement_id, eleve_id, champ, ancienne, nouvelle, motif, piece_id, piece_libelle, auteur_id, modifie_le)
    SELECT univ, e.id, 'LIEU_NAISSANCE', 'Kati', l.lieu_naissance, 'Erreur de saisie', p.id, p.libelle, scolarite, (jour - 6) + time '11:00'
    FROM d_etudiant e JOIN eleve l ON l.id = e.id JOIN univ_piece_etudiant p ON p.eleve_id = e.id AND p.libelle = 'Acte de naissance' WHERE e.num = 1;
    INSERT INTO univ_sanction (etablissement_id, eleve_id, type, instance, decidee_le, faits, decision, saisie_le, saisie_par_id, annulee_le, annulee_par_id, annulation_motif)
    SELECT univ, e.id, x.type, x.instance, jour - x.jours, x.faits, x.decision, (jour - x.jours) + time '16:00', direction,
           CASE WHEN x.annulation IS NOT NULL THEN (jour - 2) + time '10:00' END, CASE WHEN x.annulation IS NOT NULL THEN direction END, x.annulation
    FROM d_etudiant e JOIN (VALUES (10, 'AVERTISSEMENT', 'Conseil de discipline', 9, 'Téléphone utilisé pendant un devoir surveillé.', 'Avertissement écrit.', NULL),
         (15, 'BLAME', 'Direction', 14, 'Bruit répété pendant les cours.', 'Blâme inscrit au dossier.', 'L''étudiant n''était pas présent ce jour-là')) AS x (num, type, instance, jours, faits, decision, annulation) USING (num);
    INSERT INTO eleve (etablissement_id, matricule, nom, prenom, date_naissance, lieu_naissance, sexe, adresse, statut_scolarite, statut_dossier, date_inscription_initiale)
    SELECT univ, 'DEMO-00' || x.numero, l.nom, l.prenom, l.date_naissance, l.lieu_naissance, l.sexe, 'Bamako', 'ACTIF', 'VALIDE', debut_an FROM d_etudiant e JOIN eleve l ON l.id = e.id JOIN (VALUES (3, 52), (6, 53)) AS x (num, numero) USING (num);
    INSERT INTO univ_fusion (etablissement_id, garde_id, double_id, garde_matricule, double_matricule, double_nom, statut, motif, proposee_le, proposee_par_id)
    SELECT univ, e.id, l.id, e.matricule, l.matricule, l.nom || ' ' || l.prenom, 'PROPOSEE', 'Même nom et même date de naissance', (jour - 1) + time '15:00', scolarite FROM d_etudiant e JOIN eleve l ON l.etablissement_id = univ AND l.matricule = 'DEMO-0053' WHERE e.num = 6;
    INSERT INTO eleve (etablissement_id, matricule, nom, prenom, date_naissance, lieu_naissance, sexe, adresse, statut_scolarite, statut_dossier, date_inscription_initiale)
    VALUES (univ, 'DEMO-0054', 'Dembélé', 'Oumou', make_date(premiere - 34, 4, 12), 'Kayes', 'F', 'Bamako', 'ACTIF', 'VALIDE', make_date(premiere - 14, 10, 3)),
           (univ, 'DEMO-0055', 'Maïga', 'Boubacar', make_date(premiere - 33, 9, 2), 'Mopti', 'M', 'Bamako', 'ACTIF', 'VALIDE', make_date(premiere - 13, 10, 2));
    -- 25. Prérequis, programmes détaillés et équivalences. Les prérequis sont signalés, sans bloquer. Le numéro 28 vient de l'université de Ségou. ----
    INSERT INTO univ_prerequis (ue_id, requis_id)
    SELECT c.ue, q.ue FROM d_cours c JOIN (VALUES ('L-INFO', 2, 1, 1, 1), ('L-INFO', 3, 1, 2, 1), ('L-INFO', 3, 2, 1, 1), ('L-INFO', 4, 1, 3, 1), ('L-INFO', 4, 2, 3, 2), ('L-INFO', 4, 3, 3, 3),
         ('L-GEST', 2, 1, 1, 1), ('L-GEST', 3, 1, 2, 1), ('L-GEST', 5, 1, 3, 1)) AS x (formation, semestre, rang, semestre_requis, rang_requis) USING (formation, semestre, rang)
         JOIN d_cours q ON q.formation = c.formation AND q.semestre = x.semestre_requis AND q.rang = x.rang_requis;
    INSERT INTO univ_syllabus (ec_id, etablissement_id, objectifs, plan, evaluation, bibliographie, modifie_le, modifie_par_id)
    SELECT c.ec, univ, x.objectifs, x.plan, x.evaluation, x.bibliographie, debut_an + time '10:00', responsable
    FROM d_cours c JOIN (VALUES
        ('L-INFO', 1, 1, E'Écrire un algorithme simple.\nChoisir entre une boucle et une condition.\nTester un programme sur papier.',
         E'Chapitre 1 : variables et types\nChapitre 2 : conditions\nChapitre 3 : boucles\nChapitre 4 : tableaux\nChapitre 5 : fonctions', 'Un devoir à mi-parcours, un travail en groupe et un examen écrit de deux heures.', 'Polycopié du cours, disponible à la bibliothèque.'),
        ('L-INFO', 3, 2, E'Dessiner le modèle d''une base de données.\nÉcrire des requêtes SQL.', E'Chapitre 1 : modèle entité-association\nChapitre 2 : modèle relationnel\nChapitre 3 : langage SQL', 'Un projet par groupe de trois et un examen sur table.', NULL),
        ('L-GEST', 1, 1, 'Enregistrer les opérations courantes d''une entreprise.', E'Chapitre 1 : le bilan\nChapitre 2 : le compte de résultat\nChapitre 3 : le journal et le grand livre', NULL, NULL)
    ) AS x (formation, semestre, rang, objectifs, plan, evaluation, bibliographie) USING (formation, semestre, rang);
    INSERT INTO univ_equivalence (etablissement_id, inscription_id, nature, origine, reference, decidee_le, commentaire, saisie_le, saisie_par_id)
    SELECT univ, inscription, 'EQUIVALENCE', 'Université de Ségou, licence d''informatique', 'Décision n° ' || premiere || '-07', debut_an, 'Relevés de notes vérifiés', debut_an + time '15:00', responsable FROM d_etudiant WHERE num = 28 RETURNING id INTO cible;
    INSERT INTO univ_equivalence_ue (equivalence_id, code, intitule, semestre, credits, moyenne)
    SELECT cible, 'INF' || c.semestre || '0' || c.rang, c.intitule, c.semestre, 6, x.moyenne FROM d_cours c JOIN (VALUES (1, 1, 14.5), (2, 1, 12), (4, 4, NULL)) AS x (semestre, rang, moyenne) USING (semestre, rang) WHERE c.formation = 'L-INFO';
END
$demo$;

SELECT 'Université de démonstration créée : ' || (SELECT count(*) FROM univ_inscription WHERE etablissement_id = e.id) || ' inscriptions, '
       || (SELECT count(*) FROM univ_seance WHERE etablissement_id = e.id) || ' séances, ' || (SELECT count(*) FROM univ_appel WHERE etablissement_id = e.id) || ' appels, '
       || (SELECT count(*) FROM univ_evaluation WHERE etablissement_id = e.id) || ' épreuves, ' || (SELECT count(*) FROM univ_note WHERE etablissement_id = e.id) || ' notes, '
       || (SELECT count(*) FROM univ_demande WHERE etablissement_id = e.id) || ' demandes, '
       || (SELECT count(*) FROM univ_stage WHERE etablissement_id = e.id) || ' stages, '
       || (SELECT count(*) FROM univ_ouvrage WHERE etablissement_id = e.id) || ' ouvrages, '
       || (SELECT count(*) FROM univ_support WHERE etablissement_id = e.id) || ' documents de cours, ' || (SELECT count(*) FROM univ_cahier_texte WHERE etablissement_id = e.id) || ' pages de cahier de textes, '
       || (SELECT count(*) FROM univ_devoir WHERE etablissement_id = e.id) || ' devoirs, '
       || (SELECT count(*) FROM univ_contrat WHERE etablissement_id = e.id) || ' contrats, ' || (SELECT count(*) FROM univ_heure_validee WHERE etablissement_id = e.id) || ' heures contrôlées, '
       || (SELECT count(*) FROM univ_etat_vacation WHERE etablissement_id = e.id) || ' états de vacation, '
       || (SELECT count(*) FROM univ_enquete WHERE etablissement_id = e.id) || ' enquêtes, '
       || (SELECT count(*) FROM univ_modele_etat WHERE etablissement_id = e.id) || ' états de la tutelle, '
       || (SELECT count(*) FROM univ_annonce WHERE etablissement_id = e.id) || ' annonces, ' || (SELECT count(*) FROM univ_message WHERE etablissement_id = e.id) || ' messages, '
       || (SELECT count(*) FROM univ_garant WHERE etablissement_id = e.id) || ' garants, '
       || (SELECT count(*) FROM univ_piece_etudiant WHERE etablissement_id = e.id) || ' pièces, ' || (SELECT count(*) FROM univ_sanction WHERE etablissement_id = e.id) || ' sanctions, '
       || (SELECT count(*) FROM univ_syllabus WHERE etablissement_id = e.id) || ' programmes de cours, ' || (SELECT count(*) FROM univ_equivalence WHERE etablissement_id = e.id) || ' équivalence.' AS resultat
FROM etablissement e WHERE e.id = 'dddd0000-0000-0000-0000-00000000de30';
