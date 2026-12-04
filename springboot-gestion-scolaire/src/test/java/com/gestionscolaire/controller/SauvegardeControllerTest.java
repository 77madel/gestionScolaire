package com.gestionscolaire.controller;

import com.gestionscolaire.backup.BackupService;
import com.gestionscolaire.dto.RestaurationResultDto;
import com.gestionscolaire.dto.SauvegardeDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.web.ControllerTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Sécurité déjà couverte (SUPER_ADMIN seul) par SecurityRulesTest - ici : forme de la réponse
 * (couple base/fichiers), validation de la confirmation de restauration, et propagation d'un
 * échec métier en 409 - cf. BackupService.restaurer.
 */
@WebMvcTest(SauvegardeController.class)
class SauvegardeControllerTest extends ControllerTestSupport {

    @MockBean
    private BackupService backupService;

    private String bearerSuperAdmin() throws Exception {
        return "Bearer " + jeton("super.test", Role.SUPER_ADMIN);
    }

    @Test
    void lister_renvoieLeCoupleBaseEtFichiers() throws Exception {
        SauvegardeDto sauvegarde = new SauvegardeDto("2026-01-01_010000", LocalDateTime.now(),
                true, 1024, "gestion_scolaire_2026-01-01_010000.dump",
                true, 2048L, "gestion_scolaire_2026-01-01_010000_fichiers.zip");
        when(backupService.lister()).thenReturn(List.of(sauvegarde));

        mockMvc.perform(get("/api/sauvegardes").header("Authorization", bearerSuperAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].horodatage").value("2026-01-01_010000"))
                .andExpect(jsonPath("$[0].baseDisponible").value(true))
                .andExpect(jsonPath("$[0].fichiersDisponibles").value(true))
                .andExpect(jsonPath("$[0].tailleFichiersOctets").value(2048));
    }

    @Test
    void restaurer_confirmationManquante_400() throws Exception {
        mockMvc.perform(post("/api/sauvegardes/2026-01-01_010000/restaurer")
                        .header("Authorization", bearerSuperAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmation\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void restaurer_confirmationIncorrecte_renvoie409() throws Exception {
        when(backupService.restaurer(eq("2026-01-01_010000"), eq("mauvaise")))
                .thenThrow(new RegleGestionException("Confirmation invalide : tapez RESTAURER pour confirmer."));

        mockMvc.perform(post("/api/sauvegardes/2026-01-01_010000/restaurer")
                        .header("Authorization", bearerSuperAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmation\":\"mauvaise\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void restaurer_succes_renvoieLeResultat() throws Exception {
        when(backupService.restaurer(eq("2026-01-01_010000"), eq("RESTAURER")))
                .thenReturn(new RestaurationResultDto(true, "Restauration effectuée (base et fichiers).",
                        "2026-01-02_020000", false));

        mockMvc.perform(post("/api/sauvegardes/2026-01-01_010000/restaurer")
                        .header("Authorization", bearerSuperAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmation\":\"RESTAURER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.succes").value(true))
                .andExpect(jsonPath("$.horodatageSauvegardeSecurite").value("2026-01-02_020000"))
                .andExpect(jsonPath("$.redemarrageAutomatique").value(false));
    }
}
