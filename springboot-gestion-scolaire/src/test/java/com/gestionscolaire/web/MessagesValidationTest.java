package com.gestionscolaire.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.i18n.FixedLocaleResolver;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Un refus se lit en français courant, sans nom technique. */
class MessagesValidationTest {

    record Ligne(@Min(1) int nombrePlaces) {}
    record Saisie(@NotNull UUID formationId, @NotBlank(message = "Indiquez le motif.") String motif, @Valid List<Ligne> lignes) {}

    @RestController
    static class Essai {
        @PostMapping("/essai")
        void recevoir(@Valid @RequestBody Saisie saisie) {}
    }

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new Essai())
            .setControllerAdvice(new GlobalExceptionHandler())
            .setLocaleResolver(new FixedLocaleResolver(Locale.FRENCH)).build();

    private org.springframework.test.web.servlet.ResultActions envoyer(String corps) throws Exception {
        return mvc.perform(post("/essai").contentType(MediaType.APPLICATION_JSON).header("Accept-Language", "en").content(corps))
                .andExpect(status().isBadRequest());
    }

    @Test
    void leChampEstNommeSansSonNomTechnique() throws Exception {
        envoyer("{\"motif\":\"x\",\"lignes\":[]}").andExpect(jsonPath("$.message").value("Formation : ne doit pas être nul."));
        envoyer("{\"formationId\":\"" + UUID.randomUUID() + "\",\"motif\":\"x\",\"lignes\":[{\"nombrePlaces\":0}]}")
                .andExpect(jsonPath("$.message").value("Nombre places : doit être supérieur ou égal à 1."));
    }

    @Test
    void unMessageDejaRedigeSuffitSeul() throws Exception {
        envoyer("{\"formationId\":\"" + UUID.randomUUID() + "\",\"lignes\":[]}").andExpect(jsonPath("$.message").value("Indiquez le motif."));
    }

    @Test
    void uneValeurIllisibleNeParlePasDeRequete() throws Exception {
        envoyer("{\"formationId\":\"abc\"}").andExpect(jsonPath("$.message").value("Une valeur du formulaire n'est pas lisible. Vérifiez les dates et les nombres."));
    }
}
