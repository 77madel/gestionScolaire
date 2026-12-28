package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Attestations, diplômes, suppléments, registre et vérification publique (EF-DIP-02 à 09, PR-18). */
class DiplomeApiTest extends PlanningTestBase {

    private static final String DIPLOMES = API + "/diplomes";
    private UUID pv;
    private UUID jury;

    /** Formation de deux semestres de 15 crédits. Awa a acquis le premier avec 14 ; le second n'est pas jugé dans DoniSo. */
    @BeforeEach
    void preparerDiplome() {
        jdbc.update("UPDATE univ_formation SET nombre_semestres = 2, specialite = NULL WHERE id = ?", formation);
        jdbc.update("UPDATE univ_maquette SET credits_par_semestre = 15 WHERE id = ?", maquette);
        jury = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_jury (id, etablissement_id, annee_id, formation_id, semestre, session, statut, president_id) VALUES (?, ?, ?, ?, 1, 1, 'SIGNE', ?)",
                jury, UNIVERSITE, annee, formation, compteKeita);
        pv = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_pv (id, etablissement_id, jury_id, version, numero, entete, signe_le, en_vigueur, publication_le) VALUES (?, ?, ?, 1, 'PV-1', '{}', now(), true, now() - interval '1 minute')",
                pv, UNIVERSITE, jury);
        juger("VALIDE", "VALIDEE", "14.00");
    }

    @Test
    void lesPointsBloquantsSontListesPuisLeves() throws Exception {
        modele("ATTESTATION");
        JsonNode awa = awa();
        assertThat(awa.get("bloquants").toString()).contains("Semestre 2 : aucun résultat publié").contains("lieu de naissance").contains("50 000 FCFA").contains("Bibliothèque");
        assertThat(awa.at("/semestres/0/blocage").isNull()).isTrue();
        assertThat(message(editer("ATTESTATION"))).contains("Awa Diallo").contains("Semestre 2");

        // Un semestre jugé ici ne se reconnaît pas ; la scolarité ne reconnaît rien.
        assertThat(message(reconnaitre(responsable, 1))).contains("déjà acquis");
        reconnaitre(scolarite, 2).andExpect(status().isForbidden());
        completer();
        awa = awa();
        assertThat(awa.get("bloquants")).isEmpty();
        assertThat(awa.get("credits").asInt()).isEqualTo(30);
        assertThat(awa.get("moyenne").decimalValue()).isEqualByComparingTo("13.00");
        assertThat(awa.get("mention").asText()).isEqualTo("Assez bien");

        String texte = pdf(editer("ATTESTATION"));
        assertThat(texte).contains("Awa Diallo").contains("née le 06/05/2004 à Ségou").contains("Mention : Assez bien").contains("Pr Sangaré").doesNotContain("Spécialité").doesNotContain("{");
        // Le quitus et la reconnaissance ne se retirent plus sous un document valable.
        assertThat(message(quitus(false))).contains("AR-");
        assertThat(message(appeler(responsable, delete(DIPLOMES + "/semestres-reconnus/" + awa.at("/semestres/1/reconnuId").asText()), null))).contains("AR-");
    }

    @Test
    void unEchecNeSeContournePas() throws Exception {
        jdbc.update("DELETE FROM univ_pv_ligne");
        juger("RATTRAPAGE", "NON_VALIDEE", "8.00");
        assertThat(awa().get("bloquants").toString()).contains("Semestre 1 : 15 crédits manquent (UE1)");
        assertThat(message(reconnaitre(responsable, 1))).contains("jugé dans DoniSo");
        jdbc.update("DELETE FROM univ_pv_ligne");
        juger("AJOURNE", "VALIDEE", "14.00");
        assertThat(awa().get("bloquants").toString()).contains("Semestre 1 : le jury a décidé « Ajourné »");
        // Rien ne compte avant la publication.
        jdbc.update("UPDATE univ_pv SET publication_le = NULL");
        assertThat(awa().get("bloquants").toString()).contains("Semestre 1 : aucun résultat publié");
    }

    @Test
    void leModeleSeValideAvantTouteEdition() throws Exception {
        completer();
        assertThat(message(editer("DIPLOME"))).contains("direction");
        Map<String, Object> modele = saisieModele("DIPLOME");
        appeler(scolarite, put(DIPLOMES + "/modeles"), modele).andExpect(status().isForbidden());
        modele.put("corps", "Décerné à {nom}, {prenon}, {diplome}");
        assertThat(message(appeler(direction, put(DIPLOMES + "/modeles"), modele))).contains("{prenon}");
        modele.put("corps", "Vu les textes\n# {prenom} {nom}\n{specialite}\nest titulaire de : {diplome}");
        modele.put("secondSignataire", "Dr Traoré");
        assertThat(message(appeler(direction, put(DIPLOMES + "/modeles"), modele))).contains("second signataire");
        modele.put("secondeFonction", "Doyen");
        assertThat(pdf(appeler(direction, post(DIPLOMES + "/modeles/apercu"), modele))).contains("SPÉCIMEN").contains("Dr Traoré");
        assertThat(compter()).isZero();
        appeler(direction, put(DIPLOMES + "/modeles"), modele).andExpect(status().isOk());
        assertThat(pdf(editer("DIPLOME"))).contains("est titulaire de : Licence").contains("DI-");
    }

    @Test
    void uneMaquetteImporteeRemplaceLaMiseEnPage() throws Exception {
        completer();
        importer(scolarite, "image/png", png(1600, 1131)).andExpect(status().isForbidden());
        assertThat(message(importer(direction, "application/pdf", png(10, 10)))).contains("ne correspond pas");
        assertThat(message(importer(direction, "application/pdf", pdf(2, "Page")))).contains("une seule page");
        assertThat(message(importer(direction, "application/pdf", "%PDF-1.4 abîmé".getBytes()))).contains("illisible");

        // Une image couchée devient une A4 couchée.
        JsonNode image = objectMapper.readTree(importer(direction, "image/png", png(1600, 1131)).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
        assertThat(image.get("largeur").asDouble()).isEqualTo(297);
        assertThat(image.get("hauteur").asDouble()).isEqualTo(210);

        JsonNode fond = objectMapper.readTree(importer(direction, "application/pdf", pdf(1, "UNIVERSITE EXEMPLE")).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
        String fondId = fond.get("id").asText();
        byte[] apercu = appeler(scolarite, get(DIPLOMES + "/modeles/fonds/" + fondId + "/image"), null).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertThat(apercu).startsWith(0x89, 'P', 'N', 'G');

        Map<String, Object> modele = saisieModele("DIPLOME");
        modele.put("maquette", maquetteDe(fondId, zone("{prenom} {nom}", 20, 60), zone("{diplome}", 20, 80), zone("N° {numero}", 20, 100)));
        assertThat(message(appeler(direction, put(DIPLOMES + "/modeles"), modele))).contains("QR code");
        modele.put("maquette", maquetteDe(fondId, zone("{prenom} {nom}", 20, 60), zone("{diplome}", 20, 80), qr()));
        assertThat(message(appeler(direction, put(DIPLOMES + "/modeles"), modele))).contains("{numero}");
        modele.put("maquette", maquetteDe(fondId, zone("{prenom} {nom}", 100, 60), zone("{diplome}", 20, 80), zone("{numero}", 20, 100), qr()));
        assertThat(message(appeler(direction, put(DIPLOMES + "/modeles"), modele))).contains("sort de la feuille");
        modele.put("maquette", maquetteDe(fondId, zone("{prenom} {nom}", 20, 60), zone("{diplome}\nSpécialité : {specialite}\nMention : {mention}", 20, 80), zone("N° {numero}, {fonction} {signataire}", 20, 110), qr()));
        assertThat(pdf(appeler(direction, post(DIPLOMES + "/modeles/apercu"), modele))).contains("UNIVERSITE EXEMPLE").contains("Awa Diallo").contains("SPÉCIMEN").doesNotContain("{");
        appeler(direction, put(DIPLOMES + "/modeles"), modele).andExpect(status().isOk());

        // Le document édité garde sa maquette, même si le modèle revient ensuite à la mise en page de DoniSo.
        String texte = pdf(editer("DIPLOME"));
        assertThat(texte).contains("UNIVERSITE EXEMPLE").contains("Mention : Assez bien").contains("Recteur Pr Sangaré").contains("DI-").doesNotContain("Spécialité").doesNotContain("Vu les procès-verbaux");
        modele.put("maquette", null);
        appeler(direction, put(DIPLOMES + "/modeles"), modele).andExpect(status().isOk());
        JsonNode d = registre("DIPLOME").at("/documents/0");
        JsonNode duplicata = objectMapper.readTree(appeler(direction, post(DIPLOMES + "/documents/" + d.get("id").asText() + "/dupliquer"), Map.of("motif", "Perdu"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
        assertThat(pdf(appeler(scolarite, post(DIPLOMES + "/documents/imprimer"), Map.of("documentIds", List.of(duplicata.get("id").asText())))))
                .contains("UNIVERSITE EXEMPLE").contains("DUPLICATA du document " + d.get("numero").asText());

        // Sur des feuilles déjà imprimées, seuls les textes sortent.
        Map<String, Object> maquette = maquetteDe(fondId, zone("{nom} {diplome} {numero}", 20, 60), qr());
        maquette.put("imprimerFond", false);
        modele.put("maquette", maquette);
        assertThat(pdf(appeler(direction, post(DIPLOMES + "/modeles/apercu"), modele))).doesNotContain("UNIVERSITE EXEMPLE").contains("Diallo Licence");
        // Une maquette inconnue est refusée.
        modele.put("maquette", maquetteDe(UUID.randomUUID().toString(), zone("{nom} {diplome} {numero}", 20, 60), qr()));
        appeler(direction, put(DIPLOMES + "/modeles"), modele).andExpect(status().isNotFound());
    }

    @Test
    void uneSignatureImporteeSImprimeSousLeBonNom() throws Exception {
        completer();
        deposerSignature(scolarite, "Pr Sangaré", png(300, 100)).andExpect(status().isForbidden());
        // Une feuille noire ou blanche n'est pas une signature.
        assertThat(message(deposerSignature(direction, "Pr Sangaré", png(300, 100)))).contains("sombre");
        assertThat(message(deposerSignature(direction, "Pr Sangaré", signature(false)))).contains("Aucune signature");
        String id = objectMapper.readTree(deposerSignature(direction, "Pr Sangaré", signature(true)).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray()).get("id").asText();

        // Le papier est devenu transparent, les marges sont coupées, l'encre bleue est gardée.
        String image = DIPLOMES + "/modeles/signatures/" + id + "/image";
        appeler(scolarite, get(image), null).andExpect(status().isForbidden());
        BufferedImage png = ImageIO.read(new ByteArrayInputStream(appeler(direction, get(image), null).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray()));
        assertThat(png.getWidth()).isBetween(195, 205);
        assertThat(png.getHeight()).isBetween(55, 65);
        assertThat(png.getRGB(100, 5) >>> 24).isZero();
        assertThat(png.getRGB(2, 30)).isEqualTo(new Color(20, 40, 160).getRGB());

        Map<String, Object> modele = saisieModele("ATTESTATION");
        modele.put("signatureId", id);
        modele.put("signataire", "Pr Koné");
        assertThat(message(appeler(direction, put(DIPLOMES + "/modeles"), modele))).contains("celle de Pr Sangaré");
        modele.put("signataire", "Pr Sangaré");
        appeler(direction, put(DIPLOMES + "/modeles"), modele).andExpect(status().isOk());
        // Le QR code et la signature.
        assertThat(images(editer("ATTESTATION"))).isEqualTo(2);

        // Sur une maquette importée, la signature a sa place.
        String fond = objectMapper.readTree(importer(direction, "application/pdf", pdf(1, "UNIVERSITE EXEMPLE")).andReturn().getResponse().getContentAsByteArray()).get("id").asText();
        modele = saisieModele("DIPLOME");
        modele.put("signatureId", id);
        modele.put("maquette", maquetteDe(fond, zone("{nom} {diplome} {numero}", 20, 60), qr()));
        assertThat(message(appeler(direction, put(DIPLOMES + "/modeles"), modele))).contains("Placez une fois la signature de Pr Sangaré");
        Map<String, Object> place = zone("", 120, 200);
        place.putAll(Map.of("signature", 1, "largeur", 50));
        modele.put("maquette", maquetteDe(fond, zone("{nom} {diplome} {numero}", 20, 60), qr(), place));
        appeler(direction, put(DIPLOMES + "/modeles"), modele).andExpect(status().isOk());
        assertThat(images(editer("DIPLOME"))).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM univ_document_officiel WHERE signature_id = ?::uuid", Integer.class, id)).isEqualTo(2);
    }

    private ResultActions deposerSignature(String jeton, String titulaire, byte[] contenu) throws Exception {
        return mockMvc.perform(multipart(DIPLOMES + "/modeles/signatures").file(new MockMultipartFile("fichier", "signature.png", "image/png", contenu)).param("titulaire", titulaire)
                .header("Authorization", jeton));
    }

    /** Un papier un peu gris de 600 × 400 ; un trait bleu en U de 200 × 60 s'il est signé. */
    private static byte[] signature(boolean signe) throws Exception {
        BufferedImage feuille = new BufferedImage(600, 400, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = feuille.createGraphics();
        g.setColor(new Color(225, 222, 215));
        g.fillRect(0, 0, 600, 400);
        if (signe) {
            g.setColor(new Color(20, 40, 160));
            g.fillRect(150, 120, 6, 60);
            g.fillRect(150, 174, 200, 6);
            g.fillRect(344, 120, 6, 60);
        }
        g.dispose();
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        ImageIO.write(feuille, "png", sortie);
        return sortie.toByteArray();
    }

    private static int images(ResultActions reponse) throws Exception {
        try (PDDocument document = PDDocument.load(reponse.andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray())) {
            int images = 0;
            for (COSName nom : document.getPage(0).getResources().getXObjectNames()) {
                images += document.getPage(0).getResources().isImageXObject(nom) ? 1 : 0;
            }
            return images;
        }
    }

    private ResultActions importer(String jeton, String type, byte[] contenu) throws Exception {
        return mockMvc.perform(multipart(DIPLOMES + "/modeles/fonds").file(new MockMultipartFile("fichier", "maquette", type, contenu)).header("Authorization", jeton));
    }

    private static byte[] png(int largeur, int hauteur) throws Exception {
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(largeur, hauteur, BufferedImage.TYPE_INT_RGB), "png", sortie);
        return sortie.toByteArray();
    }

    private static byte[] pdf(int pages, String texte) throws Exception {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            for (int i = 0; i < pages; i++) {
                PDPage page = new PDPage(PDRectangle.A4);
                document.addPage(page);
                try (PDPageContentStream flux = new PDPageContentStream(document, page)) {
                    flux.beginText();
                    flux.setFont(PDType1Font.HELVETICA, 12);
                    flux.newLineAtOffset(200, 780);
                    flux.showText(texte);
                    flux.endText();
                }
            }
            document.save(sortie);
            return sortie.toByteArray();
        }
    }

    @SafeVarargs
    private static Map<String, Object> maquetteDe(String fondId, Map<String, Object>... zones) {
        return new HashMap<>(Map.of("fondId", fondId, "imprimerFond", true, "zones", List.of(zones)));
    }

    private static Map<String, Object> zone(String texte, int x, int y) {
        return new HashMap<>(Map.of("qr", false, "texte", texte, "x", x, "y", y, "largeur", 170, "taille", 14, "police", "TIMES", "couleur", "#1a2b3c", "alignement", "CENTRE"));
    }

    private static Map<String, Object> qr() {
        Map<String, Object> zone = zone("", 20, 250);
        zone.putAll(Map.of("qr", true, "largeur", 25));
        return zone;
    }

    @Test
    void lesNumerosSeSuiventEtUnLotSeReimprime() throws Exception {
        completer();
        modele("DIPLOME");
        modele("SUPPLEMENT");
        assertThat(message(editer("SUPPLEMENT"))).contains("compétences");
        appeler(responsable, put(DIPLOMES + "/formations/" + formation + "/competences"), Map.of("competences", "Écrire un programme.")).andExpect(status().isNoContent());
        assertThat(message(editer("SUPPLEMENT"))).contains("avant son supplément");
        String premier = pdf(editer("DIPLOME"));
        editer("DIPLOME").andExpect(status().isOk());
        assertThat(compter()).isEqualTo(1);
        JsonNode d = registre("DIPLOME").at("/documents/0");
        assertThat(premier).contains(d.get("numero").asText());
        assertThat(d.get("numero").asText()).endsWith("-00001");
        assertThat(pdf(editer("SUPPLEMENT"))).contains("Écrire un programme.").contains("Reconnu : Relevé 12/2024").contains("Algorithmique").contains("année d'études 1");
        assertThat(pdf(appeler(scolarite, post(DIPLOMES + "/documents/imprimer"), Map.of("documentIds", List.of(d.get("id").asText()))))).contains(d.get("numero").asText());

        // Le procès-verbal ne se rouvre plus sous un diplôme.
        assertThat(message(appeler(direction, post(API + "/jurys/" + jury + "/rouvrir"), Map.of("motif", "Erreur")))).contains(d.get("numero").asText());
        appeler(direction, post(DIPLOMES + "/documents/" + d.get("id").asText() + "/annuler"), Map.of("motif", "Erreur de nom")).andExpect(status().isOk());
        assertThat(registre("SUPPLEMENT").at("/documents/0/etat").asText()).isEqualTo("ANNULE");
        appeler(direction, post(API + "/jurys/" + jury + "/rouvrir"), Map.of("motif", "Erreur")).andExpect(status().isOk());
    }

    @Test
    void remiseDuplicataEtVerification() throws Exception {
        completer();
        modele("DIPLOME");
        editer("DIPLOME").andExpect(status().isOk());
        JsonNode d = registre("DIPLOME").at("/documents/0");
        String id = d.get("id").asText();
        String numero = d.get("numero").asText();
        assertThat(message(remettre(id, JOUR.minusDays(3).toString()))).contains("date de remise");
        JsonNode remis = lireCorps(remettre(id, JOUR.toString()).andExpect(status().isOk()));
        assertThat(remis.get("remisA").asText()).isEqualTo("Awa Diallo");
        assertThat(lire(jetonDe("awa.planning"), get(API + "/mes-documents")).at("/0/numero").asText()).isEqualTo(numero);
        appeler(jetonDe("awa.planning"), get(DIPLOMES + "/registre?type=DIPLOME&annee=2026"), null).andExpect(status().isForbidden());

        String code = jdbc.queryForObject("SELECT code FROM univ_document_officiel", String.class);
        JsonNode vu = lireCorps(appeler(null, get("/api/public/documents/" + code.toLowerCase()), null).andExpect(status().isOk()));
        assertThat(vu.get("etat").asText()).isEqualTo("VALIDE");
        assertThat(vu.toString()).doesNotContain("moyenne").doesNotContain("mention").doesNotContain("2004");
        parNumero(numero, "DIALLO").andExpect(status().isOk());
        parNumero("DI-2026-99999", "Diallo").andExpect(status().isNotFound());

        appeler(scolarite, post(DIPLOMES + "/documents/" + id + "/annuler"), Map.of("motif", "Erreur")).andExpect(status().isForbidden());
        JsonNode duplicata = lireCorps(appeler(scolarite, post(DIPLOMES + "/documents/" + id + "/dupliquer"), Map.of("motif", "Perte déclarée")).andExpect(status().isOk()));
        assertThat(duplicata.get("remplace").asText()).isEqualTo(numero);
        assertThat(duplicata.get("numero").asText()).endsWith("-00002");
        assertThat(pdf(appeler(scolarite, post(DIPLOMES + "/documents/imprimer"), Map.of("documentIds", List.of(duplicata.get("id").asText()))))).contains("DUPLICATA").contains(numero);
        assertThat(lireCorps(parNumero(numero, "Diallo")).get("etat").asText()).isEqualTo("REMPLACE");
        assertThat(message(remettre(id, JOUR.toString()))).contains("plus valable");

        // Deviner un nom à partir d'un numéro : les essais sont comptés.
        for (int i = 0; i < 10; i++) {
            parNumero(numero, "Nom" + i).andExpect(status().isNotFound());
        }
        assertThat(message(parNumero(numero, "Diallo"))).contains("Trop d'essais");
    }

    @Test
    void laSortiePourDiplomeExigeLeRegistre() throws Exception {
        completer();
        UUID eleve = jdbc.queryForObject("SELECT eleve_id FROM univ_inscription WHERE id = ?", UUID.class, inscriptionAwa);
        Map<String, Object> sortie = Map.of("eleveId", eleve, "type", "SORTIE", "motif", "DIPLOME", "dateEffet", JOUR.toString(), "decision", "Fin d'études");
        assertThat(message(appeler(scolarite, post(API + "/departs"), sortie))).contains("registre");
        modele("DIPLOME");
        editer("DIPLOME").andExpect(status().isOk());
        appeler(scolarite, post(API + "/departs"), sortie).andExpect(status().is2xxSuccessful());
    }

    // --- Aides ---

    private void juger(String decision, String etat, String moyenne) {
        String ue = jdbc.queryForObject("SELECT ue_id::text FROM univ_ec WHERE id = ?", String.class, ec);
        jdbc.update("INSERT INTO univ_pv_ligne (etablissement_id, pv_id, inscription_id, eleve_id, decision, detail) SELECT ?, ?, id, eleve_id, ?, ? FROM univ_inscription WHERE id = ?",
                UNIVERSITE, pv, decision, """
                        {"inscriptionId":"%s","matricule":"P-0001","nom":"Diallo","prenom":"Awa","points":[],"manquants":0,"proposee":"%s","decision":"%s","motif":null,
                         "resultat":{"moyenne":%s,"creditsAcquis":%d,"credits":15,"complet":true,"ues":[{"ueId":"%s","code":"UE1","intitule":"Algorithmique","credits":15,"moyenne":%s,"etat":"%s","ecs":[]}]}}"""
                        .formatted(inscriptionAwa, decision, decision, moyenne, "VALIDEE".equals(etat) ? 15 : 0, ue, moyenne, etat), inscriptionAwa);
    }

    /** Lève tout ce qui bloque le dossier d'Awa. */
    private void completer() throws Exception {
        jdbc.update("UPDATE eleve SET lieu_naissance = 'Ségou' WHERE matricule = 'P-0001'");
        jdbc.update("UPDATE univ_inscription SET montant = 0, minimum = 0 WHERE id = ?", inscriptionAwa);
        reconnaitre(responsable, 2).andExpect(status().isNoContent());
        quitus(true).andExpect(status().isNoContent());
    }

    private ResultActions reconnaitre(String jeton, int semestre) throws Exception {
        return appeler(jeton, post(DIPLOMES + "/semestres-reconnus"), Map.of("inscriptionIds", List.of(inscriptionAwa), "semestres", List.of(semestre), "reference", "Relevé 12/2024", "moyenne", 12));
    }

    private ResultActions quitus(boolean donne) throws Exception {
        return appeler(scolarite, put(DIPLOMES + "/quitus"), Map.of("inscriptionIds", List.of(inscriptionAwa), "service", "Bibliothèque", "donne", donne));
    }

    private JsonNode awa() throws Exception {
        return lire(scolarite, get(DIPLOMES + "/candidats?annee=" + annee + "&formation=" + formation)).at("/candidats/0");
    }

    private Map<String, Object> saisieModele(String type) throws Exception {
        for (JsonNode m : lire(direction, get(DIPLOMES + "/parametres")).get("modeles")) {
            if (m.get("type").asText().equals(type)) {
                Map<String, Object> saisie = new HashMap<>(objectMapper.convertValue(m, Map.class));
                saisie.put("signataire", "Pr Sangaré");
                saisie.put("fonction", "Recteur");
                return saisie;
            }
        }
        throw new AssertionError(type);
    }

    private void modele(String type) throws Exception {
        appeler(direction, put(DIPLOMES + "/modeles"), saisieModele(type)).andExpect(status().isOk());
    }

    private ResultActions editer(String type) throws Exception {
        return appeler(scolarite, post(DIPLOMES + "/documents"), Map.of("type", type, "inscriptionIds", List.of(inscriptionAwa)));
    }

    private JsonNode registre(String type) throws Exception {
        return lire(scolarite, get(DIPLOMES + "/registre?type=" + type + "&annee=" + JOUR.getYear()));
    }

    private ResultActions remettre(String id, String le) throws Exception {
        return appeler(scolarite, post(DIPLOMES + "/documents/" + id + "/remettre"), Map.of("le", le, "a", "Awa Diallo"));
    }

    private ResultActions parNumero(String numero, String nom) throws Exception {
        return appeler(null, get("/api/public/documents/universites/" + UNIVERSITE + "/" + numero + "?nom=" + nom), null);
    }

    private int compter() {
        return jdbc.queryForObject("SELECT count(*) FROM univ_document_officiel", Integer.class);
    }

    private String message(ResultActions reponse) throws Exception {
        return lireCorps(reponse.andExpect(status().isConflict())).get("message").asText();
    }

    private static String pdf(ResultActions reponse) throws Exception {
        try (PDDocument document = PDDocument.load(reponse.andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray())) {
            return new PDFTextStripper().getText(document);
        }
    }
}
