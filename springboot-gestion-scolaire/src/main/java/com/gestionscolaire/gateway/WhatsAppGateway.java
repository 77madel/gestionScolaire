package com.gestionscolaire.gateway;

import java.util.List;

/** Interface professionnelle officielle de WhatsApp (COM-06). */
public interface WhatsAppGateway {

    /**
     * reference : identifiant du message, null s'il n'est pas parti. definitif : un nouvel essai donnerait le même refus.
     * sansWhatsapp : ce numéro ne reçoit pas de message WhatsApp.
     */
    record Resultat(String reference, String erreur, boolean definitif, boolean sansWhatsapp) {
    }

    /** Un modèle accepté par WhatsApp, rempli avec ces valeurs. */
    Resultat envoyerModele(String numeroId, String telephone, String modele, List<String> valeurs);

    /** Texte libre : accepté seulement dans les 24 heures qui suivent un message de la famille. */
    Resultat envoyerTexte(String numeroId, String telephone, String texte);

    boolean estConfiguree();
}
