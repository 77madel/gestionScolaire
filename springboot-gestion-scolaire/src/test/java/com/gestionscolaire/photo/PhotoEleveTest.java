package com.gestionscolaire.photo;

import com.gestionscolaire.support.EcoleNeuveTest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

/** Une photo refusée peut être gardée par la personne qui la voit. */
class PhotoEleveTest extends EcoleNeuveTest {

    private MockHttpServletResponse envoyer(String eleve, String fichier, String suite) throws Exception {
        return mvc.perform(multipart("/api/eleves/" + eleve + "/photo" + suite).file(new MockMultipartFile("fichier", fichier, "image/jpeg", ControlePhotoTest.fichier(fichier)))
                .header("Authorization", "Bearer " + jeton(direction))).andReturn().getResponse();
    }

    @Test
    void uneMauvaisePhotoEstRefuseeSaufSiLaPersonneLaGarde() throws Exception {
        String eleve = eleve(classe("7e A", 45), "Cissé", "Aïcha", "F"), photo = "/api/eleves/" + eleve + "/photo";
        MockHttpServletResponse refus = envoyer(eleve, "objet.jpg", "");
        assertThat(refus.getStatus()).isEqualTo(422);
        assertThat(refus.getContentAsString(StandardCharsets.UTF_8)).contains("Aucun visage");
        appel(404, GET, photo, direction, null);

        assertThat(envoyer(eleve, "objet.jpg", "?forcer=true").getStatus()).isEqualTo(200);
        assertThat(appel(200, GET, photo, direction, null).getContentAsByteArray()).isEqualTo(ControlePhotoTest.fichier("objet.jpg"));

        assertThat(envoyer(eleve, "visage.jpg", "").getStatus()).isEqualTo(200);
        assertThat(appel(200, GET, photo, direction, null).getContentAsByteArray()).isNotEqualTo(ControlePhotoTest.fichier("visage.jpg")).hasSizeLessThan(60_000);
    }
}
