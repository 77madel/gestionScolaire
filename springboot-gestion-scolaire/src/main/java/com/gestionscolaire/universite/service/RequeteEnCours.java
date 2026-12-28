package com.gestionscolaire.universite.service;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.LinkedHashMap;
import java.util.Map;

/** Adresse et appareil de la requête en cours ; null hors d'une requête (tâche planifiée). */
@Component
class RequeteEnCours {

    private static final int LONGUEUR_ADRESSE = 45;
    /** Dans cet ordre : Edge et Opera se disent aussi Chrome, et Chrome se dit aussi Safari. */
    private static final Map<String, String> NAVIGATEURS = ordonner("Edg", "Edge", "OPR", "Opera", "SamsungBrowser", "Samsung Internet", "Firefox", "Firefox", "Chrome", "Chrome", "Safari", "Safari");
    private static final Map<String, String> SYSTEMES = ordonner("Android", "Android", "iPhone", "iPhone", "iPad", "iPad", "Windows", "Windows", "Mac OS", "Mac", "Linux", "Linux");

    /** En-tête écrit par l'hébergeur ; vide : l'adresse directe. */
    @Value("${app.securite.entete-adresse:}")
    private String entete;

    String adresse() {
        HttpServletRequest requete = requete();
        if (requete == null) {
            return null;
        }
        String transmise = entete.isBlank() ? null : requete.getHeader(entete);
        // Le dernier élément est celui que notre propre serveur a ajouté ; les précédents viennent du visiteur.
        String adresse = transmise == null || transmise.isBlank() ? requete.getRemoteAddr() : transmise.substring(transmise.lastIndexOf(',') + 1).trim();
        return adresse.length() > LONGUEUR_ADRESSE ? adresse.substring(0, LONGUEUR_ADRESSE) : adresse;
    }

    /** Par exemple « Chrome sur Windows ». */
    String appareil() {
        HttpServletRequest requete = requete();
        String agent = requete == null ? null : requete.getHeader("User-Agent");
        if (agent == null) {
            return null;
        }
        String navigateur = trouver(NAVIGATEURS, agent);
        String systeme = trouver(SYSTEMES, agent);
        return navigateur == null ? systeme : systeme == null ? navigateur : navigateur + " sur " + systeme;
    }

    private static HttpServletRequest requete() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes a ? a.getRequest() : null;
    }

    private static String trouver(Map<String, String> noms, String agent) {
        return noms.entrySet().stream().filter(n -> agent.contains(n.getKey())).map(Map.Entry::getValue).findFirst().orElse(null);
    }

    private static Map<String, String> ordonner(String... couples) {
        Map<String, String> noms = new LinkedHashMap<>();
        for (int i = 0; i < couples.length; i += 2) {
            noms.put(couples[i], couples[i + 1]);
        }
        return noms;
    }
}
