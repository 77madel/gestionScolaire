package com.gestionscolaire.controller;

import com.gestionscolaire.dto.TableauBordDto;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.service.StatistiquePlateformeService;
import com.gestionscolaire.service.StatistiqueService;
import com.gestionscolaire.web.ControllerTestSupport;
import org.junit.jupiter.api.Test;
import com.gestionscolaire.security.RolesOuverts;
import org.springframework.context.annotation.Import;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GET /api/statistiques/tableau-bord n'est pas listé dans SecurityConfig.java : il retombe sur le
 * catch-all GET générique (ouvert à tout rôle d'établissement) au niveau HTTP, puis est
 * effectivement restreint par @PreAuthorize("@roles.un('ADMINISTRATEUR','RESPONSABLE_PEDAGOGIQUE')")
 * au niveau méthode (StatistiqueController.tableauBord) - les deux mécanismes de sécurité
 * (filtre HTTP et AOP de méthode) sont donc exercés ici, pas seulement l'un des deux. Couvre
 * aussi en non-régression l'endpoint dont le bug de résolution d'établissement (TenantContext vs
 * findAll().findFirst()) a été corrigé plus tôt cette session.
 */
@WebMvcTest(StatistiqueController.class)
@Import(RolesOuverts.class)
class StatistiqueControllerTest extends ControllerTestSupport {

    @MockBean
    private StatistiqueService statistiqueService;

    @MockBean
    private StatistiquePlateformeService statistiquePlateformeService;

    @Test
    void tableauBord_sansJeton_401() throws Exception {
        mockMvc.perform(get("/api/statistiques/tableau-bord")).andExpect(status().isUnauthorized());
    }

    /**
     * Passe le filtre HTTP générique (ENSEIGNANT y a droit en lecture) mais pas le @PreAuthorize
     * de la méthode : prouve que les deux couches de sécurité sont bien actives, pas seulement
     * celle de SecurityConfig.
     */
    @Test
    void tableauBord_roleAutoriseParLeFiltreHttp_maisPasParPreAuthorize_403() throws Exception {
        mockMvc.perform(get("/api/statistiques/tableau-bord")
                        .header("Authorization", "Bearer " + jeton("ens.test", Role.ENSEIGNANT)))
                .andExpect(status().isForbidden());
    }

    @Test
    void tableauBord_administrateur_200() throws Exception {
        TableauBordDto dto = new TableauBordDto(42, List.of(), List.of(), 1.5, 90.0, 3, 20);
        when(statistiqueService.genererTableauBord()).thenReturn(dto);

        mockMvc.perform(get("/api/statistiques/tableau-bord")
                        .header("Authorization", "Bearer " + jeton("admin.test", Role.ADMINISTRATEUR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.effectifTotal").value(42))
                .andExpect(jsonPath("$.tauxReussite").value(90.0));
    }

    @Test
    void tableauBord_responsablePedagogique_200() throws Exception {
        TableauBordDto dto = new TableauBordDto(7, List.of(), List.of(), 0.0, 100.0, 0, 5);
        when(statistiqueService.genererTableauBord()).thenReturn(dto);

        mockMvc.perform(get("/api/statistiques/tableau-bord")
                        .header("Authorization", "Bearer " + jeton("pedago.test", Role.RESPONSABLE_PEDAGOGIQUE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.effectifTotal").value(7));
    }
}
