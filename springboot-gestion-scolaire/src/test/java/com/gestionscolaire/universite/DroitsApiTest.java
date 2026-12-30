package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.universite.model.Droit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.server.PathContainer;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.web.access.WebInvocationPrivilegeEvaluator;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.util.pattern.PathPatternParser;

import java.net.URI;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Rôles composés, droits temporaires et effet immédiat (EF-SEC-05). */
@Tag("universite")
class DroitsApiTest extends UniversiteTestBase {

    private static final String DROITS = API + "/securite/droits";

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping adresses;
    @Autowired
    private WebInvocationPrivilegeEvaluator regles;

    @BeforeEach
    @AfterEach
    void sansReglage() {
        jdbc.update("DELETE FROM univ_droit_temporaire");
        jdbc.update("DELETE FROM univ_role_compte");
        jdbc.update("DELETE FROM univ_role");
    }

    /** Régler un rôle sans rien changer ne doit rien changer : le catalogue dit la même chose que SecurityConfig. */
    @Test
    void lesDroitsParDefautSontCeuxDeSecurityConfig() {
        List<String> ecarts = new ArrayList<>();
        Set<Droit> utilises = EnumSet.noneOf(Droit.class);
        for (var info : adresses.getHandlerMethods().keySet()) {
            for (String motif : info.getPatternValues()) {
                for (RequestMethod methode : info.getMethodsCondition().getMethods()) {
                    String chemin = motif.replaceAll("\\{[^}]+}", UUID.randomUUID().toString());
                    Optional<Droit> droit = droitDe(methode.name(), chemin);
                    droit.ifPresent(utilises::add);
                    if (droit.isEmpty()) {
                        continue;
                    }
                    for (Role role : Droit.BASES) {
                        boolean ouvert = regles.isAllowed(null, chemin, methode.name(), compteDe(role));
                        if (ouvert != droit.get().getDefauts().contains(role)) {
                            ecarts.add(role + " " + methode + " " + motif + " : " + droit.get());
                        }
                    }
                    if (!regles.isAllowed(null, chemin, methode.name(), compteDe(Role.ADMINISTRATEUR))) {
                        ecarts.add("La direction n'a pas " + methode + " " + motif);
                    }
                }
            }
        }
        assertThat(ecarts).isEmpty();
        assertThat(utilises).as("chaque droit ouvre au moins une adresse").containsExactlyInAnyOrder(Droit.values());
        assertThat(Stream.of("/securite", "/securite/droits", "/securite/droits/roles", "/securite/reglage", "/mes-droits").filter(a -> droitDe("GET", API + a).isPresent()
                || droitDe("POST", API + a).isPresent() || droitDe("PUT", API + a).isPresent())).isEmpty();
    }

    @Test
    void unRoleComposeSAppliqueALaRequeteSuivante() throws Exception {
        appeler(scolarite, get(API + "/campagnes?annee=" + UUID.randomUUID()), null).andExpect(status().is(org.hamcrest.Matchers.not(403)));
        JsonNode vue = enregistrer(null, "Caissier", Droit.PAIEMENTS_ENCAISSER);
        JsonNode caissier = vue.at("/roles/2");
        assertThat(caissier.get("nom").asText()).isEqualTo("Caissier");
        assertThat(textes(caissier.get("droits"))).containsExactlyInAnyOrder("PAIEMENTS_ENCAISSER", "INSCRIPTIONS_VOIR", "FINANCES_VOIR");
        attribuer("scol.univc", caissier.get("id").asText()).andExpect(status().isOk()).andExpect(jsonPath("$.roles[2].comptes").value(1));

        // Le jeton n'a pas changé.
        appeler(scolarite, get(API + "/mes-droits"), null).andExpect(jsonPath("$.length()").value(3));
        appeler(scolarite, get(API + "/finances/caisse"), null).andExpect(status().is(org.hamcrest.Matchers.not(403)));
        appeler(scolarite, get(API + "/campagnes?annee=" + UUID.randomUUID()), null).andExpect(status().isForbidden());
        appeler(scolarite, get(URI.create(API + "/%63ampagnes?annee=" + UUID.randomUUID())), null).andExpect(status().isForbidden());
        appeler(scolarite, post(API + "/unites"), Map.of()).andExpect(status().isForbidden());
        appeler(scolarite, get("/api/depenses"), null).andExpect(status().isForbidden());
        appeler(scolarite, get(API + "/annees"), null).andExpect(status().isOk());

        // Un droit que la scolarité n'a jamais par défaut.
        enregistrer(caissier.get("id").asText(), "Caissier", Droit.PAIEMENTS_ENCAISSER, Droit.MAQUETTES_VALIDER);
        appeler(scolarite, post(API + "/maquettes/" + UUID.randomUUID() + "/valider"), null).andExpect(status().isNotFound());

        appeler(direction, delete(DROITS + "/roles/" + caissier.get("id").asText()), null).andExpect(status().isConflict());
        attribuer("scol.univc", null).andExpect(status().isOk());
        appeler(direction, delete(DROITS + "/roles/" + caissier.get("id").asText()), null).andExpect(status().isOk());
        appeler(scolarite, get(API + "/campagnes?annee=" + UUID.randomUUID()), null).andExpect(status().is(org.hamcrest.Matchers.not(403)));
        assertThat(jdbc.queryForObject("SELECT nouvelle_valeur FROM journal_audit WHERE action = 'MODIFICATION_ROLE' AND etablissement_id = ? ORDER BY date_action DESC LIMIT 1", String.class, UNIVERSITE))
                .isEqualTo("Caissier. Ajouté : Valider, renvoyer et archiver les maquettes");
    }

    @Test
    void unCompteSeCreeAvecUnRoleCompose() throws Exception {
        String caissier = enregistrer(null, "Caissier", Droit.PAIEMENTS_ENCAISSER).at("/roles/2/id").asText();
        appeler(direction, get("/api/utilisateurs/roles-crees"), null).andExpect(jsonPath("$[0].nom").value("Caissier")).andExpect(jsonPath("$.length()").value(1));
        String login = "caisse." + UUID.randomUUID().toString().substring(0, 8);
        Map<String, Object> compte = new HashMap<>(Map.of("nom", "Touré", "prenom", "Awa", "login", login, "email", login + "@exemple.ml", "role", "RESPONSABLE_PEDAGOGIQUE", "roleCreeId", caissier));
        appeler(direction, post("/api/utilisateurs"), compte).andExpect(status().isConflict());
        compte.put("role", "SECRETARIAT");
        String id = objectMapper.readTree(appeler(direction, post("/api/utilisateurs"), compte).andExpect(status().isCreated()).andExpect(jsonPath("$.nomRole").value("Caissier"))
                .andReturn().getResponse().getContentAsByteArray()).get("id").asText();
        appeler(direction, get(DROITS), null).andExpect(jsonPath("$.roles[2].comptes").value(1));
        appeler(direction, delete(DROITS + "/roles/" + caissier), null).andExpect(status().isConflict());
        compte.put("roleCreeId", null);
        appeler(direction, put("/api/utilisateurs/" + id), compte).andExpect(status().isOk()).andExpect(jsonPath("$.roleCreeId").isEmpty());
        appeler(direction, delete(DROITS + "/roles/" + caissier), null).andExpect(status().isOk());
    }

    @Test
    void unRoleDeBaseSeRegleEtRevientAuxDefauts() throws Exception {
        List<Droit> sansBibliotheque = Droit.parDefaut(Role.SECRETARIAT).stream().filter(d -> d != Droit.BIBLIOTHEQUE_GERER).toList();
        JsonNode vue = enregistrer(null, null, sansBibliotheque.toArray(Droit[]::new));
        appeler(scolarite, get(API + "/bibliotheque/prets"), null).andExpect(status().isForbidden());
        appeler(scolarite, get(API + "/bibliotheque/catalogue"), null).andExpect(status().isOk());
        appeler(responsable, get(API + "/annees"), null).andExpect(status().isOk());
        appeler(direction, delete(DROITS + "/roles/" + vue.at("/roles/0/id").asText()), null).andExpect(status().isOk()).andExpect(jsonPath("$.roles[0].id").isEmpty());
        appeler(scolarite, get(API + "/bibliotheque/prets"), null).andExpect(status().isOk());
    }

    @Test
    void unDroitTemporaireSEteintSeul() throws Exception {
        String valider = API + "/maquettes/" + UUID.randomUUID() + "/valider";
        appeler(responsable, post(valider), null).andExpect(status().isForbidden());
        temporaire("resp.univc", Droit.MAQUETTES_VALIDER, LocalDate.now().minusDays(1)).andExpect(status().isConflict());
        temporaire("resp.univc", Droit.MAQUETTES_VALIDER, LocalDate.now().plusYears(2)).andExpect(status().isConflict());
        temporaire("resp.univc", Droit.MAQUETTES_GERER, LocalDate.now()).andExpect(status().isConflict());
        temporaire("admin.univc", Droit.MAQUETTES_GERER, LocalDate.now()).andExpect(status().isConflict());
        temporaire("resp.univc", Droit.MAQUETTES_VALIDER, LocalDate.now()).andExpect(status().isOk()).andExpect(jsonPath("$.temporaires[0].enCours").value(true));
        appeler(responsable, post(valider), null).andExpect(status().isNotFound());
        // Ses droits habituels restent.
        appeler(responsable, get(API + "/mes-droits"), null).andExpect(jsonPath("$.length()").value(Droit.parDefaut(Role.RESPONSABLE_PEDAGOGIQUE).size() + 1));

        jdbc.update("UPDATE univ_droit_temporaire SET jusqu_au = CURRENT_DATE - 1");
        appeler(responsable, post(valider), null).andExpect(status().isForbidden());
        JsonNode expire = lire(direction, get(DROITS)).at("/temporaires/0");
        assertThat(expire.get("enCours").asBoolean()).isFalse();
        appeler(direction, delete(DROITS + "/temporaires/" + expire.get("id").asText()), null).andExpect(status().isOk()).andExpect(jsonPath("$.temporaires").isEmpty());
    }

    @Test
    void seuleLaDirectionRegleEtUneEcoleNEstPasConcernee() throws Exception {
        for (String jeton : List.of(scolarite, responsable)) {
            appeler(jeton, get(DROITS), null).andExpect(status().isForbidden());
            appeler(jeton, post(DROITS + "/roles"), saisie(null, "SECRETARIAT", "X")).andExpect(status().isForbidden());
        }
        appeler(direction, post(DROITS + "/roles"), saisie(null, "ENSEIGNANT", "X")).andExpect(status().isConflict());
        appeler(direction, post(DROITS + "/roles"), saisie(null, "SECRETARIAT", "scolarité")).andExpect(status().isConflict());
        String pedagogie = lire(direction, post(DROITS + "/roles").contentType("application/json")
                .content(objectMapper.writeValueAsString(saisie(null, "RESPONSABLE_PEDAGOGIQUE", "Doyen")))).at("/roles/2/id").asText();
        attribuer("scol.univc", pedagogie).andExpect(status().isConflict());
        appeler(direction, get(API + "/mes-droits"), null).andExpect(jsonPath("$.length()").value(Droit.values().length));
        appeler(jetonDe("admin.lyceeb"), get(DROITS), null).andExpect(status().isNotFound());
    }

    // --- Aides ---

    private JsonNode enregistrer(String id, String nom, Droit... droits) throws Exception {
        return objectMapper.readTree(appeler(direction, post(DROITS + "/roles"), saisie(id, "SECRETARIAT", nom, droits)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());
    }

    private static Map<String, Object> saisie(String id, String base, String nom, Droit... droits) {
        Map<String, Object> dto = new HashMap<>();
        dto.put("id", id);
        dto.put("base", base);
        dto.put("nom", nom);
        dto.put("droits", List.of(droits));
        return dto;
    }

    private org.springframework.test.web.servlet.ResultActions attribuer(String login, String role) throws Exception {
        Map<String, Object> dto = new HashMap<>();
        dto.put("roleId", role);
        return appeler(direction, put(DROITS + "/comptes/" + compte(login)), dto);
    }

    private org.springframework.test.web.servlet.ResultActions temporaire(String login, Droit droit, LocalDate jusquAu) throws Exception {
        return appeler(direction, post(DROITS + "/temporaires"), Map.of("utilisateurId", compte(login), "droit", droit, "jusquAu", jusquAu.toString(), "motif", "Intérim"));
    }

    private UUID compte(String login) {
        return jdbc.queryForObject("SELECT id FROM utilisateur WHERE login = ?", UUID.class, login);
    }

    private static Authentication compteDe(Role role) {
        return new UsernamePasswordAuthenticationToken("personne", null, AuthorityUtils.createAuthorityList("ROLE_" + role));
    }

    private static Optional<Droit> droitDe(String methode, String chemin) {
        for (Droit droit : Droit.values()) {
            for (String adresse : droit.getAdresses()) {
                String[] parties = adresse.split(" ", 2);
                if (List.of(parties[0].split("\\|")).contains(methode) && PathPatternParser.defaultInstance.parse(parties[1]).matches(PathContainer.parsePath(chemin))) {
                    return Optional.of(droit);
                }
            }
        }
        return Optional.empty();
    }

    private static List<String> textes(JsonNode liste) {
        List<String> textes = new ArrayList<>();
        liste.forEach(t -> textes.add(t.asText()));
        return textes;
    }
}
