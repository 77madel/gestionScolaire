package com.gestionscolaire.acces;

import com.gestionscolaire.model.enums.Role;
import lombok.Getter;

import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static com.gestionscolaire.model.enums.Role.ECONOME;
import static com.gestionscolaire.model.enums.Role.RESPONSABLE_PEDAGOGIQUE;
import static com.gestionscolaire.model.enums.Role.SECRETARIAT;
import static com.gestionscolaire.model.enums.Role.SURVEILLANCE;

/**
 * Ce que la direction d'une école ouvre ou ferme à son personnel (cahier V2, § 3.2 et 3.3). Chaque droit porte les adresses qu'il ouvre ;
 * une adresse absente d'ici, de COMMUNES et de RESERVEES est refusée à tous, sauf à la direction.
 */
@Getter
public enum DroitEcole {

    ELEVES_LISTE("Élèves", "Voir la liste des élèves, leur photo et leur classe", Set.of(SECRETARIAT, RESPONSABLE_PEDAGOGIQUE, SURVEILLANCE, ECONOME), Set.of(),
            "GET /api/eleves", "GET /api/eleves/*", "GET /api/eleves/*/photo", "GET /api/eleves/matricule/*", "GET /api/inscriptions/classe/*", "GET /api/inscriptions/eleve/*/historique"),
    ELEVES_DOSSIER("Élèves", "Voir tout le dossier : naissance, adresse, parents, inscriptions", Set.of(SECRETARIAT, RESPONSABLE_PEDAGOGIQUE, SURVEILLANCE), Set.of(ELEVES_LISTE),
            "GET /api/tuteurs", "GET /api/tuteurs/eleve/**", "GET /api/inscriptions/*", "GET /api/inscriptions/*/dossier", "GET /api/inscriptions/eleve/*/changements-classe", "GET /api/sorties-eleves/**"),
    INSCRIRE("Élèves", "Inscrire : fiches, parents, pièces et préinscriptions", Set.of(SECRETARIAT), Set.of(ELEVES_DOSSIER),
            "POST|PUT /api/eleves/**", "GET|POST|PUT|DELETE /api/tuteurs/**", "POST /api/inscriptions", "GET|POST /api/inscriptions/sans-internet", "GET /api/inscriptions/dossiers/**", "GET /api/inscriptions/dossiers", "GET /api/inscriptions/reglages",
            "POST /api/inscriptions/*/soumettre", "POST /api/inscriptions/*/rappel-pieces", "POST /api/inscriptions/*/incomplet",
            "GET|POST|DELETE /api/pieces-justificatives/**", "GET|POST /api/preinscriptions/**"),
    ELEVES_SUPPRIMER("Élèves", "Supprimer une fiche ou une inscription, et rétablir une fiche supprimée", Set.of(), Set.of(INSCRIRE),
            "DELETE /api/eleves/*", "GET /api/eleves/supprimes", "POST /api/eleves/*/restaurer", "DELETE /api/inscriptions/*"),
    ELEVES_EXPORTER("Élèves", "Exporter la liste des élèves en PDF et Excel", Set.of(SECRETARIAT, RESPONSABLE_PEDAGOGIQUE, SURVEILLANCE), Set.of(ELEVES_LISTE), "GET /api/export/eleves/**"),
    SORTIES_GERER("Élèves", "Enregistrer le départ d'un élève", Set.of(), Set.of(ELEVES_DOSSIER), "POST /api/sorties-eleves/**"),

    DOCUMENTS_DELIVRER("Élèves", "Délivrer certificats, attestations, relevés et listes, et sortir le dossier d'un ancien élève", Set.of(), Set.of(ELEVES_DOSSIER),
            "GET|POST /api/documents-scolaires", "GET /api/documents-scolaires/*/pdf", "GET /api/documents-scolaires/eleve/**", "GET /api/documents-scolaires/anciens"),

    CARTES_VOIR("Cartes", "Voir les cartes des élèves", Set.of(SURVEILLANCE), Set.of(ELEVES_LISTE), "GET /api/cartes-eleves/**"),
    CARTES_GERER("Cartes", "Imprimer un duplicata et annuler une carte", Set.of(), Set.of(CARTES_VOIR), "POST /api/cartes-eleves/**"),

    PAIEMENTS_ENCAISSER("Finances", "Encaisser, donner un reçu et voir ce que doit un élève", Set.of(SECRETARIAT, ECONOME), Set.of(ELEVES_LISTE),
            "GET|POST /api/paiements-scolarite", "GET /api/paiements-scolarite/*", "GET /api/paiements-scolarite/situation", "GET /api/paiements-scolarite/recherche",
            "GET /api/paiements-scolarite/*/recu/pdf", "POST /api/paiements-scolarite/*/annulation", "GET|POST /api/remises-scolarite",
            "GET /api/caisses/mienne", "POST /api/caisses/*/compter", "POST /api/caisses/*/reprendre", "GET /api/caisses/*", "GET /api/caisses/*/pdf",
            "GET|POST /api/caisses/sans-internet", "POST /api/caisses/sans-internet/preparer", "POST /api/caisses/sans-internet/*/reprendre"),
    PAIEMENTS_ENSEMBLE("Finances", "Voir les totaux, les retards et la liste des impayés, et les exporter", Set.of(ECONOME), Set.of(ELEVES_LISTE),
            "GET /api/paiements-scolarite/comptes", "GET /api/paiements-scolarite/impayes/excel", "GET /api/paiements-scolarite/statistiques", "GET /api/paiements-scolarite/ecritures",
            "GET /api/remises-scolarite/annee/*"),
    TARIFS_GERER("Finances", "Fixer les frais, les échéances et les rappels aux familles", Set.of(ECONOME), Set.of(),
            "GET|PUT|DELETE /api/tarifs-scolarite/**", "GET|PUT /api/paiements-scolarite/reglages", "PUT /api/paiements-scolarite/rappels/*"),
    CAISSES_CONTROLER("Finances", "Contrôler les caisses des autres", Set.of(), Set.of(),
            "GET /api/caisses", "GET /api/caisses/*", "GET /api/caisses/*/pdf", "POST /api/caisses/*/valider", "POST /api/caisses/*/renvoyer"),
    DEPENSES("Finances", "Voir et saisir les dépenses", Set.of(ECONOME), Set.of(), "GET|POST|PUT|DELETE /api/depenses/**"),

    ABSENCES_VOIR("Absences et discipline", "Voir les absences et les lettres d'avertissement", Set.of(RESPONSABLE_PEDAGOGIQUE, SURVEILLANCE), Set.of(ELEVES_LISTE),
            "GET /api/absences/**", "GET /api/appels/**", "GET /api/suivi-absences/**", "GET /api/lettres-avertissement/**"),
    ABSENCES_GERER("Absences et discipline", "Faire l'appel, justifier une absence, envoyer une lettre", Set.of(SURVEILLANCE), Set.of(ABSENCES_VOIR),
            "POST|PUT|DELETE /api/absences/**", "PUT /api/appels", "POST /api/suivi-absences/**", "POST /api/lettres-avertissement"),
    DISCIPLINE_VOIR("Absences et discipline", "Voir la discipline", Set.of(RESPONSABLE_PEDAGOGIQUE, SURVEILLANCE), Set.of(ELEVES_LISTE), "GET /api/incidents-discipline/**", "GET /api/incidents-discipline"),
    DISCIPLINE_GERER("Absences et discipline", "Examiner les incidents et les félicitations, et sanctionner", Set.of(SURVEILLANCE), Set.of(DISCIPLINE_VOIR), "POST|DELETE /api/incidents-discipline/**", "POST /api/incidents-discipline"),
    BILLETS("Absences et discipline", "Noter les entrées et remettre les billets d'entrée, de sortie et de retard", Set.of(SURVEILLANCE), Set.of(ELEVES_LISTE), "GET|POST /api/billets", "GET /api/billets/**", "GET|POST /api/entrees", "POST|DELETE /api/entrees/*"),
    MANUELS("Absences et discipline", "Prêter les manuels et noter leur retour", Set.of(SURVEILLANCE), Set.of(ELEVES_LISTE), "GET|POST /api/manuels", "GET|POST|DELETE /api/manuels/**"),

    CLASSES_GERER("Classes et emploi du temps", "Créer et modifier classes, niveaux, filières et matières", Set.of(RESPONSABLE_PEDAGOGIQUE), Set.of(),
            "POST|PUT|DELETE /api/classes/**", "POST|PUT|DELETE /api/niveaux/**", "POST|PUT|DELETE /api/filieres/**", "POST|PUT|DELETE /api/matieres/**", "POST|PUT|DELETE /api/matiere-niveau/**"),
    CLASSES_REPARTIR("Classes et emploi du temps", "Répartir les élèves entre les classes et changer un élève de classe", Set.of(RESPONSABLE_PEDAGOGIQUE), Set.of(ELEVES_LISTE),
            "POST /api/inscriptions/*/transferer", "GET|POST /api/repartition-classes"),
    EDT_VOIR("Classes et emploi du temps", "Voir les emplois du temps", Set.of(RESPONSABLE_PEDAGOGIQUE, SURVEILLANCE), Set.of(),
            "GET /api/creneaux-edt/**", "GET /api/export/edt/**", "GET /api/emplois-du-temps/**", "GET /api/grilles-horaires", "GET /api/disponibilites/*", "GET /api/affectations-enseignants/**", "GET /api/enseignants", "GET /api/enseignants/*"),
    EDT_GERER("Classes et emploi du temps", "Composer les emplois du temps et gérer les salles", Set.of(RESPONSABLE_PEDAGOGIQUE), Set.of(EDT_VOIR),
            "POST|PUT|DELETE /api/emplois-du-temps/**", "PUT|DELETE /api/grilles-horaires/**", "PUT /api/disponibilites/*", "POST|PUT|DELETE /api/salles/**"),
    PERIODES_GERER("Classes et emploi du temps", "Régler les périodes, les dates limites de saisie, les jours fériés et les congés", Set.of(RESPONSABLE_PEDAGOGIQUE), Set.of(), "POST|PUT|DELETE /api/periodes/**", "POST|PUT|DELETE /api/jours-non-travailles/**"),

    ENSEIGNANTS_VOIR("Personnel", "Voir les enseignants et leur charge", Set.of(RESPONSABLE_PEDAGOGIQUE, SURVEILLANCE, ECONOME), Set.of(),
            "GET /api/enseignants", "GET /api/enseignants/**", "GET /api/affectations-enseignants/**", "GET /api/export/enseignants/**"),
    ENSEIGNANTS_GERER("Personnel", "Modifier les fiches des enseignants, leurs contrats et leurs classes", Set.of(RESPONSABLE_PEDAGOGIQUE), Set.of(ENSEIGNANTS_VOIR),
            "GET|POST|PUT|DELETE /api/personnel/dossiers/**", "POST|PUT|DELETE /api/enseignants/**", "POST|DELETE /api/affectations-enseignants/**"),
    ENSEIGNANTS_ABSENCES("Personnel", "Noter les absences des enseignants, les remplacer et déplacer un cours", Set.of(RESPONSABLE_PEDAGOGIQUE, SURVEILLANCE), Set.of(ABSENCES_VOIR, ENSEIGNANTS_VOIR),
            "GET|POST|DELETE /api/remplacements/**", "GET|POST /api/personnel/absences", "PUT|DELETE /api/personnel/absences/*"),
    HEURES_VOIR("Personnel", "Voir les heures faites et imprimer l'état du mois", Set.of(RESPONSABLE_PEDAGOGIQUE, SURVEILLANCE, ECONOME), Set.of(ENSEIGNANTS_VOIR), "GET /api/personnel/heures/**", "GET /api/personnel/heures"),
    HEURES_GERER("Personnel", "Valider, corriger et ajouter des heures", Set.of(RESPONSABLE_PEDAGOGIQUE), Set.of(HEURES_VOIR), "POST|PUT /api/personnel/heures/**", "POST /api/personnel/heures"),

    NOTES_VOIR("Notes et bulletins", "Voir les notes et les bulletins", Set.of(RESPONSABLE_PEDAGOGIQUE), Set.of(ELEVES_LISTE),
            "GET /api/notes/**", "GET /api/evaluations/**", "GET /api/bulletins/**", "GET /api/parametrage-evaluation/**"),
    NOTES_GERER("Notes et bulletins", "Saisir et corriger les notes, préparer les bulletins", Set.of(RESPONSABLE_PEDAGOGIQUE), Set.of(NOTES_VOIR),
            "POST|PUT|DELETE /api/notes/**", "GET /api/notes/supprimes", "POST|PUT|DELETE /api/evaluations/**", "POST|PUT /api/bulletins/**", "POST|PUT|DELETE /api/parametrage-evaluation/**"),
    COURS_VOIR("Notes et bulletins", "Voir les cours et les devoirs mis en ligne", Set.of(RESPONSABLE_PEDAGOGIQUE), Set.of(),
            "GET /api/cours/**", "GET /api/chapitres/**", "GET /api/supports/**", "GET /api/devoirs/**", "GET /api/devoir-soumissions/**"),
    CAHIER("Notes et bulletins", "Suivre le cahier de textes et fixer la progression des programmes", Set.of(RESPONSABLE_PEDAGOGIQUE), Set.of(), "GET|PUT /api/cahier-de-textes/**", "GET /api/cahier-de-textes"),
    EXAMENS("Examens et passage", "Préparer les examens : candidats, dossiers, salles, copies et résultats", Set.of(RESPONSABLE_PEDAGOGIQUE), Set.of(ELEVES_LISTE), "GET|POST|PUT|DELETE /api/examens/**", "GET|POST|PUT|DELETE /api/examens"),
    PASSAGE("Examens et passage", "Préparer et décider les passages en fin d'année, et l'orientation", Set.of(RESPONSABLE_PEDAGOGIQUE), Set.of(ELEVES_LISTE), "GET|POST /api/decisions-fin-annee/**", "GET|PUT /api/orientation/**"),
    ANCIENS("Examens et passage", "Suivre ce que deviennent les anciens élèves, avec leur accord", Set.of(SECRETARIAT, RESPONSABLE_PEDAGOGIQUE), Set.of(ELEVES_LISTE), "GET|PUT|DELETE /api/anciens-eleves/**", "GET /api/anciens-eleves"),

    STATISTIQUES("Pilotage", "Voir et exporter les statistiques", Set.of(RESPONSABLE_PEDAGOGIQUE, SURVEILLANCE), Set.of(), "GET /api/pilotage/**"),
    ANNONCES("Pilotage", "Écrire aux familles : annonces, rendez-vous, et suivi des messages", Set.of(SECRETARIAT, RESPONSABLE_PEDAGOGIQUE, SURVEILLANCE), Set.of(ELEVES_LISTE),
            "GET|POST /api/messages-ecole/**", "GET|POST /api/rendez-vous/**"),
    VITRINE("Pilotage", "Modifier le site de l'école", Set.of(), Set.of(), "GET|POST|PUT|DELETE /api/vitrine/**", "PUT /api/etablissement/*/vitrine");

    /** Rôles dont la direction règle les droits. */
    public static final Set<Role> BASES = EnumSet.of(SECRETARIAT, RESPONSABLE_PEDAGOGIQUE, SURVEILLANCE, ECONOME);

    /** Ouvertes à tout le personnel : son compte, et ce qui sert à remplir les listes de choix. */
    static final List<String> COMMUNES = List.of(
            "GET|POST|PUT /api/mon-compte/**", "GET|POST /api/auth/**", "GET|POST|PUT|DELETE /api/public/**", "GET|POST /api/espace-eleve/notifications/**", "GET /api/droits/moi", "GET /api/ma-journee", "GET|POST /api/signalements", "GET|PUT /api/signalements/*",
            "GET /api/etablissement", "GET /api/etablissement/profil", "GET /api/etablissement/*/logo", "GET /api/annees-scolaires/**", "GET /api/periodes/**", "GET /api/jours-non-travailles", "GET /api/classes/**", "GET /api/niveaux/**",
            "GET /api/filieres/**", "GET /api/matieres/**", "GET /api/matiere-niveau/**", "GET /api/salles/**", "GET /api/cartes-eleves/controle/*", "GET /actuator/**");

    /** Jamais ouvertes par un droit : elles restent à la direction, à l'enseignant du cours, à la plateforme ou aux familles. */
    static final List<String> RESERVEES = List.of(
            "GET|POST|PUT|DELETE /api/utilisateurs/**", "GET|POST|PUT|DELETE /api/securite/**", "GET|POST|PUT|DELETE /api/droits/**", "GET /api/journal-audit/**", "GET|PUT /api/reglage-absences", "GET|POST|PUT|DELETE /api/reglage-messages/**", "GET|POST|DELETE /api/sauvegardes/**",
            "GET|PUT /api/eleves/*/sante", "GET /api/eleves/moi", "GET /api/tuteurs/moi", "GET|POST /api/demandes-transfert/**",
            "POST /api/inscriptions/valider-lot", "POST /api/inscriptions/*/valider", "POST /api/inscriptions/*/provisoire", "POST /api/inscriptions/*/correction", "POST /api/inscriptions/*/rejeter", "PUT /api/inscriptions/reglages",
            "POST /api/paiements-scolarite/*/annulation/*", "POST /api/paiements-scolarite/*/remboursement", "GET /api/paiements-scolarite/a-decider", "PUT|DELETE /api/paiements-scolarite/echeancier/*",
            "POST /api/remises-scolarite/*/*", "POST /api/caisses/sans-internet/*/annuler",
            "GET|POST|PUT|DELETE /api/documents-scolaires/reglages/**", "GET|PUT /api/documents-scolaires/reglages", "POST /api/documents-scolaires/*/annuler",
            "POST /api/bulletins/publier", "POST /api/bulletins/*/nouvelle-version", "POST /api/bulletins/*/liberer", "DELETE /api/bulletins/*", "PUT /api/bulletins/reglages",
            "POST /api/pilotage/etats", "POST|DELETE /api/pilotage/etats/**", "GET /api/pilotage/synthese", "GET|PUT /api/pilotage/reglages",
            "GET|POST /api/bulletins/envois/**", "GET /api/bulletins/envois", "GET /api/bulletins/retenus",
            "POST|PUT|DELETE /api/annees-scolaires/**", "GET|POST|PUT|DELETE /api/etablissement/**", "GET /api/statistiques/plateforme/**", "POST /api/enseignants/creer-avec-compte",
            "POST|PUT|DELETE /api/cours/**", "POST|PUT|DELETE /api/chapitres/**", "POST|PUT|DELETE /api/supports/**", "POST|PUT|DELETE /api/devoirs/**", "POST /api/devoir-soumissions/**",
            "POST /api/decisions-fin-annee/*/rouvrir", "PUT /api/decisions-fin-annee/reglages", "GET /api/annees-scolaires/*/rentree", "GET|PUT|POST /api/mes-examens/**", "GET /api/mes-examens",
            "GET|PUT|DELETE /api/mon-cahier/**", "GET|PUT /api/mon-cahier", "GET|POST|DELETE /api/mon-dossier/**", "GET /api/mon-dossier", "POST /api/incidents-discipline/sanctions/*/repondre", "GET|PUT /api/reglage-vie-scolaire",
            "GET|POST|PUT /api/donnees-ecole/**", "GET /api/automatismes", "PUT /api/automatismes/*",
            "GET|POST|PUT /api/espace-eleve/**");

    private final String module;
    private final String libelle;
    private final Set<Role> defaut;
    /** Droits sans lesquels celui-ci ne sert à rien : ils viennent avec lui. */
    private final Set<DroitEcole> suppose;
    private final List<String> adresses;

    DroitEcole(String module, String libelle, Set<Role> defaut, Set<DroitEcole> suppose, String... adresses) {
        this.module = module;
        this.libelle = libelle;
        this.defaut = defaut;
        this.suppose = suppose;
        this.adresses = List.of(adresses);
    }

    static Set<DroitEcole> parDefaut(Role role) {
        Set<DroitEcole> droits = EnumSet.noneOf(DroitEcole.class);
        Arrays.stream(values()).filter(d -> d.defaut.contains(role)).forEach(droits::add);
        return droits;
    }

    /** Avec ceux qu'ils supposent. Un droit ne suppose que des droits déclarés avant lui. */
    static Set<DroitEcole> completer(Collection<DroitEcole> droits) {
        Set<DroitEcole> complets = EnumSet.noneOf(DroitEcole.class);
        droits.forEach(d -> {
            complets.add(d);
            complets.addAll(completer(d.suppose));
        });
        return complets;
    }

    /** Retire ces droits, et ceux qui ne servent à rien sans eux. */
    static void retirer(Set<DroitEcole> droits, Collection<DroitEcole> fermes) {
        droits.removeIf(d -> completer(List.of(d)).stream().anyMatch(fermes::contains));
    }

    /** Un droit retiré de l'application depuis est ignoré. */
    static Set<DroitEcole> lire(String droits) {
        Set<String> noms = Set.of(droits.split(","));
        Set<DroitEcole> connus = EnumSet.noneOf(DroitEcole.class);
        Arrays.stream(values()).filter(d -> noms.contains(d.name())).forEach(connus::add);
        return connus;
    }

    static String ecrire(Collection<DroitEcole> choisis) {
        return completer(choisis).stream().map(DroitEcole::name).collect(Collectors.joining(","));
    }
}
