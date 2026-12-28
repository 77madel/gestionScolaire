package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.enums.Role;
import lombok.Getter;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Droits que la direction d'une université règle pour la scolarité et les responsables pédagogiques (EF-SEC-05).
 * La direction les a tous. Ce qui n'est pas ici ne se règle pas : comptes, sécurité et réglages restent à la direction,
 * et l'accès de chacun à ses propres données (cours, notes, prêts) ne dépend pas d'un droit.
 * <p>
 * Chaque droit porte les adresses qu'il ouvre, « MÉTHODES chemin », où « * » remplace la méthode ou un segment. La
 * première qui convient décide : une adresse précise se déclare avant une adresse générale. Les droits par défaut
 * sont ceux de SecurityConfig, ce que contrôle DroitsApiTest.
 */
@Getter
public enum Droit {

    STRUCTURE_GERER("Structure académique", "Créer et modifier facultés, départements et formations", Defaut.SCOLARITE,
            "POST|PUT|DELETE /api/universite/unites/**", "POST|PUT|DELETE /api/universite/formations/**"),
    ANNEES_OUVRIR("Structure académique", "Ouvrir et clôturer une année, fixer les frais", Defaut.PERSONNE,
            "POST /api/universite/annees/*/ouvrir", "POST /api/universite/annees/*/cloturer", "POST /api/universite/annees/*/courante",
            "POST /api/universite/annees/*/reconduire", "PUT /api/universite/annees/*/tarifs"),
    ANNEES_GERER("Structure académique", "Préparer les années et leur calendrier", Defaut.SCOLARITE,
            "POST|PUT|DELETE /api/universite/annees/**"),
    GROUPES_GERER("Structure académique", "Composer les groupes", Defaut.SCOLARITE, "POST|PUT|DELETE /api/universite/groupes/**"),

    MAQUETTES_VALIDER("Maquettes LMD", "Valider, renvoyer et archiver les maquettes", Defaut.PERSONNE,
            "POST /api/universite/maquettes/*/valider", "POST /api/universite/maquettes/*/retourner", "POST /api/universite/maquettes/*/archiver",
            "POST /api/universite/maquettes/*/regles"),
    MAQUETTES_GERER("Maquettes LMD", "Composer les maquettes", Defaut.PEDAGOGIE, "POST|PUT|DELETE /api/universite/maquettes/**", "PUT /api/universite/syllabus/*"),

    INSCRIPTIONS_VOIR("Inscriptions", "Voir les inscriptions", Defaut.LES_DEUX,
            "GET /api/universite/inscriptions/**", "GET /api/universite/reinscriptions/**", "GET /api/universite/imports/**",
            "GET /api/universite/dossiers", "GET /api/universite/dossiers/*"),
    CARTES_VOIR("Inscriptions", "Voir les cartes d'étudiant", Defaut.LES_DEUX, "GET /api/universite/cartes/**"),
    DEPARTS_VOIR("Inscriptions", "Voir les sorties et les suspensions", Defaut.LES_DEUX, "GET /api/universite/departs/**"),
    INSCRIPTIONS_DEROGER("Inscriptions", "Accorder une dérogation, annuler une inscription ou un import", Defaut.PERSONNE,
            "POST /api/universite/inscriptions/*/derogation", "POST /api/universite/inscriptions/*/prerequis", "POST /api/universite/inscriptions/*/annuler", "POST /api/universite/imports/*/annuler"),

    ADMISSIONS_VOIR("Admissions", "Voir les candidatures", Defaut.LES_DEUX, "GET /api/universite/campagnes/**", "GET /api/universite/candidatures/**"),
    ADMISSIONS_DECIDER("Admissions", "Décider des candidatures", Defaut.PEDAGOGIE, List.of(ADMISSIONS_VOIR), "POST /api/universite/candidatures/*/decision"),
    INSCRIPTIONS_ADMIS("Inscriptions", "Inscrire un candidat admis", Defaut.SCOLARITE, List.of(ADMISSIONS_VOIR, INSCRIPTIONS_VOIR),
            "POST /api/universite/candidatures/*/inscrire"),
    ADMISSIONS_GERER("Admissions", "Tenir les campagnes et les dossiers des candidats", Defaut.SCOLARITE, List.of(ADMISSIONS_VOIR),
            "POST|PUT|DELETE /api/universite/campagnes/**", "POST|PUT|DELETE /api/universite/candidatures/**", "POST /api/universite/imports/candidats"),

    PAIEMENTS_ANNULER("Frais et paiements", "Annuler un paiement", Defaut.PERSONNE, List.of(INSCRIPTIONS_VOIR),
            "POST /api/universite/inscriptions/*/versements/*/annuler"),
    MOBILES_RAPPROCHER("Frais et paiements", "Rapprocher les paiements mobiles et bancaires", Defaut.SCOLARITE, List.of(INSCRIPTIONS_VOIR), "GET|POST /api/universite/finances/mobiles/**"),
    FINANCES_VOIR("Frais et paiements", "Voir les paiements, les impayés et les caisses", Defaut.SCOLARITE, "GET /api/universite/finances/**", "GET /api/universite/dossiers/*/paiements"),
    PAIEMENTS_ENCAISSER("Frais et paiements", "Encaisser et tenir une caisse", Defaut.SCOLARITE, List.of(INSCRIPTIONS_VOIR, FINANCES_VOIR),
            "POST /api/universite/inscriptions/*/versements", "POST /api/universite/inscriptions/*/avance", "POST /api/universite/finances/caisse",
            "POST /api/universite/finances/caisses/*/fermer"),
    AIDES_VALIDER("Frais et paiements", "Valider ou refuser une bourse ou une remise", Defaut.PERSONNE, List.of(FINANCES_VOIR),
            "POST /api/universite/finances/remises/*/*"),
    FRAIS_GERER("Frais et paiements", "Saisir les aides et les échéanciers, relancer", Defaut.SCOLARITE, List.of(INSCRIPTIONS_VOIR, FINANCES_VOIR),
            "PUT|DELETE /api/universite/inscriptions/*/echeancier", "POST /api/universite/finances/remises", "POST /api/universite/finances/relances"),

    DEPENSES_GERER("Frais et paiements", "Voir et saisir les dépenses", Defaut.LES_DEUX, "GET|POST|PUT|DELETE /api/depenses/**"),

    INSCRIPTIONS_GERER("Inscriptions", "Inscrire et valider les inscriptions", Defaut.SCOLARITE, List.of(INSCRIPTIONS_VOIR),
            "POST|PUT /api/universite/inscriptions/**", "POST|DELETE /api/universite/reinscriptions/**", "POST /api/universite/imports/inscriptions"),
    CARTES_GERER("Inscriptions", "Imprimer les cartes d'étudiant", Defaut.SCOLARITE, List.of(CARTES_VOIR), "POST /api/universite/cartes/**"),
    GARANTS_GERER("Inscriptions", "Tenir les comptes des garants", Defaut.SCOLARITE, "GET|POST|PUT|DELETE /api/universite/garants/**"),
    DEPARTS_DECIDER("Inscriptions", "Exclure ou réintégrer un étudiant", Defaut.PERSONNE, List.of(DEPARTS_VOIR), "POST /api/universite/departs/*/retour"),
    DEPARTS_GERER("Inscriptions", "Enregistrer une sortie ou une suspension", Defaut.SCOLARITE, List.of(DEPARTS_VOIR), "POST /api/universite/departs"),
    ETUDIANTS_MODIFIER("Inscriptions", "Modifier la fiche d'un étudiant", Defaut.SCOLARITE,
            "GET|POST|PUT /api/universite/dossiers/{id}/{partie:pieces|identite|contacts|compte|historique}/**", "GET|PUT|DELETE /api/universite/pieces-etudiant/**",
            "POST|PUT|DELETE /api/eleves/**", "POST|PUT|DELETE /api/tuteurs/**", "POST|DELETE /api/pieces-justificatives/**", "GET /api/eleves/supprimes"),

    SANCTIONS_GERER("Inscriptions", "Lire et saisir les sanctions disciplinaires", Defaut.PERSONNE, List.of(INSCRIPTIONS_VOIR), "GET|POST /api/universite/sanctions/**"),
    DOUBLONS_SIGNALER("Inscriptions", "Signaler deux dossiers en double", Defaut.SCOLARITE, "GET /api/universite/doublons", "POST /api/universite/doublons"),
    DOUBLONS_DECIDER("Inscriptions", "Réunir ou séparer deux dossiers en double", Defaut.PERSONNE, List.of(DOUBLONS_SIGNALER),
            "POST /api/universite/doublons/*/valider", "POST /api/universite/doublons/*/refuser", "POST /api/universite/doublons/*/separer"),
    DOSSIERS_ARCHIVER("Inscriptions", "Archiver les dossiers arrivés à l'échéance", Defaut.PERSONNE, "GET|POST|DELETE /api/universite/archives/**"),

    DEMANDES_TRAITER("Demandes et réclamations", "Répondre aux demandes de son service", Defaut.LES_DEUX,
            "GET /api/universite/demandes", "POST|GET /api/universite/demandes/*/*"),

    STAGES_VOIR("Stages et mémoires", "Voir les stages", Defaut.LES_DEUX, "GET /api/universite/stages/**"),
    STAGES_GERER("Stages et mémoires", "Tenir les stages et les entreprises", Defaut.LES_DEUX, List.of(STAGES_VOIR),
            "POST /api/universite/stages/**", "PUT /api/universite/stages/entreprises/*", "PUT /api/universite/stages/{id:[0-9a-f-]{36}}"),
    MEMOIRES_VOIR("Stages et mémoires", "Voir les mémoires", Defaut.LES_DEUX, "GET /api/universite/memoires/**"),
    MEMOIRES_DECIDER("Stages et mémoires", "Valider les thèmes et autoriser les soutenances", Defaut.PEDAGOGIE, List.of(MEMOIRES_VOIR),
            "POST /api/universite/memoires/*/decision", "POST /api/universite/memoires/*/autorisation/**"),
    SOUTENANCES_PLANIFIER("Stages et mémoires", "Planifier les soutenances", Defaut.LES_DEUX, List.of(MEMOIRES_VOIR),
            "PUT /api/universite/memoires/*/soutenance", "POST /api/universite/memoires/*/transmission"),

    BIBLIOTHEQUE_GERER("Bibliothèque", "Tenir le catalogue, les prêts et les retours", Defaut.SCOLARITE,
            "GET|POST|PUT /api/universite/bibliotheque/{partie:ouvrages|exemplaires|memoires|prets|retours|reservations|lecteurs}/**", "GET /api/universite/bibliotheque/reglage"),

    ENSEIGNANTS_GERER("Enseignants et vacations", "Créer et modifier les enseignants", Defaut.PEDAGOGIE, "POST|PUT|DELETE /api/enseignants/**"),
    VACATIONS_VOIR("Enseignants et vacations", "Voir le service et les heures des enseignants", Defaut.LES_DEUX,
            "GET /api/universite/vacations/enseignants/**", "GET /api/universite/vacations/heures"),
    HEURES_VALIDER("Enseignants et vacations", "Valider les heures faites", Defaut.PEDAGOGIE, List.of(VACATIONS_VOIR),
            "POST /api/universite/vacations/heures/valider", "POST /api/universite/vacations/heures/renvoyer"),
    HEURES_APPROUVER("Enseignants et vacations", "Approuver les heures à payer", Defaut.PERSONNE, List.of(VACATIONS_VOIR), "POST /api/universite/vacations/heures/approuver"),
    CONTRATS_GERER("Enseignants et vacations", "Tenir les dossiers et les contrats, voir les montants", Defaut.SCOLARITE, List.of(VACATIONS_VOIR),
            "PUT|POST /api/universite/vacations/enseignants/**", "GET|POST|DELETE /api/universite/vacations/contrats/**", "GET|DELETE /api/universite/vacations/pieces/**"),
    ETATS_ANNULER("Enseignants et vacations", "Annuler un état de vacation", Defaut.PERSONNE, "POST /api/universite/vacations/etats/*/annuler"),
    ETATS_PAYER("Enseignants et vacations", "Préparer et payer les états de vacation", Defaut.SCOLARITE, List.of(VACATIONS_VOIR),
            "GET|POST /api/universite/vacations/etats/**", "GET /api/universite/vacations/reglage", "GET /api/universite/vacations/taux"),
    ENQUETES_GERER("Enseignants et vacations", "Organiser et lire les avis des étudiants", Defaut.PEDAGOGIE,
            "GET /api/universite/enquetes/**", "POST /api/universite/enquetes/**", "PUT /api/universite/enquetes/*/fin", "DELETE /api/universite/enquetes/*"),

    SALLES_GERER("Emploi du temps", "Créer et modifier les salles", Defaut.PEDAGOGIE, "POST|PUT|DELETE /api/salles/**"),
    AFFECTATIONS_GERER("Emploi du temps", "Affecter les enseignants aux cours", Defaut.LES_DEUX, "POST|DELETE /api/universite/planning/affectations/**"),
    PLANNING_GERER("Emploi du temps", "Planifier et publier les séances", Defaut.LES_DEUX,
            "POST|PUT /api/universite/planning/seances/**", "POST /api/universite/planning/publier", "POST|DELETE /api/universite/planning/indisponibilites/**"),
    FERIES_GERER("Emploi du temps", "Saisir les jours fériés", Defaut.LES_DEUX, "POST|DELETE /api/universite/planning/jours-feries/**"),
    COURS_VOIR("Emploi du temps", "Lire les cours et les cahiers de textes", Defaut.PEDAGOGIE, "GET /api/universite/cours", "GET /api/universite/cours/reglage", "GET /api/universite/cours/*/*/**"),

    PRESENCES_VOIR("Présences", "Voir les appels et l'assiduité", Defaut.LES_DEUX, "GET /api/universite/presences/**"),
    APPELS_CORRIGER("Présences", "Faire ou corriger un appel", Defaut.LES_DEUX, List.of(PRESENCES_VOIR),
            "PUT /api/universite/presences/seances/*", "POST /api/universite/presences/seances/*/effacer"),
    JUSTIFICATIFS_DECIDER("Présences", "Accepter ou refuser un justificatif", Defaut.SCOLARITE, List.of(PRESENCES_VOIR), "POST /api/universite/presences/justificatifs/**"),

    EXAMENS_GERER("Notes et examens", "Organiser les examens", Defaut.LES_DEUX, "GET|POST|PUT|DELETE /api/universite/examens/**"),
    NOTES_VERROUILLER("Notes et examens", "Contrôler les notes et décider des corrections", Defaut.PEDAGOGIE,
            "POST /api/universite/evaluations/cours/*/*/verrouiller", "POST /api/universite/evaluations/cours/*/*/renvoyer",
            "POST /api/universite/evaluations/corrections/*/decision"),
    NOTES_VOIR("Notes et examens", "Voir les épreuves, les notes et les moyennes", Defaut.LES_DEUX, "GET /api/universite/evaluations/{partie:avancement|cours|epreuves|corrections|resultats|rattrapage}/**"),
    NOTES_SAISIR("Notes et examens", "Saisir des notes, si la direction l'autorise au personnel", Defaut.LES_DEUX, List.of(NOTES_VOIR),
            "POST|PUT|DELETE /api/universite/evaluations/{partie:cours|epreuves}/**"),

    JURYS_ROUVRIR("Jurys et diplômes", "Rouvrir un jury ou des notes verrouillées", Defaut.PERSONNE, "POST /api/universite/jurys/*/rouvrir"),
    JURYS_VOIR("Jurys et diplômes", "Voir les jurys et éditer les relevés", Defaut.LES_DEUX, "GET /api/universite/jurys", "POST /api/universite/releves", "GET /api/universite/dossiers/*/resultats"),
    JURYS_CONSTITUER("Jurys et diplômes", "Constituer les jurys et publier les résultats", Defaut.PEDAGOGIE, List.of(JURYS_VOIR),
            "PUT /api/universite/jurys", "POST /api/universite/jurys/*/publier"),
    DIPLOMES_VOIR("Jurys et diplômes", "Voir les diplômés et le registre", Defaut.LES_DEUX,
            "GET /api/universite/diplomes/{partie:parametres|candidats|registre}/**", "GET /api/universite/diplomes/modeles/fonds/**", "GET /api/universite/dossiers/*/documents"),
    DIPLOMES_ANNULER("Jurys et diplômes", "Annuler un document officiel", Defaut.PERSONNE, List.of(DIPLOMES_VOIR), "POST /api/universite/diplomes/documents/*/annuler"),
    DIPLOMES_EDITER("Jurys et diplômes", "Éditer et remettre attestations et diplômes", Defaut.SCOLARITE, List.of(DIPLOMES_VOIR),
            "POST /api/universite/diplomes/documents/**", "PUT /api/universite/diplomes/quitus"),
    SEMESTRES_RECONNAITRE("Jurys et diplômes", "Reconnaître un semestre ou des UE acquis ailleurs", Defaut.PEDAGOGIE, List.of(DIPLOMES_VOIR, INSCRIPTIONS_VOIR),
            "POST|DELETE /api/universite/diplomes/semestres-reconnus/**", "PUT /api/universite/diplomes/formations/*/competences",
            "POST|DELETE /api/universite/equivalences/**"),

    ANNONCES_PUBLIER("Messages", "Publier des annonces", Defaut.LES_DEUX, "GET|POST /api/universite/annonces/**"),
    MESSAGES_VOIR("Messages", "Voir les messages envoyés et les renvoyer", Defaut.SCOLARITE, "GET|POST /api/universite/messages/**"),

    STATISTIQUES_VOIR("Pilotage", "Voir les statistiques", Defaut.LES_DEUX, "GET /api/universite/statistiques/**"),
    ETATS_TUTELLE_GERER("Pilotage", "Composer les états de la tutelle", Defaut.SCOLARITE, List.of(STATISTIQUES_VOIR), "POST|PUT|DELETE /api/universite/statistiques/etats/**"),
    JOURNAL_VOIR("Pilotage", "Lire le journal des actions", Defaut.PERSONNE, "GET /api/universite/securite/journal/**"),
    VITRINE_GERER("Pilotage", "Modifier le site vitrine", Defaut.SCOLARITE, "POST|PUT|DELETE /api/vitrine/**", "PUT /api/etablissement/*/vitrine");

    /** Rôles de base, dont une université règle les droits. */
    public static final Set<Role> BASES = Set.of(Role.SECRETARIAT, Role.RESPONSABLE_PEDAGOGIQUE);

    /** Portent sur toute l'université : un compte limité à une faculté, un département ou une formation ne les a jamais. */
    public static final Set<Droit> TOUTE_UNIVERSITE = Collections.unmodifiableSet(EnumSet.of(STRUCTURE_GERER, ANNEES_OUVRIR, ANNEES_GERER, DOUBLONS_DECIDER, DOUBLONS_SIGNALER, DOSSIERS_ARCHIVER, MOBILES_RAPPROCHER, DEPENSES_GERER, BIBLIOTHEQUE_GERER,
            ENSEIGNANTS_GERER, CONTRATS_GERER, ETATS_ANNULER, ETATS_PAYER, SALLES_GERER, FERIES_GERER, ETATS_TUTELLE_GERER, JOURNAL_VOIR, VITRINE_GERER));

    private final String module;
    private final String libelle;
    private final Set<Role> defauts;
    /** Droits sans lesquels celui-ci ne sert à rien. */
    private final List<Droit> suppose;
    private final List<String> adresses;

    Droit(String module, String libelle, Defaut defaut, String... adresses) {
        this(module, libelle, defaut, List.of(), adresses);
    }

    Droit(String module, String libelle, Defaut defaut, List<Droit> suppose, String... adresses) {
        this.module = module;
        this.libelle = libelle;
        this.defauts = defaut.roles;
        this.suppose = suppose;
        this.adresses = List.of(adresses);
    }

    public static Set<Droit> parDefaut(Role role) {
        EnumSet<Droit> droits = EnumSet.noneOf(Droit.class);
        Arrays.stream(values()).filter(d -> d.defauts.contains(role)).forEach(droits::add);
        return droits;
    }

    /** Ajoute les droits supposés par ceux qui sont donnés. */
    public static Set<Droit> completer(Collection<Droit> droits) {
        EnumSet<Droit> complets = EnumSet.noneOf(Droit.class);
        droits.forEach(d -> {
            complets.add(d);
            complets.addAll(d.suppose);
        });
        return complets;
    }

    private enum Defaut {
        PERSONNE, SCOLARITE(Role.SECRETARIAT), PEDAGOGIE(Role.RESPONSABLE_PEDAGOGIQUE), LES_DEUX(Role.SECRETARIAT, Role.RESPONSABLE_PEDAGOGIQUE);

        private final Set<Role> roles;

        Defaut(Role... roles) {
            this.roles = Set.of(roles);
        }
    }
}
