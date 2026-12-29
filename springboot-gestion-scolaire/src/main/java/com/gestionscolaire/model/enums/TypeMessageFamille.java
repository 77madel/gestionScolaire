package com.gestionscolaire.model.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.List;

/** Messages de l'école aux familles, avec le texte proposé (annexe B). Le nom de l'école est ajouté devant. */
@Getter
@RequiredArgsConstructor
public enum TypeMessageFamille {
    ABSENCE("Absence", "{enfant}, classe {classe}, est absent(e) {jour}. Merci d'appeler la surveillance au {telephone}.", "enfant", "classe", "jour", "telephone"),
    RETARD("Retard", "{enfant}, classe {classe}, est arrivé(e) {retard} {jour}. Merci d'appeler la surveillance au {telephone}.", "enfant", "classe", "retard", "jour", "telephone"),
    BULLETIN("Bulletin disponible", "le bulletin de {enfant} ({periode}) est prêt. Copie dans votre espace parent, version papier à l'école. Info : {telephone}.", "enfant", "periode", "telephone"),
    ECHEANCE("Rappel d'échéance", "la somme de {montant} F CFA pour {enfant} {attendue} le {date}. Si c'est déjà réglé, merci d'ignorer ce message.", "montant", "enfant", "attendue", "date"),
    PAIEMENT("Paiement reçu", "nous avons bien reçu {montant} F CFA pour {enfant}. Reçu n° {recu}. Merci de votre confiance.", "montant", "enfant", "recu"),
    PIECES("Pièces à fournir", "il manque une pièce au dossier d'inscription. {pieces}. Merci de l'apporter au secrétariat.", "pieces"),
    CONVOCATION("Convocation", "la direction souhaite vous rencontrer au sujet de {enfant} le {jour} à {heure}. Merci de confirmer au {telephone}.", "enfant", "jour", "heure", "objet", "telephone"),
    RENDEZ_VOUS("Rendez-vous", "rendez-vous au sujet de {enfant} le {jour} à {heure}. Objet : {objet}. Merci de confirmer au {telephone}.", "enfant", "jour", "heure", "objet", "telephone"),
    REUNION("Réunion de parents", "réunion de parents le {jour} à {heure}. Objet : {objet}. Merci de confirmer au {telephone}.", "enfant", "jour", "heure", "objet", "telephone"),
    ANNONCE("Annonce", "{texte}", "texte"),
    ACCORD("Accord pour WhatsApp", "répondez OUI pour recevoir ici les messages de l'école. Vous pourrez répondre STOP à tout moment."),
    /** Réponse automatique à une question posée sur WhatsApp. */
    REPONSE("Réponse automatique", "{texte}", "texte");

    private final String libelle;
    private final String texte;
    private final List<String> variables;

    TypeMessageFamille(String libelle, String texte, String... variables) {
        this(libelle, texte, List.of(variables));
    }

    /** Ceux dont l'école choisit les mots. */
    public boolean modifiable() {
        return this != ANNONCE && this != REPONSE;
    }
}
