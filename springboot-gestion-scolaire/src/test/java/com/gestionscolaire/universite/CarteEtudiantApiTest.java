package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Cartes d'étudiant (EF-DOS-03, EF-DOS-04, PR-09, PR-11). */
@Tag("universite")
class CarteEtudiantApiTest extends UniversiteTestBase {

    private static final LocalDate JOUR = LocalDate.now();
    private static final String CARTES = API + "/cartes";
    private static final String PUBLIC = "/api/public/cartes/";
    /** Largeur réelle d'une carte (85,6 mm), dessinée sur 320 points. */
    private static final float ECHELLE_REELLE = 85.6f / 25.4f / (320f / 72f);

    private UUID formation;
    private UUID annee;
    private UUID maquette;
    private UUID awa;
    private UUID inscriptionAwa;

    @BeforeEach
    void preparerInscription() throws Exception {
        formation = UUID.fromString(formation("LINFO", 4));
        LocalDate debut = JOUR.minusDays(20);
        annee = UUID.fromString(creer(scolarite, "/annees", Map.of("libelle", debut.getYear() + "-" + (debut.getYear() + 1),
                "dateDebut", debut.toString(), "dateFin", debut.plusDays(330).toString())).at("/annee/id").asText());
        jdbc.update("UPDATE univ_annee SET etat = 'OUVERTE' WHERE annee_id = ?", annee);
        maquette = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_maquette (id, etablissement_id, formation_id, version, promotion, statut) VALUES (?, ?, ?, 1, '2026', 'VALIDEE')",
                maquette, UNIVERSITE, formation);
        awa = etudiant("T-0001", "Diallo", "Awa");
        inscriptionAwa = inscription(awa, "VALIDEE");
    }

    @Test
    void leQrCodeDonneLEtatReel() throws Exception {
        // Pas de carte sans photo : elle ne prouverait rien.
        editer(inscriptionAwa).andExpect(status().isConflict());
        assertThat(suivi(0)).isEqualTo("A_IMPRIMER");
        photo(awa, 300);

        byte[] pdf = pdf(inscriptionAwa);
        String code = carte(0).get("code").asText();
        assertThat(suivi(0)).isEqualTo("IMPRIMEE");
        try (PDDocument document = PDDocument.load(pdf)) {
            assertThat(document.getNumberOfPages()).isEqualTo(2);
            assertThat(new PDFTextStripper().getText(document)).contains("AWA DIALLO", "ÉTUDIANT — LINFO", "Année 1, Licence LINFO", "Année académique");
            // Lu comme le ferait un téléphone sur la carte imprimée à 300 points par pouce.
            BufferedImage recto = new PDFRenderer(document).renderImageWithDPI(0, 300 * ECHELLE_REELLE);
            assertThat(new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(recto)))).getText())
                    .endsWith("/#/carte/" + code);
        }

        JsonNode controle = lire(null, get(PUBLIC + code.toLowerCase()));
        assertThat(controle.get("etat").asText()).isEqualTo("VALABLE");
        assertThat(controle.get("formation").asText()).isEqualTo("Licence LINFO");
        assertThat(controle.has("dateNaissance")).isFalse();
        appeler(null, get(PUBLIC + "AAAA-AAAA-AAAA"), null).andExpect(status().isNotFound());

        jdbc.update("UPDATE annee_scolaire SET date_debut = date_debut - 400, date_fin = date_fin - 400 WHERE id = ?", annee);
        assertThat(etat(code)).isEqualTo("EXPIREE");
        editer(inscriptionAwa).andExpect(status().isConflict());
        jdbc.update("UPDATE annee_scolaire SET date_debut = date_debut + 400, date_fin = date_fin + 400 WHERE id = ?", annee);

        appeler(direction, post(API + "/inscriptions/" + inscriptionAwa + "/annuler"), Map.of("motif", "Erreur")).andExpect(status().isOk());
        assertThat(etat(code)).isEqualTo("ANNULEE");
        assertThat(lire(scolarite, get(CARTES + "?annee=" + annee)).get("cartes")).isEmpty();
        editer(inscriptionAwa).andExpect(status().isConflict());
    }

    @Test
    void uneCartePerdueNeVautPlusRien() throws Exception {
        photo(awa, 300);
        appeler(scolarite, post(CARTES + "/" + inscriptionAwa + "/perdue"), null).andExpect(status().isConflict());
        pdf(inscriptionAwa);
        String perdue = carte(0).get("code").asText();
        appeler(scolarite, post(CARTES + "/" + inscriptionAwa + "/perdue"), null).andExpect(status().isNoContent());
        assertThat(etat(perdue)).isEqualTo("PERDUE");
        assertThat(suivi(0)).isEqualTo("PERDUE");
        assertThat(aImprimer()).isEqualTo(1);

        pdf(inscriptionAwa);
        assertThat(carte(0).get("version").asInt()).isEqualTo(2);
        assertThat(etat(carte(0).get("code").asText())).isEqualTo("VALABLE");
        assertThat(etat(perdue)).isEqualTo("PERDUE");
        assertThat(aImprimer()).isZero();
    }

    @Test
    void unChangementDemandeUneNouvelleCarte() throws Exception {
        photo(awa, 300);
        pdf(inscriptionAwa);
        String premiere = carte(0).get("code").asText();
        // Réimprimer sans changement ne crée pas de nouvelle carte.
        pdf(inscriptionAwa);
        assertThat(carte(0).get("code").asText()).isEqualTo(premiere);

        jdbc.update("UPDATE eleve SET nom = 'Diallo Traoré' WHERE id = ?", awa);
        assertThat(suivi(0)).isEqualTo("A_REIMPRIMER");
        pdf(inscriptionAwa);
        assertThat(etat(premiere)).isEqualTo("REMPLACEE");
        photo(awa, 400);
        assertThat(suivi(0)).isEqualTo("A_REIMPRIMER");

        jdbc.update("UPDATE eleve SET statut_scolarite = 'SORTI' WHERE id = ?", awa);
        assertThat(etat(premiere)).isEqualTo("SORTI");
        editer(inscriptionAwa).andExpect(status().isConflict());
    }

    @Test
    void unLotEstRefuseEnEntierOuImprimeEnEntier() throws Exception {
        // Des lettres que la police du PDF ne connaît pas ne bloquent pas le lot.
        UUID issa = etudiant("T-0002", "Kɔnɛ", "Issa");
        UUID attente = inscription(issa, "EN_ATTENTE");
        photo(awa, 300);
        photo(issa, 1500);
        editer(inscriptionAwa, attente).andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM univ_carte", Long.class)).isZero();
        jdbc.update("UPDATE univ_inscription SET statut = 'VALIDEE' WHERE id = ?", attente);
        try (PDDocument document = PDDocument.load(pdf(inscriptionAwa, attente))) {
            assertThat(document.getNumberOfPages()).isEqualTo(4);
        }
    }

    @Test
    void seuleLaScolariteEdite() throws Exception {
        photo(awa, 300);
        appeler(responsable, get(CARTES + "?annee=" + annee), null).andExpect(status().isOk());
        appeler(responsable, post(CARTES), Map.of("inscriptions", List.of(inscriptionAwa))).andExpect(status().isForbidden());
        appeler(responsable, post(CARTES + "/" + inscriptionAwa + "/perdue"), null).andExpect(status().isForbidden());
        appeler(null, get(CARTES + "?annee=" + annee), null).andExpect(status().is4xxClientError());
    }

    // --- Aides ---

    private UUID etudiant(String matricule, String nom, String prenom) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO eleve (id, etablissement_id, matricule, nom, prenom, date_naissance, sexe, statut_scolarite, statut_dossier, "
                + "date_inscription_initiale) VALUES (?, ?, ?, ?, ?, '2004-05-06', 'F', 'ACTIF', 'VALIDE', ?)", id, UNIVERSITE, matricule, nom, prenom, JOUR);
        return id;
    }

    private UUID inscription(UUID eleve, String statut) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_inscription (id, etablissement_id, annee_id, formation_id, maquette_id, eleve_id, niveau, type, statut, "
                + "date_inscription, justification, montant, minimum) VALUES (?, ?, ?, ?, ?, ?, 1, 'REPRISE', ?, ?, 'Reprise', 50000, 20000)",
                id, UNIVERSITE, annee, formation, maquette, eleve, statut, JOUR);
        return id;
    }

    /** Photo de synthèse ; les points colorés la rendent aussi lourde qu'une vraie. */
    private void photo(UUID eleve, int cote) throws Exception {
        BufferedImage image = new BufferedImage(cote, cote, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < cote; x++) {
            for (int y = 0; y < cote; y++) {
                image.setRGB(x, y, x * 7919 ^ y * 104729);
            }
        }
        ByteArrayOutputStream contenu = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", contenu);
        mockMvc.perform(multipart("/api/eleves/" + eleve + "/photo?forcer=true").file(new MockMultipartFile("fichier", "photo.jpg", "image/jpeg", contenu.toByteArray()))
                .header("Authorization", scolarite)).andExpect(status().isOk());
    }

    private ResultActions editer(UUID... inscriptions) throws Exception {
        return appeler(scolarite, post(CARTES), Map.of("inscriptions", List.of(inscriptions)));
    }

    private byte[] pdf(UUID... inscriptions) throws Exception {
        return editer(inscriptions).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
    }

    private JsonNode carte(int rang) throws Exception {
        return lire(scolarite, get(CARTES + "?annee=" + annee)).get("cartes").get(rang);
    }

    private String suivi(int rang) throws Exception {
        return carte(rang).get("suivi").asText();
    }

    private String etat(String code) throws Exception {
        return lire(null, get(PUBLIC + code)).get("etat").asText();
    }

    private long aImprimer() throws Exception {
        jdbc.update("UPDATE etablissement SET annee_scolaire_active_id = ? WHERE id = ?", annee, UNIVERSITE);
        return lire(scolarite, get(API + "/tableau-de-bord")).get("cartesAImprimer").asLong();
    }
}
