package com.gestionscolaire.web;

import com.gestionscolaire.backup.BackupService;
import com.gestionscolaire.controller.JournalAuditController;
import com.gestionscolaire.controller.SauvegardeController;
import com.gestionscolaire.controller.StatistiqueController;
import com.gestionscolaire.controller.UtilisateurController;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.service.JournalAuditService;
import com.gestionscolaire.service.StatistiquePlateformeService;
import com.gestionscolaire.service.StatistiqueService;
import com.gestionscolaire.service.UtilisateurService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;

import java.util.List;

import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Exerce les règles de rôle déclarées dans SecurityConfig.java (jusqu'ici jamais testées) sur un
 * échantillon représentatif de chaque combinaison de rôles distincte. Les filtres de sécurité
 * s'exécutent avant le routage Spring MVC : une 401/403 est obtenue même pour un chemin dont le
 * contrôleur n'est pas chargé dans cette tranche de test - seule l'assertion positive ("le rôle
 * autorisé passe la sécurité") a besoin d'un signal distinct de 401/403, un 404 (aucun
 * gestionnaire ici) y suffit très bien.
 */
@WebMvcTest(controllers = { SauvegardeController.class, UtilisateurController.class, JournalAuditController.class,
        StatistiqueController.class })
class SecurityRulesTest extends ControllerTestSupport {

    @MockBean
    private BackupService backupService;

    @MockBean
    private JournalAuditService journalAuditService;

    @MockBean
    private UtilisateurService utilisateurService;

    @MockBean
    private StatistiqueService statistiqueService;

    @MockBean
    private StatistiquePlateformeService statistiquePlateformeService;

    private String bearer(String login, Role role) {
        return "Bearer " + jeton(login, role);
    }

    // --- Groupe 1 : SUPER_ADMIN seul (/api/sauvegardes) ---

    @Test
    void sauvegardes_sansJeton_401() throws Exception {
        mockMvc.perform(get("/api/sauvegardes")).andExpect(status().isUnauthorized());
    }

    @Test
    void sauvegardes_roleExclu_403() throws Exception {
        mockMvc.perform(get("/api/sauvegardes").header("Authorization", bearer("admin.test", Role.ADMINISTRATEUR)))
                .andExpect(status().isForbidden());
    }

    @Test
    void sauvegardes_superAdmin_200() throws Exception {
        when(backupService.lister()).thenReturn(List.of());
        mockMvc.perform(get("/api/sauvegardes").header("Authorization", bearer("super.test", Role.SUPER_ADMIN)))
                .andExpect(status().isOk());
    }

    // --- Groupe 2 : ADMIN seul (/api/utilisateurs) ---

    @Test
    void utilisateurs_sansJeton_401() throws Exception {
        mockMvc.perform(get("/api/utilisateurs")).andExpect(status().isUnauthorized());
    }

    @Test
    void utilisateurs_roleExclu_403() throws Exception {
        mockMvc.perform(get("/api/utilisateurs").header("Authorization", bearer("ens.test", Role.ENSEIGNANT)))
                .andExpect(status().isForbidden());
    }

    @Test
    void utilisateurs_admin_200() throws Exception {
        when(utilisateurService.findAll(any())).thenReturn(Page.empty());
        mockMvc.perform(get("/api/utilisateurs").header("Authorization", bearer("admin.test", Role.ADMINISTRATEUR)))
                .andExpect(status().isOk());
    }

    // --- Groupe 3 : authenticated() générique (/api/mon-compte) - aucun rôle particulier exigé ---

    @Test
    void monCompte_sansJeton_401() throws Exception {
        mockMvc.perform(get("/api/mon-compte")).andExpect(status().isUnauthorized());
    }

    @Test
    void monCompte_nimporteQuelRoleAuthentifie_passeLaSecurite() throws Exception {
        mockMvc.perform(get("/api/mon-compte").header("Authorization", bearer("eleve.test", Role.ELEVE)))
                .andExpect(status().is(not(401)))
                .andExpect(status().is(not(403)));
    }

    // --- Groupe 4 : lecture GET ouverte à tous sauf SUPER_ADMIN (/api/eleves) ---

    @Test
    void lectureGenerique_sansJeton_401() throws Exception {
        mockMvc.perform(get("/api/eleves")).andExpect(status().isUnauthorized());
    }

    @Test
    void lectureGenerique_superAdminExclu_403() throws Exception {
        mockMvc.perform(get("/api/eleves").header("Authorization", bearer("super.test", Role.SUPER_ADMIN)))
                .andExpect(status().isForbidden());
    }

    @Test
    void lectureGenerique_roleEtablissement_passeLaSecurite() throws Exception {
        mockMvc.perform(get("/api/eleves").header("Authorization", bearer("admin.test", Role.ADMINISTRATEUR)))
                .andExpect(status().is(not(401)))
                .andExpect(status().is(not(403)));
    }

    // --- Groupe 5 : ADMIN+SECRETARIAT (/api/eleves POST) ---

    @Test
    void eleves_creation_roleExclu_403() throws Exception {
        mockMvc.perform(post("/api/eleves").header("Authorization", bearer("ens.test", Role.ENSEIGNANT)))
                .andExpect(status().isForbidden());
    }

    @Test
    void eleves_creation_secretariat_passeLaSecurite() throws Exception {
        mockMvc.perform(post("/api/eleves").header("Authorization", bearer("secr.test", Role.SECRETARIAT)))
                .andExpect(status().is(not(401)))
                .andExpect(status().is(not(403)));
    }

    // --- Groupe 6 : ADMIN+PEDAGOGIQUE (/api/classes POST) ---

    @Test
    void classes_creation_roleExclu_403() throws Exception {
        mockMvc.perform(post("/api/classes").header("Authorization", bearer("secr.test", Role.SECRETARIAT)))
                .andExpect(status().isForbidden());
    }

    @Test
    void classes_creation_pedagogique_passeLaSecurite() throws Exception {
        mockMvc.perform(post("/api/classes").header("Authorization", bearer("pedago.test", Role.RESPONSABLE_PEDAGOGIQUE)))
                .andExpect(status().is(not(401)))
                .andExpect(status().is(not(403)));
    }

    // --- Groupe 7 : ADMIN+ENSEIGNANT (/api/notes POST) ---

    @Test
    void notes_creation_roleExclu_403() throws Exception {
        mockMvc.perform(post("/api/notes").header("Authorization", bearer("secr.test", Role.SECRETARIAT)))
                .andExpect(status().isForbidden());
    }

    @Test
    void notes_creation_enseignant_passeLaSecurite() throws Exception {
        mockMvc.perform(post("/api/notes").header("Authorization", bearer("ens.test", Role.ENSEIGNANT)))
                .andExpect(status().is(not(401)))
                .andExpect(status().is(not(403)));
    }

    // --- Groupe 8 : ADMIN+SECRETARIAT+ENSEIGNANT (/api/absences POST) ---

    @Test
    void absences_creation_roleExclu_403() throws Exception {
        mockMvc.perform(post("/api/absences").header("Authorization", bearer("pedago.test", Role.RESPONSABLE_PEDAGOGIQUE)))
                .andExpect(status().isForbidden());
    }

    @Test
    void absences_creation_enseignant_passeLaSecurite() throws Exception {
        mockMvc.perform(post("/api/absences").header("Authorization", bearer("ens.test", Role.ENSEIGNANT)))
                .andExpect(status().is(not(401)))
                .andExpect(status().is(not(403)));
    }

    // --- Groupe 9 : PUT établissement, ADMIN+SUPER_ADMIN (/api/etablissement/{id}) ---

    @Test
    void etablissement_modification_roleExclu_403() throws Exception {
        mockMvc.perform(put("/api/etablissement/" + java.util.UUID.randomUUID())
                        .header("Authorization", bearer("secr.test", Role.SECRETARIAT))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void etablissement_modification_superAdmin_passeLaSecurite() throws Exception {
        mockMvc.perform(put("/api/etablissement/" + java.util.UUID.randomUUID())
                        .header("Authorization", bearer("super.test", Role.SUPER_ADMIN))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().is(not(401)))
                .andExpect(status().is(not(403)));
    }

    // --- Groupe 10 : audit plateforme, SUPER_ADMIN seul (/api/journal-audit/plateforme) - la
    // règle ADMIN générique sur /api/journal-audit/** ne doit PAS s'appliquer ici. ---

    @Test
    void journalAuditPlateforme_sansJeton_401() throws Exception {
        mockMvc.perform(get("/api/journal-audit/plateforme")).andExpect(status().isUnauthorized());
    }

    @Test
    void journalAuditPlateforme_admin_403() throws Exception {
        mockMvc.perform(get("/api/journal-audit/plateforme")
                        .header("Authorization", bearer("admin.test", Role.ADMINISTRATEUR)))
                .andExpect(status().isForbidden());
    }

    @Test
    void journalAuditPlateforme_superAdmin_200() throws Exception {
        when(journalAuditService.findPourPlateforme(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(Page.empty());
        mockMvc.perform(get("/api/journal-audit/plateforme")
                        .header("Authorization", bearer("super.test", Role.SUPER_ADMIN)))
                .andExpect(status().isOk());
    }

    // --- Groupe 11 : statistiques plateforme, SUPER_ADMIN seul (/api/statistiques/plateforme) -
    // le catch-all GET générique (qui exclut SUPER_ADMIN) ne doit PAS s'appliquer ici. ---

    @Test
    void statistiquesPlateforme_sansJeton_401() throws Exception {
        mockMvc.perform(get("/api/statistiques/plateforme")).andExpect(status().isUnauthorized());
    }

    @Test
    void statistiquesPlateforme_admin_403() throws Exception {
        mockMvc.perform(get("/api/statistiques/plateforme")
                        .header("Authorization", bearer("admin.test", Role.ADMINISTRATEUR)))
                .andExpect(status().isForbidden());
    }

    @Test
    void statistiquesPlateforme_superAdmin_200() throws Exception {
        when(statistiquePlateformeService.genererStatistiquesPlateforme()).thenReturn(
                new com.gestionscolaire.dto.StatistiquesPlateformeDto(0, 0, List.of(), 0, 0, List.of()));
        mockMvc.perform(get("/api/statistiques/plateforme")
                        .header("Authorization", bearer("super.test", Role.SUPER_ADMIN)))
                .andExpect(status().isOk());
    }

    // --- Groupe 12 : site vitrine, ADMIN+SECRETARIAT (/api/vitrine/campus POST) - cf. plan
    // "site vitrine éditable". Contrôleur non chargé dans cette tranche : un 404 pour le rôle
    // autorisé suffit à prouver que la sécurité, elle, a laissé passer la requête. ---

    @Test
    void vitrine_creation_roleExclu_403() throws Exception {
        mockMvc.perform(post("/api/vitrine/campus").header("Authorization", bearer("ens.test", Role.ENSEIGNANT)))
                .andExpect(status().isForbidden());
    }

    @Test
    void vitrine_creation_secretariat_passeLaSecurite() throws Exception {
        mockMvc.perform(post("/api/vitrine/campus").header("Authorization", bearer("secr.test", Role.SECRETARIAT)))
                .andExpect(status().is(not(401)))
                .andExpect(status().is(not(403)));
    }

    // --- Groupe 13 : contenu vitrine de l'établissement, ADMIN+SECRETARIAT
    // (PUT /api/etablissement/{id}/vitrine) - à la différence du groupe 9 (PUT générique,
    // ADMIN+SUPER_ADMIN), SECRETARIAT doit explicitement passer ici. Règle déclarée avant le
    // catch-all PUT générique dans SecurityConfig : vérifie qu'elle est bien prioritaire. ---

    @Test
    void vitrineEtablissement_modification_roleExclu_403() throws Exception {
        mockMvc.perform(put("/api/etablissement/" + java.util.UUID.randomUUID() + "/vitrine")
                        .header("Authorization", bearer("ens.test", Role.ENSEIGNANT))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void vitrineEtablissement_modification_secretariat_passeLaSecurite() throws Exception {
        mockMvc.perform(put("/api/etablissement/" + java.util.UUID.randomUUID() + "/vitrine")
                        .header("Authorization", bearer("secr.test", Role.SECRETARIAT))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().is(not(401)))
                .andExpect(status().is(not(403)));
    }

    // --- Groupe 14 : lecture publique du site vitrine, sans jeton
    // (GET /api/public/vitrine/{id}) - cf. VitrinePubliqueController. ---

    @Test
    void vitrinePublique_sansJeton_passeLaSecurite() throws Exception {
        mockMvc.perform(get("/api/public/vitrine/" + java.util.UUID.randomUUID()))
                .andExpect(status().is(not(401)))
                .andExpect(status().is(not(403)));
    }

    // --- Élèves et parents : fermé par défaut (SecurityConfig.LECTURES_DES_FAMILLES) ---

    private static final String ID = "00000000-0000-0000-0000-000000000001";

    @ParameterizedTest
    @ValueSource(strings = {"/api/export/eleves/excel", "/api/tuteurs", "/api/tuteurs/eleve/" + ID, "/api/notes/" + ID, "/api/notes/moyenne-matiere", "/api/inscriptions/" + ID, "/api/inscriptions/classe/" + ID,
            "/api/lettres-avertissement/eleve/" + ID, "/api/incidents-discipline/" + ID, "/api/sorties-eleves/eleve/" + ID, "/api/devoir-soumissions/devoir/" + ID, "/api/bulletins/eleve/" + ID, "/api/bulletins/" + ID + "/pdf", "/api/bulletins/envois",
            "/api/messages-ecole", "/api/messages-ecole/annonces", "/api/rendez-vous?du=2026-10-01&au=2026-10-31", "/api/reglage-messages", "/api/pieces-justificatives/inscription/" + ID, "/api/eleves/doublons", "/api/appels", "/api/suivi-absences/a-traiter", "/api/adresse-ajoutee-demain"})
    void unEleveOuUnParentNeLitPasLesDonneesDesAutres(String adresse) throws Exception {
        for (Role role : List.of(Role.ELEVE, Role.PARENT)) {
            mockMvc.perform(get(adresse).header("Authorization", bearer("famille." + role, role))).andExpect(status().isForbidden());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/annees-scolaires/active", "/api/matieres", "/api/enseignants", "/api/classes/" + ID, "/api/creneaux-edt/classe/" + ID, "/api/tuteurs/moi", "/api/eleves/moi",
            "/api/inscriptions/eleve/" + ID + "/historique", "/api/espace-eleve/bulletins/" + ID, "/api/espace-eleve/cours", "/api/supports/" + ID + "/fichier"})
    void unEleveOuUnParentGardeSesPages(String adresse) throws Exception {
        for (Role role : List.of(Role.ELEVE, Role.PARENT)) {
            mockMvc.perform(get(adresse).header("Authorization", bearer("famille." + role, role))).andExpect(status().isNotFound());
        }
    }

    @Test
    void unEnseignantNeLitNiLesPaiementsNiLesPieces() throws Exception {
        for (String adresse : List.of("/api/paiements-scolarite?eleveId=" + ID, "/api/pieces-justificatives/inscription/" + ID, "/api/tarifs-scolarite?anneeScolaireId=" + ID, "/api/caisses/mienne")) {
            mockMvc.perform(get(adresse).header("Authorization", bearer("prof.test", Role.ENSEIGNANT))).andExpect(status().isForbidden());
        }
    }
}
