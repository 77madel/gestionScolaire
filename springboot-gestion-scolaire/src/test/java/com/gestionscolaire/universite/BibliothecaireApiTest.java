package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import com.gestionscolaire.security.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Le bibliothécaire tient la bibliothèque et n'atteint rien d'autre (matrice des permissions, profil BI). */
class BibliothecaireApiTest extends PlanningTestBase {

    private static final String BIB = API + "/bibliotheque";

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping adresses;

    private final UUID compte = UUID.randomUUID();
    private final String login = "bib." + compte;
    private String bibliothecaire;

    @BeforeEach
    void ouvrirCompte() throws Exception {
        jdbc.update("INSERT INTO utilisateur (id, etablissement_id, nom, prenom, login, mot_de_passe_hash, role, statut_actif, date_creation) "
                + "VALUES (?, ?, 'Sissoko', 'Mariam', ?, ?, 'BIBLIOTHECAIRE', true, now())", compte, UNIVERSITE, login, MOT_DE_PASSE);
        bibliothecaire = jetonDe(login);
    }

    @AfterEach
    void retirerCompte() {
        TenantContext.clear();
        for (String table : new String[]{"univ_reservation", "univ_pret", "univ_exemplaire", "univ_ouvrage"}) {
            jdbc.update("DELETE FROM " + table);
        }
        jdbc.update("DELETE FROM notification_interne WHERE etablissement_id = ?", UNIVERSITE);
        jdbc.update("DELETE FROM refresh_token WHERE utilisateur_id = ?", compte);
        jdbc.update("DELETE FROM journal_audit WHERE utilisateur_id = ?", compte);
        jdbc.update("DELETE FROM utilisateur WHERE id = ?", compte);
    }

    @Test
    void ilTientLeCatalogueLesPretsEtLesRegles() throws Exception {
        String id = creer(bibliothecaire, "/bibliotheque/ouvrages", ouvrage()).at("/ouvrage/id").asText();
        appeler(bibliothecaire, post(BIB + "/ouvrages/" + id + "/exemplaires"), Map.of("nombre", 1, "code", "LIV-1")).andExpect(status().isCreated());
        JsonNode reglage = lire(bibliothecaire, get(BIB + "/reglage"));
        appeler(bibliothecaire, put(BIB + "/reglage"), reglage).andExpect(status().isOk());
        appeler(scolarite, put(BIB + "/reglage"), reglage).andExpect(status().isForbidden());
        appeler(bibliothecaire, get(BIB + "/prets"), null).andExpect(status().isOk());
        appeler(bibliothecaire, post(BIB + "/ouvrages/" + id + "/archivage?archive=true"), null).andExpect(status().isOk());
        assertThat(lire(bibliothecaire, get(BIB + "/catalogue?archives=true")).get("total").asInt()).isEqualTo(1);
    }

    @Test
    void ilOuvreSaSessionSonCompteEtSesNotifications() throws Exception {
        assertThat(lire(bibliothecaire, get("/api/etablissement/profil")).get("modulesActifs").toString()).contains("LMD");
        appeler(bibliothecaire, get("/api/mon-compte"), null).andExpect(status().isOk());
        appeler(bibliothecaire, get("/api/espace-eleve/notifications/non-lues/count"), null).andExpect(status().isOk());
    }

    /** Toutes les adresses de DoniSo sont essayées : une nouvelle, ouverte par erreur, fait échouer ce test. */
    @Test
    void ilNAtteintRienDAutre() throws Exception {
        Set<String> ouvertes = new TreeSet<>();
        int essais = 0;
        for (var info : adresses.getHandlerMethods().keySet()) {
            for (String motif : info.getPatternValues()) {
                if (!motif.startsWith("/api/") || motif.startsWith("/api/auth/") || motif.startsWith("/api/public/") || motif.startsWith("/api/mon-compte")
                        || motif.startsWith("/api/universite/bibliotheque") || motif.startsWith("/api/espace-eleve/notifications")) {
                    continue;
                }
                for (RequestMethod methode : info.getMethodsCondition().getMethods()) {
                    String adresse = motif.replaceAll("\\{[^}]+}", UUID.randomUUID().toString());
                    essais++;
                    if (mockMvc.perform(request(HttpMethod.valueOf(methode.name()), adresse).header("Authorization", bibliothecaire))
                            .andReturn().getResponse().getStatus() != 403) {
                        ouvertes.add(methode + " " + motif);
                    }
                }
            }
        }
        assertThat(essais).isGreaterThan(300);
        assertThat(ouvertes).containsExactly("GET /api/etablissement/profil");
    }

    @Test
    void ilEstPrevenuDUnMemoireACataloguer() throws Exception {
        UUID memoire = UUID.randomUUID();
        String awa = jetonDe("awa.planning");
        jdbc.update("INSERT INTO univ_memoire (id, etablissement_id, inscription_id, genre, theme, resume, statut, propose_le, ec_id, directeur_id) "
                + "VALUES (?, ?, ?, 'MEMOIRE', 'Stocks des pharmacies', 'Résumé', 'SOUTENU', now(), ?, ?)", memoire, UNIVERSITE, inscriptionAwa, ec, keita);
        mockMvc.perform(multipart(API + "/mon-memoire/versions").file(new MockMultipartFile("fichier", "m.pdf", "application/pdf", "%PDF-1.4 test".getBytes()))
                .header("Authorization", awa)).andExpect(status().isCreated());
        appeler(awa, post(API + "/mon-memoire/accord"), Map.of("diffusion", "CONFIDENTIEL")).andExpect(status().isOk());
        appeler(scolarite, post(API + "/memoires/" + memoire + "/transmission"), null).andExpect(status().isOk());

        assertThat(lire(bibliothecaire, get("/api/espace-eleve/notifications")).at("/content/0/titre").asText()).isEqualTo("Mémoire à cataloguer");
        String id = creer(bibliothecaire, "/bibliotheque/memoires/" + memoire, Map.of("cote", "M 1")).at("/ouvrage/id").asText();
        assertThat(lire(bibliothecaire, get(BIB + "/ouvrages/" + id)).at("/ouvrage/titre").asText()).isEqualTo("Stocks des pharmacies");
    }

    @Test
    void laDirectionCreeSonCompte() throws Exception {
        String nouveau = "nouveau." + compte;
        Map<String, Object> dto = Map.of("nom", "Koné", "prenom", "Awa", "login", nouveau, "email", nouveau + "@exemple.test", "role", "BIBLIOTHECAIRE");
        try {
            appeler(scolarite, post("/api/utilisateurs"), dto).andExpect(status().isForbidden());
            appeler(direction, post("/api/utilisateurs"), dto).andExpect(status().isCreated());
            assertThat(jdbc.queryForObject("SELECT role FROM utilisateur WHERE login = ? AND etablissement_id = ?", String.class, nouveau, UNIVERSITE)).isEqualTo("BIBLIOTHECAIRE");
        } finally {
            jdbc.update("DELETE FROM utilisateur WHERE login = ?", nouveau);
        }
    }

    private static Map<String, Object> ouvrage() {
        return Map.of("genre", "LIVRE", "titre", "Algorithmique", "auteurs", "T. Cormen", "cote", "004 COR", "diffusion", "LIBRE", "surPlace", false);
    }
}
