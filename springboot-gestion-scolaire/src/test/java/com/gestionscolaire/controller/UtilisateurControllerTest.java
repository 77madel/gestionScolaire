package com.gestionscolaire.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.dto.UtilisateurCreateDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.service.JournalAuditService;
import com.gestionscolaire.service.UtilisateurService;
import com.gestionscolaire.web.ControllerTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Sécurité déjà couverte (ADMIN seul) par SecurityRulesTest - ici : validation du DTO d'entrée,
 * forme de la réponse, et propagation d'une erreur métier en 409 (jamais vérifiées par un test
 * HTTP jusqu'ici).
 */
@WebMvcTest(UtilisateurController.class)
class UtilisateurControllerTest extends ControllerTestSupport {

    @MockBean
    private UtilisateurService utilisateurService;

    @MockBean
    private JournalAuditService journalAuditService;

    @MockBean
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    private String bearerAdmin() throws Exception {
        return "Bearer " + jeton("admin.test", Role.ADMINISTRATEUR);
    }

    @Test
    void create_motDePasseManquant_estAccepte_maisEmailManquant_400() throws Exception {
        // email est @NotBlank sur UtilisateurCreateDto (le mot de passe n'existe plus sur ce DTO
        // depuis le passage au mot de passe généré automatiquement - cf. UtilisateurCreateDto).
        String corpsSansEmail = """
                {"nom":"Diallo","prenom":"Awa","login":"a.diallo","email":"","telephone":null,"role":"SECRETARIAT"}
                """;

        mockMvc.perform(post("/api/utilisateurs")
                        .header("Authorization", bearerAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsSansEmail))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("email")));
    }

    @Test
    void create_succes_renvoie201_etMarqueMotDePasseAChanger() throws Exception {
        UtilisateurCreateDto dto = new UtilisateurCreateDto("Diallo", "Awa", "a.diallo", "a.diallo@test.fr", null, Role.SECRETARIAT);
        UUID id = UUID.randomUUID();
        when(utilisateurService.creerAvecMotDePasseGenere(any())).thenAnswer(invocation -> {
            Utilisateur u = invocation.getArgument(0);
            u.setId(id);
            u.setStatutActif(true);
            u.setDateCreation(LocalDateTime.now());
            u.setMotDePasseAChanger(true);
            return u;
        });

        mockMvc.perform(post("/api/utilisateurs")
                        .header("Authorization", bearerAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.login").value("a.diallo"))
                .andExpect(jsonPath("$.motDePasseAChanger").value(true));
    }

    @Test
    void create_loginDejaUtilise_renvoie409() throws Exception {
        UtilisateurCreateDto dto = new UtilisateurCreateDto("Diallo", "Awa", "a.diallo", "a.diallo@test.fr", null, Role.SECRETARIAT);
        when(utilisateurService.creerAvecMotDePasseGenere(any()))
                .thenThrow(new RegleGestionException("Ce login est déjà utilisé."));

        mockMvc.perform(post("/api/utilisateurs")
                        .header("Authorization", bearerAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Ce login est déjà utilisé."));
    }
}
