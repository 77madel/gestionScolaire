package com.gestionscolaire.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.gestionscolaire.support.EcoleNeuveTest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.http.HttpMethod;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.*;

/** Documents administratifs : numéro, QR code, modèles, duplicata, droits, anciens élèves (cahier V2, DOC-01 à DOC-05). */
class DocumentsEcoleTest extends EcoleNeuveTest {

    private static final String DOCUMENTS = "/api/documents-scolaires";

    @Test
    void unCertificatALeBonTexteUnNumeroEtUnQrCodeQuiSeVerifie() throws Exception {
        String classe = classe("7e A", 45), eleve = eleve(classe, "Traoré", "Aminata", "F");
        jdbc.update("UPDATE eleve SET nom_pere = 'Moussa Traoré', nom_mere = 'Fanta Diallo' WHERE id = ?::uuid", eleve);
        JsonNode d = delivrer(201, "CERTIFICAT_SCOLARITE", eleve, direction);
        int an = LocalDate.now().getYear();
        assertThat(d.get("numero").asText()).isEqualTo("CS-" + an + "-00001");
        assertThat(delivrer(201, "CERTIFICAT_SCOLARITE", eleve, direction).get("numero").asText()).isEqualTo("CS-" + an + "-00002");
        assertThat(delivrer(201, "ATTESTATION_FREQUENTATION", eleve, direction).get("numero").asText()).isEqualTo("AF-" + an + "-00001");

        String adresse = DOCUMENTS + "/" + d.get("id").asText();
        assertThat(uneLigne(pdf(GET, adresse + "/pdf", direction))).contains("RÉPUBLIQUE DU MALI", "CERTIFICAT DE SCOLARITÉ", "École Neuve",
                "Aminata Traoré, née le 05/01/2013 à Ségou, fille de Moussa Traoré et de Fanta Diallo", "est inscrite en classe de 7e A pour l'année scolaire 2026-2027").doesNotContain("DUPLICATA", "{");
        assertThat(pdf(GET, adresse + "/pdf", direction)).contains("DUPLICATA");

        String code = jdbc.queryForObject("SELECT code_verification FROM document_emis WHERE id = ?::uuid", String.class, d.get("id").asText());
        JsonNode public_ = corps(200, GET, "/api/public/documents-scolaires/" + code, null, null);
        assertThat(public_.get("concerne").asText()).isEqualTo("Aminata T.");
        assertThat(public_.get("annuleLe").isNull()).isTrue();
        appel(404, GET, "/api/public/documents-scolaires/inconnu", null, null);

        texte(400, POST, adresse + "/annuler", direction, Map.of("motif", ""));
        corps(200, POST, adresse + "/annuler", direction, Map.of("motif", "Erreur de date"));
        texte(409, POST, adresse + "/annuler", direction, Map.of("motif", "Encore"));
        assertThat(corps(200, GET, "/api/public/documents-scolaires/" + code, null, null).get("annuleLe").isNull()).isFalse();
        assertThat(pdf(GET, adresse + "/pdf", direction)).contains("ANNULÉ LE");
        assertThat(corps(200, GET, DOCUMENTS + "?recherche=traoré&type=CERTIFICAT_SCOLARITE", direction, null).get("totalElements").asInt()).isEqualTo(2);
    }

    @Test
    void laDirectionEcritSesModelesSansVariableInconnue() throws Exception {
        String eleve = eleve(classe("7e A", 45), "Keïta", "Ali", "M"), modele = DOCUMENTS + "/reglages/modeles/CERTIFICAT_SCOLARITE";
        assertThat(texte(409, PUT, modele, direction, Map.of("titre", "CERTIFICAT", "texte", "Bonjour {prenon}"))).contains("{prenon}");
        JsonNode r = corps(200, PUT, modele, direction, Map.of("titre", "CERTIFICAT MAISON", "texte", "{prenom} {nom} fréquente {etablissement}."));
        assertThat(r.get("modeles").get(0).get("personnalise").asBoolean()).isTrue();
        assertThat(pdf(modele + "/apercu", Map.of("titre", "ESSAI", "texte", "Élève {nom}"))).contains("ESSAI", "Élève Traoré", "APERÇU");
        Map<String, Object> reglage = new HashMap<>(Map.of("enTete", "Académie de Ségou", "ville", "Ségou", "signataire", "Awa Sidibé", "fonctionSignataire", "La Directrice", "visibleFamilles", true));
        corps(200, PUT, DOCUMENTS + "/reglages", direction, reglage);
        ByteArrayOutputStream image = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(60, 30, BufferedImage.TYPE_INT_RGB), "png", image);
        deposer(200, "signature", image.toByteArray());
        deposer(409, "cachet", "pas une image".getBytes());
        deposer(404, "autre", image.toByteArray());
        appel(200, GET, DOCUMENTS + "/reglages/images/signature", direction, null);

        String id = delivrer(201, "CERTIFICAT_SCOLARITE", eleve, direction).get("id").asText();
        corps(200, DELETE, modele, direction, null);
        // Ce qui est délivré ne change plus, même quand le modèle change.
        assertThat(pdf(GET, DOCUMENTS + "/" + id + "/pdf", direction)).contains("Académie de Ségou", "CERTIFICAT MAISON", "Ali Keïta fréquente École Neuve.", "Fait à Ségou", "La Directrice", "Awa Sidibé");
        assertThat(corps(200, GET, DOCUMENTS + "/reglages", direction, null).get("modeles").get(0).get("personnalise").asBoolean()).isFalse();
    }

    @Test
    void leReleveEtLaListeOntLeurTableau() throws Exception {
        String classe = classe("7e A", 45), eleve = eleve(classe, "Zerbo", "Ali", "M");
        eleve(classe, "Émilien", "Awa", "F");
        assertThat(delivrerTexte(409, "RELEVE_NOTES", eleve, direction)).contains("Aucun bulletin");
        String maths = matiere("Mathématiques", 4);
        bulletin(eleve, classe, maths, "1er trimestre", 10, "12.50", "13.25");
        bulletin(eleve, classe, maths, "2e trimestre", 60, "9", "10");
        String id = delivrer(201, "RELEVE_NOTES", eleve, direction).get("id").asText();
        assertThat(pdf(GET, DOCUMENTS + "/" + id + "/pdf", direction)).contains("RELEVÉ DE NOTES", "1er trimestre", "2e trimestre", "Mathématiques 2 13,25 10", "Moyenne générale 12,5 9");

        String liste = json.readTree(texte(201, POST, DOCUMENTS, direction, Map.of("type", "LISTE_CLASSE", "classeId", classe, "anneeScolaireId", annee))).get("id").asText();
        String texte = pdf(GET, DOCUMENTS + "/" + liste + "/pdf", direction);
        assertThat(texte).contains("LISTE DE LA CLASSE 7e A", "2 élèves, dont 1 filles");
        assertThat(texte.indexOf("Émilien")).isLessThan(texte.indexOf("Zerbo"));
        assertThat(texte(409, POST, DOCUMENTS, direction, Map.of("type", "LISTE_CLASSE", "anneeScolaireId", annee))).contains("Choisissez la classe");
    }

    @Test
    void unAncienEleveSeRetrouveEtSonDossierSortEnUnFichier() throws Exception {
        String classe = classe("7e A", 45), eleve = eleve(classe, "Coulibaly", "Oumar", "M");
        assertThat(delivrerTexte(409, "CERTIFICAT_TRANSFERT", eleve, direction)).contains("Enregistrez d'abord le départ");
        bulletin(eleve, classe, matiere("Français", 4), "1er trimestre", 10, "12.50", "13.25");
        String certificat = delivrer(201, "CERTIFICAT_SCOLARITE", eleve, direction).get("numero").asText();
        jdbc.update("INSERT INTO sortie_eleve (id, eleve_id, motif, date_sortie, etablissement_id) VALUES (gen_random_uuid(), ?::uuid, 'TRANSFERT', ?, ?::uuid)", eleve, LocalDate.now(), ecole);
        jdbc.update("UPDATE eleve SET statut_scolarite = 'SORTI' WHERE id = ?::uuid", eleve);
        String transfert = delivrer(201, "CERTIFICAT_TRANSFERT", eleve, direction).get("id").asText();
        assertThat(pdf(GET, DOCUMENTS + "/" + transfert + "/pdf", direction)).contains("CERTIFICAT DE TRANSFERT");
        assertThat(delivrerTexte(409, "ATTESTATION_FREQUENTATION", eleve, direction)).contains("ne suit plus les cours");

        JsonNode ancien = corps(200, GET, DOCUMENTS + "/anciens?recherche=coulibaly&motif=TRANSFERT", direction, null).get("content").get(0);
        assertThat(ancien.get("derniereClasse").asText()).isEqualTo("7e A");
        assertThat(ancien.get("documents").asInt()).isEqualTo(2);
        assertThat(corps(200, GET, DOCUMENTS + "/anciens?motif=EXCLUSION", direction, null).get("totalElements").asInt()).isZero();

        jdbc.update("INSERT INTO piece_justificative (id, inscription_id, type, nom_fichier_original, chemin_fichier, date_ajout, etablissement_id) SELECT gen_random_uuid(), id, 'EXTRAIT_NAISSANCE', 'acte.pdf', '/introuvable/acte.pdf', now(), etablissement_id FROM inscription WHERE eleve_id = ?::uuid", eleve);
        List<String> noms = new ArrayList<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(appel(200, GET, DOCUMENTS + "/eleve/" + eleve + "/dossier", direction, null).getContentAsByteArray()))) {
            for (var e = zip.getNextEntry(); e != null; e = zip.getNextEntry()) {
                noms.add(e.getName());
            }
        }
        assertThat(noms).contains("fiche-et-parcours.pdf", "bulletins/2026-2027-1er trimestre.pdf", "documents/Certificat de scolarité-" + certificat + ".pdf", "fichiers-manquants.txt");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM journal_audit WHERE action = 'DOSSIER_EXPORTE' AND id_entite = ?::uuid", Integer.class, eleve)).isOne();
    }

    @Test
    void chacunNeVoitQueCeQuiLeRegarde() throws Exception {
        String classe = classe("7e A", 45), eleve = eleve(classe, "Diarra", "Awa", "F"), autre = eleve(classe, "Sow", "Ali", "M"), famille = parent(eleve);
        String id = delivrer(201, "CERTIFICAT_SCOLARITE", eleve, direction).get("id").asText(), autreId = delivrer(201, "CERTIFICAT_SCOLARITE", autre, direction).get("id").asText();
        String secretaire = compte("SECRETARIAT", "Rokia", "Konaté");
        appel(403, GET, DOCUMENTS, secretaire, null);
        appel(403, GET, DOCUMENTS + "/reglages", secretaire, null);
        appel(403, GET, DOCUMENTS, loginDe(enseignant("Moussa", "Diarra")), null);
        appel(403, GET, DOCUMENTS + "/" + id + "/pdf", famille, null);

        String copies = "/api/espace-eleve/documents/" + eleve;
        assertThat(corps(200, GET, copies, famille, null)).hasSize(1);
        assertThat(pdf(GET, copies + "/" + id + "/pdf", famille)).contains("COPIE");
        appel(404, GET, copies + "/" + autreId + "/pdf", famille, null);
        appel(403, GET, "/api/espace-eleve/documents/" + autre, famille, null);
        // Le tirage de la famille ne compte pas : l'original de l'école reste à imprimer.
        assertThat(pdf(GET, DOCUMENTS + "/" + id + "/pdf", direction)).doesNotContain("DUPLICATA");
        corps(200, PUT, DOCUMENTS + "/reglages", direction, Map.of("visibleFamilles", false));
        assertThat(corps(200, GET, copies, famille, null)).isEmpty();
        appel(404, GET, copies + "/" + id + "/pdf", famille, null);
    }

    private JsonNode delivrer(int attendu, String type, String eleve, String login) throws Exception {
        return json.readTree(delivrerTexte(attendu, type, eleve, login));
    }

    private String delivrerTexte(int attendu, String type, String eleve, String login) throws Exception {
        return texte(attendu, POST, DOCUMENTS, login, Map.of("type", type, "eleveId", eleve, "anneeScolaireId", annee));
    }

    private void deposer(int attendu, String quoi, byte[] contenu) throws Exception {
        String jeton = jeton(direction);
        assertThat(mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart(DOCUMENTS + "/reglages/images/" + quoi)
                .file(new MockMultipartFile("fichier", "x.png", "image/png", contenu)).header("Authorization", "Bearer " + jeton)).andReturn().getResponse().getStatus()).isEqualTo(attendu);
    }

    private String pdf(String adresse, Object contenu) throws Exception {
        try (var document = org.apache.pdfbox.pdmodel.PDDocument.load(appel(200, HttpMethod.POST, adresse, direction, contenu).getContentAsByteArray())) {
            return new org.apache.pdfbox.text.PDFTextStripper().getText(document);
        }
    }

    private static String uneLigne(String texte) {
        return texte.replaceAll("\\s+", " ");
    }

    private void bulletin(String eleve, String classe, String matiere, String periode, int jour, String moyenne, String moyenneMatiere) {
        String p = id(), b = id();
        jdbc.update("INSERT INTO periode (id, libelle, annee_scolaire_id, date_debut, date_fin, date_limite_saisie_notes, etablissement_id) VALUES (?::uuid, ?, ?::uuid, ?, ?, ?, ?::uuid)", p, periode, annee, debutAnnee.plusDays(jour), debutAnnee.plusDays(jour + 40), debutAnnee.plusDays(jour + 40), ecole);
        jdbc.update("INSERT INTO bulletin (id, eleve_id, classe_id, periode_id, moyenne_generale, rang, statut, version, date_generation, etablissement_id) VALUES (?::uuid, ?::uuid, ?::uuid, ?::uuid, ?::numeric, 1, 'PUBLIE', 1, now(), ?::uuid)",
                b, eleve, classe, p, moyenne, ecole);
        jdbc.update("INSERT INTO bulletin_matiere (id, bulletin_id, matiere_id, moyenne_matiere, coefficient, etablissement_id) VALUES (gen_random_uuid(), ?::uuid, ?::uuid, ?::numeric, 2, ?::uuid)", b, matiere, moyenneMatiere, ecole);
    }
}
