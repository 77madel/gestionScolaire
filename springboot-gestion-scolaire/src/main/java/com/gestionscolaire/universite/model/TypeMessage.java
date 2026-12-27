package com.gestionscolaire.universite.model;

import lombok.Getter;

import java.util.List;
import java.util.stream.Stream;

/**
 * Messages que l'université envoie. L'avis dans l'application part toujours, quand la personne a un compte ; la direction
 * choisit pour chaque type s'il part aussi par courriel ou par SMS, et comment il est présenté (EF-POR-04, EF-POR-05).
 */
@Getter
public enum TypeMessage {

    CANDIDATURE("Candidature : dossier ouvert, pièce refusée, décision", true, List.of("numero"), "Votre candidature {numero}"),
    REINSCRIPTION("Réinscription en ligne enregistrée", true, List.of("matricule"), "{titre}"),
    RELANCE("Relance pour des frais en retard", true, List.of("matricule", "formation", "annee", "retard", "reste", "echeance"), "Frais de scolarité à régler", """
            Bonjour {prenom} {nom},

            Il reste {retard} FCFA à régler depuis le {echeance} pour {formation}, année {annee}.
            Si vous avez déjà payé, présentez votre reçu à la scolarité.

            {universite}""", "{prenom} {nom}, il reste {retard} FCFA à régler depuis le {echeance}. {universite}"),
    EMPLOI_DU_TEMPS("Changement d'emploi du temps", false, List.of("matricule"), "{titre}"),
    ABSENCE("Absences et justificatifs", false, List.of("matricule"), "{titre}"),
    COURS("Documents de cours et devoirs", false, List.of("matricule"), "{titre}"),
    EXAMEN("Convocation à un examen", false, List.of("matricule"), "{titre}"),
    RESULTATS("Résultats publiés par le jury", false, List.of("matricule"), "{titre}"),
    DEMANDE("Réponse à une demande ou une réclamation", false, List.of("matricule"), "{titre}"),
    STAGE("Stages, mémoires et soutenances", false, List.of("matricule"), "{titre}"),
    BIBLIOTHEQUE("Prêts et réservations de la bibliothèque", false, List.of("matricule"), "{titre}"),
    DOSSIER("Pièce du dossier à renouveler", false, List.of("matricule"), "{titre}"),
    /** Un étudiant majeur choisit ce que son garant reçoit. */
    GARANT("Avis au garant : frais en retard, résultats, absences", true, List.of("etudiant"), "{titre}"),
    /** Ses canaux se choisissent à chaque annonce. */
    ANNONCE("Annonces", false, List.of(), "{titre}");

    private final String libelle;
    private final boolean emailParDefaut;
    /** Mots remplacés pour chaque personne. */
    private final List<String> mots;
    private final String objet;
    private final String texte;
    private final String texteSms;

    TypeMessage(String libelle, boolean emailParDefaut, List<String> mots, String objet) {
        this.libelle = libelle;
        this.emailParDefaut = emailParDefaut;
        this.mots = Stream.of(List.of("prenom", "nom"), mots, List.of("titre", "message", "universite")).flatMap(List::stream).toList();
        this.objet = objet;
        this.texte = "Bonjour {prenom} {nom},\n\n{message}\n\n{universite}";
        this.texteSms = "{message} {universite}";
    }

    TypeMessage(String libelle, boolean emailParDefaut, List<String> mots, String objet, String texte, String texteSms) {
        this.libelle = libelle;
        this.emailParDefaut = emailParDefaut;
        this.mots = Stream.of(List.of("prenom", "nom"), mots, List.of("universite")).flatMap(List::stream).toList();
        this.objet = objet;
        this.texte = texte;
        this.texteSms = texteSms;
    }
}
