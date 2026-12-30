package com.gestionscolaire.acces;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.dto.LoginRequestDto;
import com.gestionscolaire.gateway.EmailGateway;
import com.gestionscolaire.gateway.SmsGateway;
import com.gestionscolaire.support.BaseIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** Comptes et droits d'une école (cahier V2, § 3 et SEC-01 à 13), de bout en bout. */
@Sql(scripts = {"/donnees/etablissement-b.sql", "/donnees/ecole-c.sql"}, executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
@TestPropertySource(properties = "spring.jpa.open-in-view=false")
class DroitsEcoleTest extends BaseIntegrationTest {

    private static final String C = "ec0c0000-0000-0000-0000-0000000";
    private static final String ECOLE = C + "0e7ab", ANNEE = C + "a0001", CLASSE = C + "c0001";
    private static final String DEPENSES = "/api/depenses?anneeScolaireId=" + ANNEE, JOURS = "?debut=2026-01-01&fin=2026-12-31";
    private static final String DIRECTION = "direction.c", ADJOINT = "adjoint.c", SECRETAIRE = "secretaire.c", MAITRE = "maitre.c", SURVEILLANTE = "surveillante.c", ECONOME = "econome.c";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ComptesTermines comptesTermines;
    @Autowired @Qualifier("requestMappingHandlerMapping") private RequestMappingHandlerMapping adresses;
    @MockitoBean private EmailGateway emailGateway;
    @MockitoBean private SmsGateway smsGateway;
    private final Map<String, String> jetons = new ConcurrentHashMap<>();

    @BeforeEach
    void preparer() {
        for (String table : List.of("ecole_role_cree_compte", "ecole_role", "ecole_droits_role", "ecole_role_compte", "ecole_droit_compte", "univ_reglage_securite")) {
            jdbc.update("DELETE FROM " + table + " WHERE etablissement_id = ?::uuid", ECOLE);
        }
        jdbc.update("DELETE FROM code_connexion");
        when(emailGateway.envoyer(any(), any(), any())).thenReturn(true);
        when(smsGateway.envoyer(any(), any())).thenReturn(true);
        when(smsGateway.estConfiguree()).thenReturn(true);
    }

    // --- Catalogue ---

    /** Une adresse nouvelle doit dire qui l'ouvre : sinon elle serait fermée au personnel sans que personne le voie. */
    @Test
    void chaqueAdresseDUneEcoleEstClassee() {
        List<String> oubliees = new ArrayList<>();
        adresses.getHandlerMethods().keySet().forEach(info -> info.getMethodsCondition().getMethods().forEach(methode -> info.getPatternValues().stream()
                .filter(a -> a.startsWith("/api/") && !a.startsWith("/api/universite/")).filter(a -> DroitsEcole.pour(methode.name(), a.replaceAll("\\{[^}]*}", "x")).isEmpty())
                .forEach(a -> oubliees.add(methode + " " + a))));
        assertThat(oubliees).isEmpty();
    }

    // --- Rôles ---

    @Test
    void leSecretariatATroisTachesEtRienDAutre() throws Exception {
        String eleve = eleve();
        appel(200, HttpMethod.GET, "/api/eleves", SECRETAIRE, null);
        appel(200, HttpMethod.GET, "/api/paiements-scolarite/situation?eleveId=" + eleve + "&anneeScolaireId=" + ANNEE, SECRETAIRE, null);
        appel(200, HttpMethod.GET, "/api/ma-journee", SECRETAIRE, null);
        for (String fermee : List.of("/api/paiements-scolarite/statistiques?anneeScolaireId=" + ANNEE, "/api/paiements-scolarite/comptes?anneeScolaireId=" + ANNEE, DEPENSES,
                "/api/absences/eleve/" + eleve + JOURS, "/api/incidents-discipline/eleve/" + eleve, "/api/notes/eleve/" + eleve, "/api/pilotage/tableau", "/api/cartes-eleves/eleve/" + eleve + "/historique",
                "/api/droits", "/api/securite", "/api/utilisateurs", "/api/eleves/" + eleve + "/sante", "/api/eleves/supprimes")) {
            appel(403, HttpMethod.GET, fermee, SECRETAIRE, null);
        }
        appel(403, HttpMethod.DELETE, "/api/eleves/" + eleve, SECRETAIRE, null);
        // Le refus se lit dans le journal de l'école.
        assertThat(texte(200, HttpMethod.GET, "/api/securite/journal?du=" + LocalDate.now() + "&au=" + LocalDate.now() + "&action=ACCES_REFUSE", DIRECTION, null)).contains(SECRETAIRE, "/api/depenses");
    }

    @Test
    void laSurveillanceEtLEconomeOntChacunLeurTravail() throws Exception {
        String eleve = eleve();
        appel(200, HttpMethod.GET, "/api/absences/eleve/" + eleve + JOURS, SURVEILLANTE, null);
        appel(200, HttpMethod.GET, "/api/incidents-discipline/eleve/" + eleve, SURVEILLANTE, null);
        appel(200, HttpMethod.GET, "/api/pilotage/tableau", SURVEILLANTE, null);
        appel(200, HttpMethod.GET, "/api/tuteurs/eleve/" + eleve, SURVEILLANTE, null);
        appel(403, HttpMethod.GET, "/api/paiements-scolarite/situation?eleveId=" + eleve + "&anneeScolaireId=" + ANNEE, SURVEILLANTE, null);
        appel(403, HttpMethod.PUT, "/api/eleves/" + eleve, SURVEILLANTE, Map.of());

        appel(200, HttpMethod.GET, DEPENSES, ECONOME, null);
        appel(200, HttpMethod.GET, "/api/paiements-scolarite/statistiques?anneeScolaireId=" + ANNEE, ECONOME, null);
        appel(200, HttpMethod.GET, "/api/paiements-scolarite/situation?eleveId=" + eleve + "&anneeScolaireId=" + ANNEE, ECONOME, null);
        appel(403, HttpMethod.GET, "/api/absences/eleve/" + eleve + JOURS, ECONOME, null);
        appel(403, HttpMethod.GET, "/api/tuteurs/eleve/" + eleve, ECONOME, null);
        appel(403, HttpMethod.GET, "/api/notes/eleve/" + eleve, ECONOME, null);
    }

    @Test
    void lEconomeEtLEnseignantNeVoientQueLIdentite() throws Exception {
        String eleve = eleve();
        jdbc.update("UPDATE eleve SET adresse = 'Hamdallaye', nom_pere = 'Modibo' WHERE id = ?::uuid", eleve);
        assertThat(corps(200, HttpMethod.GET, "/api/eleves/" + eleve, SECRETAIRE, null).get("adresse").asText()).isEqualTo("Hamdallaye");
        for (String login : List.of(ECONOME, MAITRE)) {
            JsonNode vu = corps(200, HttpMethod.GET, "/api/eleves/" + eleve, login, null);
            assertThat(vu.get("nom").asText()).isEqualTo("Camara");
            assertThat(List.of("adresse", "nomPere", "dateNaissance", "lieuNaissance", "nina")).allMatch(champ -> vu.get(champ).isNull());
        }
        assertThat(texte(200, HttpMethod.GET, "/api/eleves?size=500", ECONOME, null)).doesNotContain("Hamdallaye");
        appel(403, HttpMethod.GET, "/api/tuteurs/eleve/" + eleve, MAITRE, null);
        appel(403, HttpMethod.GET, "/api/paiements-scolarite/situation?eleveId=" + eleve + "&anneeScolaireId=" + ANNEE, MAITRE, null);
    }

    @Test
    void laDirectionChangeLesDroitsDUnRole() throws Exception {
        appel(403, HttpMethod.GET, DEPENSES, SECRETAIRE, null);
        appel(403, HttpMethod.PUT, "/api/droits/roles/SECRETARIAT", SECRETAIRE, Map.of("droits", List.of("DEPENSES")));
        appel(409, HttpMethod.PUT, "/api/droits/roles/ADMINISTRATEUR", DIRECTION, Map.of("droits", List.of()));
        JsonNode vue = corps(200, HttpMethod.PUT, "/api/droits/roles/SECRETARIAT", DIRECTION, Map.of("droits", List.of("DEPENSES", "INSCRIRE")));
        // « Inscrire » demande de voir la liste et le dossier : ils viennent avec.
        assertThat(role(vue, "SECRETARIAT").get("droits").toString()).contains("DEPENSES", "INSCRIRE", "ELEVES_DOSSIER", "ELEVES_LISTE").doesNotContain("PAIEMENTS_ENCAISSER");
        appel(200, HttpMethod.GET, DEPENSES, SECRETAIRE, null);
        appel(403, HttpMethod.GET, "/api/tarifs-scolarite?anneeScolaireId=" + ANNEE, SECRETAIRE, null);
        vue = corps(200, HttpMethod.DELETE, "/api/droits/roles/SECRETARIAT", DIRECTION, null);
        assertThat(role(vue, "SECRETARIAT").get("modifie").asBoolean()).isFalse();
        appel(403, HttpMethod.GET, DEPENSES, SECRETAIRE, null);
    }

    // --- Personnes ---

    @Test
    void unDroitSOuvreEtSeFermePourUneSeulePersonne() throws Exception {
        String secretaire = id(SECRETAIRE), adresse = "/api/droits/personnes/" + secretaire;
        appel(409, HttpMethod.POST, adresse, DIRECTION, exception("DEPENSES", true, LocalDate.now().minusDays(1)));
        appel(400, HttpMethod.POST, adresse, DIRECTION, Map.of("droit", "DEPENSES", "ouvert", true, "motif", " "));
        appel(200, HttpMethod.POST, adresse, DIRECTION, exception("DEPENSES", true, LocalDate.now()));
        assertThat(texte(200, HttpMethod.GET, "/api/droits/moi", SECRETAIRE, null)).contains("DEPENSES");
        appel(200, HttpMethod.GET, DEPENSES, SECRETAIRE, null);
        // Le lendemain du dernier jour, le droit s'arrête tout seul.
        jdbc.update("UPDATE ecole_droit_compte SET jusqu_au = CURRENT_DATE - 1 WHERE utilisateur_id = ?::uuid", secretaire);
        appel(403, HttpMethod.GET, DEPENSES, SECRETAIRE, null);
        appel(200, HttpMethod.DELETE, adresse + "/DEPENSES", DIRECTION, null);

        // Fermer « voir le dossier » ferme aussi « inscrire », qui ne sert à rien sans lui.
        appel(200, HttpMethod.POST, adresse, DIRECTION, exception("ELEVES_DOSSIER", false, null));
        assertThat(texte(200, HttpMethod.GET, "/api/droits/moi", SECRETAIRE, null)).doesNotContain("INSCRIRE", "ELEVES_DOSSIER").contains("PAIEMENTS_ENCAISSER");
        appel(403, HttpMethod.POST, "/api/eleves", SECRETAIRE, Map.of());
        appel(200, HttpMethod.GET, "/api/eleves", SECRETAIRE, null);
        appel(409, HttpMethod.POST, "/api/droits/personnes/" + id(ADJOINT), DIRECTION, exception("DEPENSES", true, null));
    }

    @Test
    void unePersonnePeutAvoirPlusieursRoles() throws Exception {
        String eleve = eleve(), maitre = id(MAITRE);
        long tous = corps(200, HttpMethod.GET, "/api/eleves", DIRECTION, null).get("totalElements").asLong();
        appel(403, HttpMethod.GET, "/api/tuteurs/eleve/" + eleve, MAITRE, null);
        appel(409, HttpMethod.PUT, "/api/droits/personnes/" + maitre + "/roles", DIRECTION, Map.of("roles", List.of("ADMINISTRATEUR")));
        appel(200, HttpMethod.PUT, "/api/droits/personnes/" + maitre + "/roles", DIRECTION, Map.of("roles", List.of("SURVEILLANCE")));
        appel(200, HttpMethod.GET, "/api/tuteurs/eleve/" + eleve, MAITRE, null);
        appel(200, HttpMethod.GET, "/api/absences/eleve/" + eleve + JOURS, MAITRE, null);
        assertThat(corps(200, HttpMethod.GET, "/api/eleves", MAITRE, null).get("totalElements").asLong()).isEqualTo(tous);
        appel(403, HttpMethod.GET, DEPENSES, MAITRE, null);
        appel(200, HttpMethod.PUT, "/api/droits/personnes/" + maitre + "/roles", DIRECTION, Map.of("roles", List.of()));
        appel(403, HttpMethod.GET, "/api/tuteurs/eleve/" + eleve, MAITRE, null);
    }

    // --- Rôles créés par la direction ---

    @Test
    void laDirectionCreeUnRoleEtLeDonneALaCreationDUnCompte() throws Exception {
        appel(403, HttpMethod.POST, "/api/droits/roles-crees", SECRETAIRE, roleCree("Caissier", "DEPENSES"));
        appel(400, HttpMethod.POST, "/api/droits/roles-crees", DIRECTION, roleCree(" ", "DEPENSES"));
        for (String pris : List.of("économe", "Direction")) {
            appel(409, HttpMethod.POST, "/api/droits/roles-crees", DIRECTION, roleCree(pris, "DEPENSES"));
        }
        JsonNode caissier = roleCree(corps(200, HttpMethod.POST, "/api/droits/roles-crees", DIRECTION, roleCree(" Caissier ", "PAIEMENTS_ENCAISSER")), "Caissier");
        // Encaisser demande de voir la liste des élèves : elle vient avec.
        assertThat(caissier.get("droits").toString()).contains("PAIEMENTS_ENCAISSER", "ELEVES_LISTE").doesNotContain("INSCRIRE");
        String role = caissier.get("id").asText();
        appel(409, HttpMethod.POST, "/api/droits/roles-crees", DIRECTION, roleCree("CAISSIER", "DEPENSES"));
        assertThat(texte(200, HttpMethod.GET, "/api/utilisateurs/roles-crees", DIRECTION, null)).contains(role, "Caissier", "SECRETARIAT");
        appel(403, HttpMethod.GET, "/api/utilisateurs/roles-crees", SECRETAIRE, null);

        String login = "caisse." + marque();
        Map<String, Object> compte = compte(login, "ECONOME");
        compte.put("email", login + "@exemple.ml");
        compte.put("roleCreeId", role);
        // Le type de compte doit être celui dont le rôle est parti ; sinon rien n'est créé ni envoyé.
        appel(409, HttpMethod.POST, "/api/utilisateurs", DIRECTION, compte);
        verify(emailGateway, never()).envoyer(any(), any(), any());
        compte.put("role", "SECRETARIAT");
        JsonNode cree = corps(201, HttpMethod.POST, "/api/utilisateurs", DIRECTION, compte);
        String id = cree.get("id").asText();
        assertThat(List.of(cree.get("roleCreeId").asText(), cree.get("nomRole").asText())).containsExactly(role, "Caissier");
        jdbc.update("UPDATE utilisateur SET mot_de_passe_a_changer = FALSE, mot_de_passe_hash = (SELECT mot_de_passe_hash FROM utilisateur WHERE login = ?) WHERE login = ?", DIRECTION, login);
        assertThat(connecter(200, login, "Password123!").get("nomRole").asText()).isEqualTo("Caissier");

        // Ses droits, et rien de ceux du secrétariat.
        assertThat(texte(200, HttpMethod.GET, "/api/droits/moi", login, null)).contains("PAIEMENTS_ENCAISSER").doesNotContain("INSCRIRE");
        appel(200, HttpMethod.GET, "/api/eleves", login, null);
        appel(403, HttpMethod.POST, "/api/eleves", login, Map.of());
        appel(403, HttpMethod.GET, DEPENSES, login, null);
        JsonNode vue = corps(200, HttpMethod.PUT, "/api/droits/roles-crees/" + role, DIRECTION, roleCree("Caisse", "DEPENSES"));
        assertThat(roleCree(vue, "Caisse").get("personnes").asLong()).isEqualTo(1);
        appel(200, HttpMethod.GET, DEPENSES, login, null);
        appel(403, HttpMethod.GET, "/api/eleves", login, null);

        assertThat(texte(409, HttpMethod.DELETE, "/api/droits/roles-crees/" + role, DIRECTION, null)).contains("Oumou Dembélé");
        // Revenir au secrétariat rend les droits du secrétariat.
        compte.put("roleCreeId", null);
        assertThat(corps(200, HttpMethod.PUT, "/api/utilisateurs/" + id, DIRECTION, compte).get("roleCreeId").isNull()).isTrue();
        appel(200, HttpMethod.GET, "/api/eleves", login, null);
        appel(403, HttpMethod.GET, DEPENSES, login, null);
        appel(200, HttpMethod.DELETE, "/api/droits/roles-crees/" + role, DIRECTION, null);
        assertThat(jdbc.queryForList("SELECT action FROM journal_audit WHERE id_entite = ?::uuid ORDER BY date_action", String.class, role))
                .containsExactly("CREATION_ROLE", "MODIFICATION_ROLE", "SUPPRESSION_ROLE");
    }

    @Test
    void unRoleCreeSAjouteAuRoleDUnePersonne() throws Exception {
        String role = roleCree(corps(200, HttpMethod.POST, "/api/droits/roles-crees", DIRECTION, roleCree("Magasinier", "DEPENSES")), "Magasinier").get("id").asText();
        String adresse = "/api/droits/personnes/" + id(MAITRE) + "/roles";
        appel(404, HttpMethod.PUT, adresse, DIRECTION, Map.of("roles", List.of(), "crees", List.of(UUID.randomUUID())));
        appel(200, HttpMethod.PUT, adresse, DIRECTION, Map.of("roles", List.of(), "crees", List.of(role)));
        appel(200, HttpMethod.GET, DEPENSES, MAITRE, null);
        appel(403, HttpMethod.GET, "/api/tuteurs/eleve/" + eleve(), MAITRE, null);
        appel(409, HttpMethod.DELETE, "/api/droits/roles-crees/" + role, DIRECTION, null);
        appel(200, HttpMethod.PUT, adresse, DIRECTION, Map.of("roles", List.of(), "crees", List.of()));
        appel(403, HttpMethod.GET, DEPENSES, MAITRE, null);
    }

    @Test
    void leRoleDUneAutreEcoleNExistePas() throws Exception {
        UUID ailleurs = UUID.randomUUID();
        jdbc.update("INSERT INTO ecole_role (id, etablissement_id, base, nom, droits) SELECT ?, etablissement_id, 'SECRETARIAT', ?, 'DEPENSES' FROM utilisateur WHERE login = 'admin.lyceeb'", ailleurs, "Ailleurs " + marque());
        assertThat(texte(200, HttpMethod.GET, "/api/droits", DIRECTION, null)).doesNotContain(ailleurs.toString());
        for (int code : List.of(appelCode(HttpMethod.PUT, "/api/droits/roles-crees/" + ailleurs, roleCree("Pris", "DEPENSES")), appelCode(HttpMethod.DELETE, "/api/droits/roles-crees/" + ailleurs, null),
                appelCode(HttpMethod.PUT, "/api/droits/personnes/" + id(MAITRE) + "/roles", Map.of("roles", List.of(), "crees", List.of(ailleurs))))) {
            assertThat(code).isIn(403, 404);
        }
        Map<String, Object> compte = compte("ailleurs." + marque(), "SECRETARIAT");
        compte.put("email", marque() + "@exemple.ml");
        compte.put("roleCreeId", ailleurs);
        appel(409, HttpMethod.POST, "/api/utilisateurs", DIRECTION, compte);
        jdbc.update("DELETE FROM ecole_role WHERE id = ?", ailleurs);
    }

    // --- Comptes ---

    @Test
    void unCompteSansEmailRecoitUnCodeParSms() throws Exception {
        String login = "sms." + marque();
        Map<String, Object> compte = compte(login, "SURVEILLANCE");
        appel(409, HttpMethod.POST, "/api/utilisateurs", DIRECTION, compte);
        compte.put("telephone", "76 11 22 33");
        when(smsGateway.estConfiguree()).thenReturn(false);
        assertThat(texte(409, HttpMethod.POST, "/api/utilisateurs", DIRECTION, compte)).contains("SMS n'est pas encore activé");
        when(smsGateway.estConfiguree()).thenReturn(true);
        JsonNode cree = corps(201, HttpMethod.POST, "/api/utilisateurs", DIRECTION, compte);
        assertThat(cree.get("motDePasseAChanger").asBoolean()).isTrue();
        String code = codeRecu("Code provisoire : (\\S+)");
        assertThat(cree.toString()).doesNotContain(code);
        String jeton = connecter(200, login, code).get("token").asText();
        assertThat(mvc.perform(request(HttpMethod.GET, "/api/eleves").header("Authorization", "Bearer " + jeton)).andReturn().getResponse().getStatus()).isEqualTo(403);

        jdbc.update("UPDATE utilisateur SET code_provisoire_expire_le = now() - interval '1 minute' WHERE login = ?", login);
        assertThat(connecter(409, login, code).get("message").asText()).contains("expiré");
        clearInvocations(smsGateway);
        appel(200, HttpMethod.POST, "/api/utilisateurs/" + cree.get("id").asText() + "/identifiants", DIRECTION, null);
        String nouveau = codeRecu("Code provisoire : (\\S+)");
        connecter(401, login, code);
        connecter(200, login, nouveau);
        // La direction ne choisit jamais le mot de passe d'une autre personne.
        appel(403, HttpMethod.POST, "/api/utilisateurs/" + cree.get("id").asText() + "/mot-de-passe", DIRECTION, Map.of("nouveauMotDePasse", "Password123!"));
    }

    @Test
    void unCompteSeFermeApresSonDernierJour() throws Exception {
        String login = "fin." + marque();
        Map<String, Object> compte = compte(login, "ECONOME");
        compte.put("email", login + "@exemple.ml");
        compte.put("finAcces", LocalDate.now().minusDays(1).toString());
        appel(409, HttpMethod.POST, "/api/utilisateurs", DIRECTION, compte);
        compte.put("finAcces", LocalDate.now().toString());
        appel(201, HttpMethod.POST, "/api/utilisateurs", DIRECTION, compte);
        jdbc.update("UPDATE utilisateur SET mot_de_passe_a_changer = FALSE, mot_de_passe_hash = (SELECT mot_de_passe_hash FROM utilisateur WHERE login = ?) WHERE login = ?", DIRECTION, login);
        appel(200, HttpMethod.GET, DEPENSES, login, null);
        jdbc.update("UPDATE utilisateur SET fin_acces = CURRENT_DATE - 1 WHERE login = ?", login);
        appel(401, HttpMethod.GET, DEPENSES, login, null);
        assertThat(comptesTermines.fermer()).isPositive();
        assertThat(jdbc.queryForObject("SELECT statut_actif FROM utilisateur WHERE login = ?", Boolean.class, login)).isFalse();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM journal_audit WHERE action = 'FIN_ACCES' AND nouvelle_valeur LIKE ?", Long.class, login + "%")).isEqualTo(1);
    }

    @Test
    void personneNeSeFermeLaPorte() throws Exception {
        assertThat(texte(409, HttpMethod.POST, "/api/utilisateurs/" + id(DIRECTION) + "/desactiver", DIRECTION, null)).contains("votre propre compte");
        assertThat(texte(409, HttpMethod.POST, "/api/utilisateurs", DIRECTION, Map.of("nom", "A", "prenom", "B", "login", "biblio." + marque(), "email", marque() + "@exemple.ml", "role", "BIBLIOTHECAIRE")))
                .contains("université");
    }

    // --- Parents ---

    @Test
    void unParentSeConnecteAvecSonTelephone() throws Exception {
        String eleve = eleve(), telephone = telephone();
        jdbc.update("UPDATE eleve SET statut_dossier = 'VALIDE' WHERE id = ?::uuid", eleve);
        appel(201, HttpMethod.POST, "/api/tuteurs", SECRETAIRE, Map.of("eleveId", eleve, "nom", "Camara", "prenom", "Fanta", "lienParente", "Mère", "telephone", telephone, "tuteurPrincipal", true));
        clearInvocations(smsGateway);

        // Un numéro inconnu reçoit la même réponse, et aucun SMS ne part.
        appel(204, HttpMethod.POST, "/api/auth/code", null, Map.of("telephone", "20 00 00 01"));
        verify(smsGateway, after(300).never()).envoyer(any(), any());

        appel(204, HttpMethod.POST, "/api/auth/code", null, Map.of("telephone", "+223 " + telephone));
        String code = codeRecu("connexion est (\\d{6})");
        String faux = code.equals("000000") ? "000001" : "000000";
        appel(409, HttpMethod.POST, "/api/auth/connexion-code", null, Map.of("telephone", telephone, "code", faux));
        assertThat(jdbc.queryForObject("SELECT max(essais) FROM code_connexion", Integer.class)).isEqualTo(1);
        JsonNode session = corps(200, HttpMethod.POST, "/api/auth/connexion-code", null, Map.of("telephone", telephone, "code", code)).get("session");
        assertThat(session.get("role").asText()).isEqualTo("PARENT");
        MockHttpServletResponse enfants = mvc.perform(request(HttpMethod.GET, "/api/tuteurs/moi").header("Authorization", "Bearer " + session.get("token").asText())).andReturn().getResponse();
        assertThat(enfants.getStatus()).isEqualTo(200);
        assertThat(enfants.getContentAsString()).contains(eleve);
        // Un code ne sert qu'une fois.
        appel(409, HttpMethod.POST, "/api/auth/connexion-code", null, Map.of("telephone", telephone, "code", code));

        appel(204, HttpMethod.POST, "/api/auth/code", null, Map.of("telephone", telephone));
        appel(204, HttpMethod.POST, "/api/auth/code", null, Map.of("telephone", telephone));
        assertThat(texte(409, HttpMethod.POST, "/api/auth/code", null, Map.of("telephone", telephone))).contains("Trop de codes");
    }

    @Test
    void cinqCodesFauxFermentLeCode() throws Exception {
        String eleve = eleve(), telephone = telephone();
        jdbc.update("UPDATE eleve SET statut_dossier = 'VALIDE' WHERE id = ?::uuid", eleve);
        appel(201, HttpMethod.POST, "/api/tuteurs", SECRETAIRE, Map.of("eleveId", eleve, "nom", "Camara", "prenom", "Binta", "lienParente", "Mère", "telephone", telephone, "tuteurPrincipal", true));
        clearInvocations(smsGateway);
        appel(204, HttpMethod.POST, "/api/auth/code", null, Map.of("telephone", telephone));
        String code = codeRecu("connexion est (\\d{6})"), faux = code.equals("000000") ? "000001" : "000000";
        for (int i = 0; i < 5; i++) {
            appel(409, HttpMethod.POST, "/api/auth/connexion-code", null, Map.of("telephone", telephone, "code", faux));
        }
        appel(409, HttpMethod.POST, "/api/auth/connexion-code", null, Map.of("telephone", telephone, "code", code));
    }

    // --- Sécurité ---

    @Test
    void laDoubleVerificationSActivePourUnRoleDeLEcole() throws Exception {
        appel(200, HttpMethod.PUT, "/api/securite/reglage", DIRECTION, Map.of("roles", List.of("ECONOME"), "jurys", false));
        JsonNode etape = connecter(428, ECONOME, "Password123!");
        assertThat(etape.get("message").asText()).contains("Votre école");
        String cle = etape.get("cle").asText();
        String reponse = mvc.perform(request(HttpMethod.POST, "/api/auth/login").contentType("application/json")
                .content(json.writeValueAsString(new LoginRequestDto(ECONOME, "Password123!", OutilsSecurite.code(cle, 0))))).andReturn().getResponse().getContentAsString();
        assertThat(json.readTree(reponse).get("token").asText()).isNotEmpty();
        jdbc.update("DELETE FROM univ_double_authentification WHERE etablissement_id = ?::uuid", ECOLE);
    }

    @Test
    void laDirectionFermeUneSessionADistance() throws Exception {
        appel(200, HttpMethod.GET, DEPENSES, ECONOME, null);
        assertThat(texte(200, HttpMethod.GET, "/api/securite/sessions", DIRECTION, null)).contains(ECONOME);
        appel(200, HttpMethod.DELETE, "/api/securite/sessions/" + id(ECONOME), DIRECTION, null);
        assertThat(texte(401, HttpMethod.GET, DEPENSES, ECONOME, null)).contains("Session fermée");
        jetons.remove(ECONOME);
        appel(403, HttpMethod.GET, "/api/securite/sessions", SECRETAIRE, null);
    }

    // --- Ma journée ---

    @Test
    void chacunVoitSaPropreJournee() throws Exception {
        JsonNode avant = corps(200, HttpMethod.GET, "/api/ma-journee", SECRETAIRE, null);
        String eleve = eleve();
        appel(201, HttpMethod.POST, "/api/inscriptions", SECRETAIRE, Map.of("eleveId", eleve, "classeId", CLASSE, "anneeScolaireId", ANNEE, "type", "NOUVELLE"));
        jdbc.update("INSERT INTO paiement_scolarite (id, eleve_id, annee_scolaire_id, type, montant, date_paiement, statut, numero_recu, encaisse_par_id, etablissement_id) "
                + "VALUES (gen_random_uuid(), ?::uuid, ?::uuid, 'TRANCHE_SCOLARITE', 5000, CURRENT_DATE, 'PAYE', ?, ?::uuid, ?::uuid)", eleve, ANNEE, "J-" + marque(), id(SECRETAIRE), ECOLE);
        JsonNode apres = corps(200, HttpMethod.GET, "/api/ma-journee", SECRETAIRE, null);
        assertThat(apres.get("enAttente").asLong()).isEqualTo(avant.get("enAttente").asLong() + 1);
        assertThat(apres.get("encaisse").asLong()).isEqualTo(avant.get("encaisse").asLong() + 5000);
        assertThat(corps(200, HttpMethod.GET, "/api/ma-journee", ECONOME, null).get("recus").toString()).doesNotContain(eleve);
    }

    // --- Données ---

    private String eleve() throws Exception {
        return corps(201, HttpMethod.POST, "/api/eleves", SECRETAIRE, Map.of("nom", "Camara", "prenom", marque(), "dateNaissance", "2012-03-04", "sexe", "F", "statutScolarite", "ACTIF")).get("id").asText();
    }

    private static String marque() {
        return UUID.randomUUID().toString().replaceAll("[^a-f]", "") + UUID.randomUUID().toString().substring(0, 8);
    }

    private static String telephone() {
        return "7" + (1_000_000 + Math.floorMod(marque().hashCode(), 8_999_999));
    }

    private String id(String login) {
        return jdbc.queryForObject("SELECT id::text FROM utilisateur WHERE login = ?", String.class, login);
    }

    private static Map<String, Object> compte(String login, String role) {
        return new HashMap<>(Map.of("nom", "Dembélé", "prenom", "Oumou", "login", login, "role", role));
    }

    private static Map<String, Object> exception(String droit, boolean ouvert, LocalDate jusquAu) {
        Map<String, Object> e = new HashMap<>(Map.of("droit", droit, "ouvert", ouvert, "motif", "Remplacement"));
        e.put("jusquAu", jusquAu == null ? null : jusquAu.toString());
        return e;
    }

    private static Map<String, Object> roleCree(String nom, String... droits) {
        return Map.of("nom", nom, "base", "SECRETARIAT", "droits", List.of(droits));
    }

    private static JsonNode roleCree(JsonNode vue, String nom) {
        for (JsonNode r : vue.get("roles")) {
            if (r.get("nom").asText().equals(nom)) {
                return r;
            }
        }
        throw new AssertionError(nom);
    }

    private int appelCode(HttpMethod methode, String adresse, Object corps) throws Exception {
        var requete = request(methode, adresse).header("Authorization", "Bearer " + jeton(DIRECTION));
        return mvc.perform(corps == null ? requete : requete.contentType("application/json").content(json.writeValueAsString(corps))).andReturn().getResponse().getStatus();
    }

    private static JsonNode role(JsonNode vue, String role) {
        for (JsonNode r : vue.get("roles")) {
            if (r.get("role").asText().equals(role)) {
                return r;
            }
        }
        throw new AssertionError(role);
    }

    private String codeRecu(String motif) {
        ArgumentCaptor<String> message = ArgumentCaptor.forClass(String.class);
        verify(smsGateway, timeout(2000).atLeastOnce()).envoyer(anyString(), message.capture());
        Matcher m = Pattern.compile(motif).matcher(message.getValue());
        assertThat(m.find()).as(message.getValue()).isTrue();
        return m.group(1);
    }

    private JsonNode connecter(int attendu, String login, String motDePasse) throws Exception {
        MockHttpServletResponse r = mvc.perform(request(HttpMethod.POST, "/api/auth/login").contentType("application/json").content(json.writeValueAsString(new LoginRequestDto(login, motDePasse))))
                .andReturn().getResponse();
        assertThat(r.getStatus()).as(r.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(attendu);
        return json.readTree(r.getContentAsString(StandardCharsets.UTF_8));
    }

    // --- Appels ---

    private JsonNode corps(int attendu, HttpMethod methode, String adresse, String login, Object contenu) throws Exception {
        return json.readTree(texte(attendu, methode, adresse, login, contenu));
    }

    private String texte(int attendu, HttpMethod methode, String adresse, String login, Object contenu) throws Exception {
        return appel(attendu, methode, adresse, login, contenu).getContentAsString(StandardCharsets.UTF_8);
    }

    private MockHttpServletResponse appel(int attendu, HttpMethod methode, String adresse, String login, Object contenu) throws Exception {
        var requete = request(methode, adresse);
        if (login != null) {
            requete.header("Authorization", "Bearer " + jeton(login));
        }
        if (contenu != null) {
            requete.contentType("application/json").content(json.writeValueAsString(contenu));
        }
        MockHttpServletResponse reponse = mvc.perform(requete).andReturn().getResponse();
        assertThat(reponse.getStatus()).as(methode + " " + adresse + " : " + reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(attendu);
        return reponse;
    }

    private String jeton(String login) throws Exception {
        String connu = jetons.get(login);
        if (connu == null) {
            connu = json.readTree(mvc.perform(request(HttpMethod.POST, "/api/auth/login").contentType("application/json")
                    .content(json.writeValueAsString(new LoginRequestDto(login, "Password123!")))).andReturn().getResponse().getContentAsString()).get("token").asText();
            jetons.put(login, connu);
        }
        return connu;
    }
}
