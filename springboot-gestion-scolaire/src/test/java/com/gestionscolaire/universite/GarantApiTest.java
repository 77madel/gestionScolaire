package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import com.gestionscolaire.gateway.EmailGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Le garant ne voit que l'étudiant auquel il est relié, et ce que celui-ci accepte de montrer (EF-POR-03). */
@Tag("universite")
class GarantApiTest extends PlanningTestBase {

    private static final String GARANT = API + "/garant/etudiants";
    private static final List<String> PARTS = List.of("resultats", "paiements", "absences");

    @MockBean
    private EmailGateway emailGateway;
    @Autowired
    private RequestMappingHandlerMapping requestMappingHandlerMapping;
    private UUID inscriptionIssa;

    @BeforeEach
    void preparer2() throws Exception {
        inscriptionIssa = etudiant("P-0002", "Kone", "Issa", null);
        jdbc.update("DELETE FROM notification_interne WHERE etablissement_id = ?", UNIVERSITE);
    }

    @Test
    void lEtudiantMajeurDecideDeCeQueSonGarantVoit() throws Exception {
        String lien = garant("pere.awa", inscriptionAwa, false, false, false).toString();
        String autre = garant("pere.issa", inscriptionIssa, true, true, true).toString();
        String pere = jetonDe("pere.awa");
        String awa = jetonDe("awa.planning");
        JsonNode suivis = lire(pere, get(GARANT));
        assertThat(suivis).hasSize(1);
        assertThat(suivis.at("/0/matricule").asText()).isEqualTo("P-0001");
        assertThat(suivis.at("/0/formation").asText()).isEqualTo("Licence LINFO");
        for (String part : PARTS) {
            assertThat(suivis.at("/0/visible/" + part).asBoolean()).isFalse();
            appeler(pere, get(GARANT + "/" + lien + "/" + part), null).andExpect(status().isConflict());
            appeler(pere, get(GARANT + "/" + autre + "/" + part), null).andExpect(status().isNotFound());
        }

        assertThat(lire(awa, get(API + "/mes-garants")).at("/0/garant").asText()).isEqualTo("Sekou Diallo");
        appeler(awa, put(API + "/mes-garants/" + autre), accord(false, false, false)).andExpect(status().isNotFound());
        appeler(awa, put(API + "/mes-garants/" + lien), accord(false, true, false)).andExpect(status().isOk());
        assertThat(lire(pere, get(GARANT + "/" + lien + "/paiements")).at("/0/compte/reste").asLong()).isEqualTo(50000);
        appeler(pere, get(GARANT + "/" + lien + "/resultats"), null).andExpect(status().isConflict());
        // Un reçu se demande avec l'inscription de l'étudiant suivi, pas celle d'un autre.
        appeler(pere, get(GARANT + "/" + lien + "/paiements/" + inscriptionIssa + "/" + UUID.randomUUID() + "/recu"), null).andExpect(status().isNotFound());

        // L'accord se retire à tout moment.
        appeler(awa, put(API + "/mes-garants/" + lien), accord(false, false, false)).andExpect(status().isOk());
        appeler(pere, get(GARANT + "/" + lien + "/paiements"), null).andExpect(status().isConflict());
    }

    @Test
    void avantLaMajoriteLeGarantVoitToutSaufLesJustificatifs() throws Exception {
        jdbc.update("UPDATE eleve SET date_naissance = ? WHERE matricule = 'P-0001'", JOUR.minusYears(18).plusDays(1));
        String lien = garant("pere.awa", inscriptionAwa, false, false, false).toString();
        String pere = jetonDe("pere.awa");
        for (String part : PARTS) {
            lire(pere, get(GARANT + "/" + lien + "/" + part));
        }
        jdbc.update("INSERT INTO univ_justificatif (id, etablissement_id, eleve_id, debut, fin, motif, statut, depose_le) SELECT gen_random_uuid(), ?, eleve_id, ?, ?, 'Hospitalisation', 'DEPOSE', now() FROM univ_inscription WHERE id = ?",
                UNIVERSITE, JOUR, JOUR, inscriptionAwa);
        assertThat(lire(pere, get(GARANT + "/" + lien + "/absences")).toString()).doesNotContain("Hospitalisation");
        appeler(jetonDe("awa.planning"), put(API + "/mes-garants/" + lien), accord(false, false, false)).andExpect(status().isConflict());
        appeler(scolarite, put(API + "/garants/" + lien + "/accord"), accord(false, false, false)).andExpect(status().isConflict());

        // Le jour de ses 18 ans, son accord devient nécessaire ; chaque université choisit l'âge.
        jdbc.update("UPDATE eleve SET date_naissance = ? WHERE matricule = 'P-0001'", JOUR.minusYears(18));
        appeler(pere, get(GARANT + "/" + lien + "/resultats"), null).andExpect(status().isConflict());
        appeler(scolarite, put(API + "/reglage-garants"), Map.of("majorite", 21)).andExpect(status().isForbidden());
        appeler(direction, put(API + "/reglage-garants"), Map.of("majorite", 30)).andExpect(status().isBadRequest());
        appeler(direction, put(API + "/reglage-garants"), Map.of("majorite", 21)).andExpect(status().isOk());
        lire(pere, get(GARANT + "/" + lien + "/resultats"));
    }

    @Test
    void laScolariteTientLesComptesGarants() throws Exception {
        contactGarant(inscriptionAwa);
        JsonNode trouve = lire(scolarite, get(API + "/garants/etudiant").param("matricule", "P-0001"));
        assertThat(trouve.get("garantNom").asText()).isEqualTo("Sékou Diallo");
        assertThat(trouve.get("majeurLe").isNull()).isTrue();

        appeler(scolarite, post(API + "/garants"), saisie("P-0001", "Sékou", "")).andExpect(status().isBadRequest());
        String premier = creer(scolarite, "/garants", saisie("P-0001", "Sékou", "sekou@test.ml")).get("id").asText();
        verify(emailGateway).envoyer(eq("sekou@test.ml"), eq("Activez votre compte"), any());
        assertThat(notifications(compteAwa)).isEqualTo(1);
        // Le même parent pour un autre étudiant : un seul compte.
        appeler(scolarite, post(API + "/garants"), saisie("P-0001", "Sekou", "sekou@test.ml")).andExpect(status().isConflict());
        appeler(scolarite, post(API + "/garants"), saisie("P-0002", "Moussa", "sekou@test.ml")).andExpect(status().isConflict());
        String second = creer(scolarite, "/garants", saisie("P-0002", "Sekou", "sekou@test.ml")).get("id").asText();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM utilisateur WHERE role = 'PARENT' AND etablissement_id = ?", Integer.class, UNIVERSITE)).isEqualTo(1);
        JsonNode liste = lire(scolarite, get(API + "/garants"));
        assertThat(liste).hasSize(2);
        assertThat(liste.at("/0/active").asBoolean()).isFalse();
        assertThat(liste.at("/0/accordPar").asText()).isNotBlank();

        appeler(scolarite, post(API + "/garants/" + premier + "/activation"), null).andExpect(status().isNoContent());
        verify(emailGateway, times(2)).envoyer(eq("sekou@test.ml"), eq("Activez votre compte"), any());
        appeler(scolarite, put(API + "/garants/" + premier + "/accord"), accord(true, false, false)).andExpect(status().isOk());
        assertThat(notifications(compteAwa)).isEqualTo(2);

        appeler(scolarite, delete(API + "/garants/" + premier), null).andExpect(status().isNoContent());
        assertThat(compteActif()).isTrue();
        appeler(scolarite, delete(API + "/garants/" + second), null).andExpect(status().isNoContent());
        assertThat(compteActif()).isFalse();
        creer(scolarite, "/garants", saisie("P-0002", "Sekou", "sekou@test.ml"));
        assertThat(compteActif()).isTrue();
        // L'adresse d'un compte du personnel ne devient pas celle d'un garant.
        jdbc.update("UPDATE utilisateur SET email = 'keita@test.ml' WHERE id = ?", compteKeita);
        appeler(scolarite, post(API + "/garants"), saisie("P-0001", "Sekou", "keita@test.ml")).andExpect(status().isConflict());
        appeler(responsable, get(API + "/garants"), null).andExpect(status().isForbidden());
    }

    /** Aucune adresse du socle ou de l'université, même ajoutée plus tard, ne s'ouvre à un garant en dehors de son espace. */
    @Test
    void ilNAtteintRienDAutre() throws Exception {
        garant("pere.awa", inscriptionAwa, true, true, true);
        String pere = jetonDe("pere.awa");
        int fermees = 0;
        for (var mapping : requestMappingHandlerMapping.getHandlerMethods().keySet()) {
            for (String chemin : mapping.getPatternValues()) {
                String adresse = chemin.replaceAll("\\{[^}]+}", UUID.randomUUID().toString()).replace("/**", "");
                boolean lecture = mapping.getMethodsCondition().getMethods().stream().anyMatch(m -> m.name().equals("GET"));
                if (!lecture || !adresse.startsWith("/api/") || adresse.startsWith(GARANT) || adresse.startsWith("/api/auth") || adresse.startsWith("/api/public") || adresse.startsWith("/api/mon-compte")
                        || adresse.startsWith("/api/espace-eleve/notifications") || adresse.equals("/api/etablissement/profil")) {
                    continue;
                }
                assertThat(appeler(pere, get(adresse), null).andReturn().getResponse().getStatus()).as(adresse).isEqualTo(403);
                fermees++;
            }
        }
        assertThat(fermees).isGreaterThan(150);
        appeler(pere, post("/api/absences"), Map.of()).andExpect(status().isForbidden());
        for (String jeton : List.of(direction, scolarite, jetonDe("awa.planning"), jetonDe("keita.planning"))) {
            appeler(jeton, get(GARANT), null).andExpect(status().isForbidden());
        }
    }

    @Test
    void laRelanceVaAussiAuGarantAutorise() throws Exception {
        garant("pere.awa", inscriptionAwa, false, true, false);
        garant("mere.awa", inscriptionAwa, true, false, true);
        appeler(direction, put(API + "/finances/tranches").param("annee", annee.toString()), Map.of("tranches", List.of(Map.of("echeance", JOUR.minusDays(5).toString(), "part", 100)))).andExpect(status().isOk());
        appeler(scolarite, post(API + "/finances/relances"), Map.of("inscriptionIds", List.of(inscriptionAwa))).andExpect(status().isOk());
        assertThat(jdbc.queryForList("SELECT adresse FROM univ_message WHERE type = 'GARANT'", String.class)).containsExactly("pere.awa@test.ml");
        assertThat(jdbc.queryForObject("SELECT contenu FROM univ_message WHERE type = 'GARANT'", String.class)).startsWith("Bonjour Sekou Diallo").contains("50 000 FCFA").contains("Awa Diallo");
    }

    private static Map<String, Object> accord(boolean resultats, boolean paiements, boolean absences) {
        return Map.of("resultats", resultats, "paiements", paiements, "absences", absences);
    }

    private static Map<String, Object> saisie(String matricule, String prenom, String email) {
        return Map.of("matricule", matricule, "nom", "Diallo", "prenom", prenom, "lien", "PERE", "telephone", "70 11 22 33", "email", email, "accord", accord(false, true, false));
    }

    private void contactGarant(UUID inscription) {
        jdbc.update("INSERT INTO univ_coordonnees (eleve_id, etablissement_id, telephone, garant_nom, garant_lien, garant_telephone, mise_a_jour_le) "
                + "SELECT eleve_id, ?, '70112233', 'Sékou Diallo', 'PERE', '70998877', now() FROM univ_inscription WHERE id = ?", UNIVERSITE, inscription);
    }

    private boolean compteActif() {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT statut_actif FROM utilisateur WHERE role = 'PARENT' AND etablissement_id = ?", Boolean.class, UNIVERSITE));
    }
}
