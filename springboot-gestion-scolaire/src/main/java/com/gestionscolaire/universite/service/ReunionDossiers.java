package com.gestionscolaire.universite.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.exception.RegleGestionException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Fait passer au dossier gardé tout ce qui tient au dossier en double, et l'inverse (EF-DOS-09). Les notes, versements,
 * présences et cartes suivent leur inscription. Ce qui existe déjà des deux côtés reste sur le double, masqué.
 */
@Component
@RequiredArgsConstructor
class ReunionDossiers {

    /**
     * Table et colonnes qui rendent une ligne unique pour un étudiant, « - » si aucune. DoublonApiTest contrôle qu'aucune table
     * reliée à un étudiant ne manque.
     */
    static final Map<String, String> TABLES = tables();
    /** Tables d'un étudiant qui ne se déplacent pas. */
    static final List<String> NON_DEPLACEES = List.of("univ_archive_dossier");

    private final EntityManager entityManager;
    private final ObjectMapper json;

    /** lignes : identifiants déplacés, par table. compte : ce qu'est devenu le compte du double. */
    record Deplacements(Map<String, List<UUID>> lignes, SortCompte compte) {
    }

    enum SortCompte {
        AUCUN, FERME, DONNE
    }

    private static Map<String, String> tables() {
        Map<String, String> t = new LinkedHashMap<>();
        Stream.of("univ_inscription", "univ_candidature", "univ_demande", "univ_depart", "univ_document_officiel", "univ_justificatif", "univ_message", "univ_pret", "univ_pv_ligne", "univ_reservation",
                "univ_sanction", "univ_piece_etudiant", "univ_modification_identite").forEach(x -> t.put(x, "-"));
        t.put("univ_garant", "utilisateur_id");
        t.put("univ_quitus", "formation_id,service");
        t.put("univ_reinscription", "annee_id,formation_id");
        t.put("univ_semestre_reconnu", "formation_id,semestre");
        // Une seule ligne par étudiant : celle du dossier gardé l'emporte.
        t.put("univ_coordonnees", "");
        t.put("univ_etat_civil", "");
        return t;
    }

    void exigerCompatibles(UUID garde, UUID doublon) {
        refuserSi("SELECT 1 FROM univ_inscription a JOIN univ_inscription b ON b.annee_id = a.annee_id AND b.formation_id = a.formation_id AND b.statut <> 'ANNULEE' WHERE a.statut <> 'ANNULEE'",
                garde, doublon, "Les deux dossiers ont une inscription dans la même formation, la même année. Annulez d'abord celle qui est en trop.");
        refuserSi("SELECT 1 FROM univ_document_officiel a JOIN univ_document_officiel b ON b.type = a.type AND b.formation_id = a.formation_id AND b.etat = 'VALIDE' WHERE a.etat = 'VALIDE'",
                garde, doublon, "Le même document officiel a été délivré dans les deux dossiers. Annulez d'abord celui qui est en trop.");
        refuserSi("SELECT 1 FROM univ_reservation a JOIN univ_reservation b ON b.ouvrage_id = a.ouvrage_id AND b.statut IN ('EN_ATTENTE', 'PRETE') WHERE a.statut IN ('EN_ATTENTE', 'PRETE')",
                garde, doublon, "Le même livre est réservé dans les deux dossiers. Annulez d'abord une des réservations.");
    }

    private void refuserSi(String requete, UUID garde, UUID doublon, String message) {
        if (!entityManager.createNativeQuery(requete + " AND a.eleve_id = :garde AND b.eleve_id = :doublon").setParameter("garde", garde).setParameter("doublon", doublon).setMaxResults(1).getResultList().isEmpty()) {
            throw new RegleGestionException(message);
        }
    }

    Map<String, List<UUID>> deplacer(UUID garde, UUID doublon) {
        entityManager.flush();
        Map<String, List<UUID>> lignes = new LinkedHashMap<>();
        TABLES.forEach((table, colonnes) -> {
            String sansConflit = colonnes.equals("-") ? "" : " AND NOT EXISTS (SELECT 1 FROM " + table + " o WHERE o.eleve_id = :garde"
                    + Stream.of(colonnes.split(",")).filter(c -> !c.isEmpty()).map(c -> " AND o." + c + " = t." + c).collect(Collectors.joining()) + ")";
            Query requete = entityManager.createNativeQuery("SELECT " + cle(table) + " FROM " + table + " t WHERE t.eleve_id = :doublon" + sansConflit, UUID.class).setParameter("doublon", doublon);
            if (!sansConflit.isEmpty()) {
                requete.setParameter("garde", garde);
            }
            @SuppressWarnings("unchecked")
            List<UUID> ids = requete.getResultList();
            if (!ids.isEmpty()) {
                changer(table, ids, doublon, garde);
                lignes.put(table, ids);
            }
        });
        entityManager.clear();
        return lignes;
    }

    /** Ce qui a été ajouté au dossier gardé depuis la fusion y reste. */
    void remettre(Map<String, List<UUID>> lignes, UUID garde, UUID doublon) {
        entityManager.flush();
        lignes.forEach((table, ids) -> changer(table, ids, garde, doublon));
        entityManager.clear();
    }

    private void changer(String table, List<UUID> ids, UUID de, UUID vers) {
        // La ligne unique d'un étudiant n'a pas d'autre identifiant que lui.
        boolean unique = TABLES.get(table).isEmpty();
        Query requete = entityManager.createNativeQuery("UPDATE " + table + " SET eleve_id = :vers WHERE eleve_id = :de" + (unique ? "" : " AND id IN (:ids)")).setParameter("vers", vers).setParameter("de", de);
        if (!unique) {
            requete.setParameter("ids", ids);
        }
        requete.executeUpdate();
    }

    private static String cle(String table) {
        return TABLES.get(table).isEmpty() ? "eleve_id" : "id";
    }

    String ecrire(Deplacements d) {
        try {
            return json.writeValueAsString(d);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    Deplacements lire(String texte) {
        try {
            return json.readValue(texte, Deplacements.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
