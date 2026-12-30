package com.gestionscolaire.integration;

import com.gestionscolaire.support.EcoleNeuveTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/** Ce qu'essaierait quelqu'un de malveillant : fichiers piégés, devoir d'une autre classe, adresses et recherches trafiquées. */
class AttaquesEcoleTest extends EcoleNeuveTest {

    private static final byte[] PDF = "%PDF-1.7\nréponse".getBytes(StandardCharsets.UTF_8);
    private static final byte[] PAGE = "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8);

    private String matiere, professeur, maClasse, autreClasse, compteEleve;

    @BeforeEach
    void preparer() {
        matiere = matiere("Mathématiques", 4);
        professeur = enseignant("Moussa", "Coulibaly");
        maClasse = classe("7e A", 40);
        autreClasse = classe("7e B", 40);
        compteEleve = compte("ELEVE", "Awa", "Diarra");
        jdbc.update("UPDATE eleve SET utilisateur_id = (SELECT id FROM utilisateur WHERE login = ?) WHERE id = ?::uuid", compteEleve, eleve(maClasse, "Diarra", "Awa", "F"));
    }

    @Test
    void unDevoirNAccepteNiPageWebNiProgramme() throws Exception {
        String adresse = "/api/espace-eleve/devoirs/" + devoir(maClasse) + "/soumettre";
        assertThat(envoyer(adresse, "devoir.html", "text/html", PAGE).getContentAsString(StandardCharsets.UTF_8)).contains("Envoyez un PDF");
        for (String nom : new String[]{"virus.exe", "sans-extension", "x./y/z"}) {
            assertThat(envoyer(adresse, nom, "application/octet-stream", PDF).getStatus()).as(nom).isEqualTo(409);
        }
        assertThat(envoyer(adresse, "devoir.pdf", "application/pdf", PAGE).getStatus()).as("une page web renommée en PDF").isEqualTo(409);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM devoir_soumission WHERE etablissement_id = ?::uuid", Integer.class, ecole)).isZero();

        // Certains téléphones n'annoncent pas le bon type : c'est le contenu qui compte.
        assertThat(envoyer(adresse, "../../mon \"devoir\".pdf", "application/octet-stream", PDF).getStatus()).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT nom_fichier_reponse FROM devoir_soumission WHERE etablissement_id = ?::uuid", String.class, ecole)).isEqualTo("mon devoir.pdf");
    }

    @Test
    void leDevoirDUneAutreClasseEstIntrouvable() throws Exception {
        String autre = devoir(autreClasse);
        assertThat(envoyer("/api/espace-eleve/devoirs/" + autre + "/soumettre", "devoir.pdf", "application/pdf", PDF).getStatus()).isEqualTo(404);
        appel(404, HttpMethod.GET, "/api/espace-eleve/devoirs/" + autre + "/fichier-consigne", compteEleve, null);
    }

    @Test
    void unLienDeCoursEstUneVraieAdresse() throws Exception {
        String cours = id(), chapitre = id(), login = loginDe(professeur);
        jdbc.update("INSERT INTO cours (id, titre, matiere_id, classe_id, enseignant_id, annee_scolaire_id, date_creation, etablissement_id) VALUES (?::uuid, 'Fractions', ?::uuid, ?::uuid, ?::uuid, ?::uuid, now(), ?::uuid)",
                cours, matiere, maClasse, professeur, annee, ecole);
        jdbc.update("INSERT INTO chapitre (id, titre, ordre, cours_id, etablissement_id) VALUES (?::uuid, 'Un', 1, ?::uuid, ?::uuid)", chapitre, cours, ecole);
        assertThat(lien(chapitre, login, "javascript:alert(document.cookie)")).isEqualTo(409);
        assertThat(lien(chapitre, login, "data:text/html,<script>alert(1)</script>")).isEqualTo(409);
        assertThat(lien(chapitre, login, " https://www.example.org/fractions ")).isEqualTo(201);
    }

    @Test
    void uneRechercheOuUnOrdreTrafiqueNeDonneRien() throws Exception {
        String tout = "/api/eleves?anneeScolaireId=" + annee;
        assertThat(corps(200, HttpMethod.GET, tout, direction, null).get("totalElements").asInt()).isEqualTo(1);
        assertThat(corps(200, HttpMethod.GET, tout + "&q=' OR '1'='1", direction, null).get("totalElements").asInt()).isZero();
        assertThat(texte(400, HttpMethod.GET, tout + "&sort=(select pg_sleep(5))", direction, null)).doesNotContain("Sort", "select");
        appel(400, HttpMethod.GET, "/api/public/preinscriptions/" + ecole + "/suivi", null, null);
    }

    private int lien(String chapitre, String login, String url) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.multipart("/api/supports").param("chapitreId", chapitre).param("titre", "Lien").param("type", "LIEN").param("url", url)
                .header("Authorization", "Bearer " + jeton(login))).andReturn().getResponse().getStatus();
    }

    private MockHttpServletResponse envoyer(String adresse, String nom, String type, byte[] contenu) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.multipart(adresse).file(new MockMultipartFile("fichier", nom, type, contenu)).header("Authorization", "Bearer " + jeton(compteEleve))).andReturn().getResponse();
    }

    private String devoir(String classe) {
        String id = id();
        jdbc.update("INSERT INTO devoir (id, titre, matiere_id, classe_id, enseignant_id, annee_scolaire_id, date_creation, etablissement_id) VALUES (?::uuid, 'Exercice 3', ?::uuid, ?::uuid, ?::uuid, ?::uuid, now(), ?::uuid)",
                id, matiere, classe, professeur, annee, ecole);
        return id;
    }
}
