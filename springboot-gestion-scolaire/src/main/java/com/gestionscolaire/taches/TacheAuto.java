package com.gestionscolaire.taches;

import lombok.Getter;

/** Ce que l'application fait seule, pour chaque école. Le nom sert de clé en base : il ne change pas. */
@Getter
public enum TacheAuto {

    INSCRIPTIONS_A_VALIDER("Inscriptions", "Rappeler les inscriptions à valider", "Prévient la direction quand un dossier attend depuis trop longtemps.", "Chaque heure, de 7 h à 18 h", "/ecole/inscriptions/a-valider", true),
    PIECES_MANQUANTES("Inscriptions", "Rappeler les pièces manquantes", "Écrit aux familles dont le dossier n'est pas complet.", "Chaque matin", "/ecole/inscriptions/a-valider", false),

    MESSAGES_ABSENCE("Absences", "Envoyer les messages d'absence", "Prévient la famille d'un élève absent ou en retard.", "Chaque minute", "/ecole/absences", true),
    RAPPEL_APPELS("Absences", "Rappeler les appels oubliés", "Prévient l'enseignant, puis la surveillance.", "Toutes les 5 minutes, de 6 h à 19 h", "/ecole/absences", true),
    DECROCHAGE("Absences", "Repérer les élèves qui risquent de décrocher", "Signale les élèves souvent absents ou en forte baisse.", "Le lundi matin", "/ecole/absences", false),

    CALCUL_BULLETINS("Notes et bulletins", "Calculer les bulletins", "Prépare les bulletins d'une période finie. La direction les publie.", "Chaque nuit", "/ecole/bulletins", false),
    RAPPEL_NOTES("Notes et bulletins", "Rappeler les notes à saisir", "Prévient les enseignants avant la date limite.", "Chaque matin", "/ecole/bulletins", false),

    RAPPEL_ECHEANCES("Frais", "Rappeler les échéances aux familles", "Écrit avant et après la date de paiement.", "Chaque matin", "/ecole/paiements-scolarite", false),
    CAISSES_A_COMPTER("Frais", "Rappeler les caisses à compter", "Prévient les personnes qui ont encaissé dans la journée.", "Chaque soir", "/ecole/paiements-scolarite", false),

    CLASSES_PLEINES("Classes", "Signaler les classes presque pleines", "Prévient la direction avant que les places manquent.", "Chaque matin", "/ecole/classes", false),
    PREMIER_EMPLOI_DU_TEMPS("Classes", "Proposer le premier emploi du temps", "Compose un brouillon quand tout est prêt. Quelqu'un le relit et le publie.", "Chaque nuit", "/ecole/emploi-du-temps", false),

    RELEVE_HEURES("Personnel", "Relever les heures faites", "Compte les heures des enseignants d'après les appels.", "Chaque nuit", "/ecole/personnel", false),
    CONTRATS("Personnel", "Rappeler les contrats à renouveler", "Prévient avant la fin d'un contrat ou d'un papier.", "Chaque matin", "/ecole/personnel/echeances", false),
    HEURES_DU_MOIS("Personnel", "Annoncer les heures du mois", "Demande aux enseignants de vérifier leurs heures.", "Le 1er du mois", "/ecole/personnel", false),

    DOSSIERS_EXAMEN("Examens et passage", "Suivre les dossiers d'examen", "Rappelle ce qui manque avant la date limite.", "Chaque matin", "/ecole/examens", false),
    FIN_ANNEE("Examens et passage", "Proposer les décisions de fin d'année", "Prépare les passages et les redoublements. Le conseil décide.", "Chaque nuit", "/ecole/decisions-fin-annee", false),

    RAPPEL_RENDEZ_VOUS("Familles", "Rappeler les rendez-vous", "Écrit la veille aux familles.", "Chaque soir", "/ecole/messages", false),

    SYNTHESE("Direction", "Annoncer la synthèse de la semaine", "Prévient la direction que la synthèse est prête.", "Chaque semaine, le jour choisi", "/ecole/statistiques", false),
    ETATS_A_RENDRE("Direction", "Rappeler les états à rendre", "Prévient une semaine avant la date, puis la veille.", "Chaque matin", "/ecole/statistiques/etats", false),

    DEMANDES_DONNEES("Protection des données", "Rappeler les demandes des familles", "Prévient la direction quand une demande attend depuis une semaine.", "Chaque matin", "/ecole/donnees", false),
    EFFACEMENT("Protection des données", "Effacer les données trop anciennes", "Efface seulement ce que la direction a choisi, après la durée choisie.", "Chaque nuit", "/ecole/donnees/durees", false);

    private final String groupe;
    private final String libelle;
    private final String description;
    private final String quand;
    /** Page où l'on voit le résultat, ou les réglages. */
    private final String lien;
    /** Repasse vite toute seule : un échec n'a pas besoin d'un nouvel essai à part. */
    private final boolean frequente;

    TacheAuto(String groupe, String libelle, String description, String quand, String lien, boolean frequente) {
        this.groupe = groupe;
        this.libelle = libelle;
        this.description = description;
        this.quand = quand;
        this.lien = lien;
        this.frequente = frequente;
    }
}
