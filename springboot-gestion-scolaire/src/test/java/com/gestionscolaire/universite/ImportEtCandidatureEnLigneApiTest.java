package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Import de classeurs (EF-ADM-08, EF-INS-08, PR-08, SR-23) et candidature en ligne (EF-ADM-02). */
@Tag("universite")
class ImportEtCandidatureEnLigneApiTest extends UniversiteTestBase {

    private static final LocalDate JOUR = LocalDate.now();
    private static final byte[] PDF = "%PDF-1.4 test".getBytes();
    private static final String[] CANDIDATS = {"Nom", "PRENOM *", "Date de naissance", "Sexe", "Téléphone", "Diplôme", "Année du diplôme", "Moyenne"};
    private static final String[] INSCRIPTIONS = {"Matricule", "Nom", "Prénom", "Date de naissance", "Sexe", "Code formation",
            "Année d'études", "Décision"};

    private String formation;
    private String annee;

    @BeforeEach
    void preparerAnnee() throws Exception {
        jdbc.update("DELETE FROM univ_import");
        formation = formation("LINFO", 4);
        LocalDate debut = JOUR.minusDays(20);
        annee = creer(scolarite, "/annees", Map.of("libelle", debut.getYear() + "-" + (debut.getYear() + 1), "dateDebut", debut.toString(),
                "dateFin", debut.plusDays(330).toString())).at("/annee/id").asText();
        jdbc.update("UPDATE univ_annee SET etat = 'OUVERTE' WHERE annee_id = ?", UUID.fromString(annee));
        UUID maquette = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_maquette (id, etablissement_id, formation_id, version, promotion, statut) VALUES (?, ?, ?, 1, '2026', 'VALIDEE')",
                maquette, UNIVERSITE, UUID.fromString(formation));
        for (int niveau = 1; niveau <= 2; niveau++) {
            appeler(direction, put(API + "/annees/" + annee + "/tarifs"), Map.of("formationId", formation, "niveau", niveau,
                    "montant", 50000, "minimum", 20000)).andExpect(status().isOk());
        }
    }

    // --- Import ---

    @Test
    void unClasseurDeCandidatsEstControleAvantDEcrire() throws Exception {
        String campagne = campagne(false);
        byte[] classeur = classeur(CANDIDATS,
                new Object[]{"Diallo", "Awa", "06/05/2004", "F", 76000001, "Baccalauréat", 2023, "14,5"},
                new Object[]{"Traoré", "Issa", "31/02/2004", "M", null, null, null, null},
                new Object[]{"DIALLO", "awa", "2004-05-06", "F", 76000009, null, null, null},
                new Object[]{"Coulibaly", null, "01/01/2004", "M", null, null, null, null},
                new Object[]{null, null, null, null, null, null, null, null},
                new Object[]{"Keïta", "Moussa", LocalDate.of(2003, 2, 1), "Masculin", 76000003, null, null, 25});

        JsonNode controle = importer(scolarite, "/candidats?campagne=" + campagne, classeur);
        assertThat(controle.get("acceptees").asInt()).isEqualTo(1);
        assertThat(controle.get("importId").isNull()).isTrue();
        assertThat(controle.at("/lignes/1/motif").asText()).contains("31/02/2004");
        assertThat(controle.at("/lignes/2/motif").asText()).contains("ligne 2");
        assertThat(controle.at("/lignes/3/motif").asText()).contains("Prénom");
        assertThat(controle.at("/lignes/4/numero").asInt()).isEqualTo(7);
        assertThat(controle.at("/lignes/4/motif").asText()).isNotBlank();
        assertThat(lire(scolarite, get(API + "/campagnes/" + campagne + "/candidatures"))).isEmpty();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM univ_import", Long.class)).isZero();

        JsonNode valide = importer(scolarite, "/candidats?valider=true&campagne=" + campagne, classeur);
        assertThat(valide.get("lignes")).isEqualTo(controle.get("lignes"));
        JsonNode candidat = lire(scolarite, get(API + "/campagnes/" + campagne + "/candidatures")).get(0);
        assertThat(candidat.get("telephone").asText()).isEqualTo("76000001");
        assertThat(candidat.get("diplomeMoyenne").asDouble()).isEqualTo(14.5);
        assertThat(candidat.get("statut").asText()).isEqualTo("BROUILLON");
        // Le même classeur une seconde fois : la personne est déjà connue.
        assertThat(importer(scolarite, "/candidats?valider=true&campagne=" + campagne, classeur).get("acceptees").asInt()).isZero();

        String lots = API + "/imports/candidats?campagne=" + campagne;
        assertThat(lire(scolarite, get(lots))).hasSize(1);
        String annuler = API + "/imports/" + valide.get("importId").asText() + "/annuler";
        appeler(scolarite, post(annuler), null).andExpect(status().isForbidden());
        appeler(direction, post(annuler), null).andExpect(status().isNoContent());
        assertThat(lire(scolarite, get(API + "/campagnes/" + campagne + "/candidatures"))).isEmpty();
        assertThat(lire(scolarite, get(lots))).isEmpty();
    }

    @Test
    void unImportQuiAServiNeSAnnulePlus() throws Exception {
        String campagne = campagne(false);
        String lot = importer(scolarite, "/candidats?valider=true&campagne=" + campagne,
                classeur(CANDIDATS, new Object[]{"Diallo", "Awa", "06/05/2004", "F", 76000001, null, null, null})).get("importId").asText();
        JsonNode candidature = lire(scolarite, get(API + "/candidatures/"
                + lire(scolarite, get(API + "/campagnes/" + campagne + "/candidatures")).at("/0/id").asText()));
        mockMvc.perform(MockMvcRequestBuilders.multipart(API + "/candidatures/" + candidature.get("id").asText() + "/pieces/"
                        + candidature.at("/pieces/0/pieceId").asText()).file(new MockMultipartFile("fichier", "r.pdf", "application/pdf", PDF))
                .header("Authorization", scolarite)).andExpect(status().isOk());
        appeler(direction, post(API + "/imports/" + lot + "/annuler"), null).andExpect(status().isConflict());
    }

    @Test
    void unClasseurDInscriptionsReprendLesEtudiants() throws Exception {
        byte[] nouveaux = classeur(INSCRIPTIONS,
                new Object[]{null, "Diallo", "Awa", "06/05/2004", "F", "linfo", 2, "Reprise du fichier 2025"},
                new Object[]{null, "Sow", "Ali", "06/05/2004", "M", "ABC", 1, "Reprise"},
                new Object[]{null, "Sow", "Ali", "06/05/2004", "M", "LINFO", 5, "Reprise"},
                new Object[]{"2020-99999", null, null, null, null, "LINFO", 1, "Reprise"});
        String url = "/inscriptions?annee=" + annee;
        // La scolarité ne crée pas d'étudiant sans admission : même règle qu'à l'écran.
        assertThat(importer(scolarite, url, nouveaux).at("/lignes/0/motif").asText()).contains("direction");

        long eleves = eleves();
        JsonNode controle = importer(direction, url, nouveaux);
        assertThat(controle.get("acceptees").asInt()).isEqualTo(1);
        assertThat(controle.at("/lignes/1/motif").asText()).contains("ABC");
        assertThat(controle.at("/lignes/3/motif").asText()).contains("2020-99999");
        assertThat(eleves()).isEqualTo(eleves);

        String lot = importer(direction, url + "&valider=true", nouveaux).get("importId").asText();
        JsonNode inscription = lire(direction, get(API + "/inscriptions?annee=" + annee)).get("lignes").get(0);
        assertThat(inscription.get("type").asText()).isEqualTo("REPRISE");
        assertThat(inscription.at("/compte/frais").asLong()).isEqualTo(50000);
        String matricule = inscription.get("matricule").asText();
        assertThat(importer(direction, url, nouveaux).at("/lignes/0/motif").asText()).contains(matricule);
        assertThat(importer(direction, url, classeur(INSCRIPTIONS, new Object[]{matricule, "Sow", null, null, null, "LINFO", 2, "x"}))
                .at("/lignes/0/motif").asText()).contains("Awa Diallo");

        appeler(direction, post(API + "/imports/" + lot + "/annuler"), null).andExpect(status().isNoContent());
        assertThat(eleves()).isEqualTo(eleves);
        // Le matricule libéré resservira : le même classeur s'importe de nouveau.
        assertThat(importer(direction, url + "&valider=true", nouveaux).get("acceptees").asInt()).isEqualTo(1);
    }

    @Test
    void unFichierIllisibleOuSansLesBonnesColonnesEstRefuse() throws Exception {
        String url = "/candidats?campagne=" + campagne(false);
        for (byte[] contenu : List.of(PDF, classeur(new String[]{"Nom"}, new Object[]{"Diallo"}), classeur(CANDIDATS))) {
            envoyer(scolarite, url, contenu).andExpect(status().isConflict());
        }
        envoyer(responsable, url, PDF).andExpect(status().isForbidden());
        byte[] modele = appeler(scolarite, get(API + "/imports/modeles/INSCRIPTIONS"), null).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        try (var classeur = WorkbookFactory.create(new ByteArrayInputStream(modele))) {
            assertThat(classeur.getSheetAt(0).getRow(0).getCell(0).getStringCellValue()).isEqualTo("Matricule");
        }
    }

    // --- Candidature en ligne ---

    @Test
    void unCandidatDeposeEtSuitSonDossierSansCompte() throws Exception {
        String fermee = campagne(false);
        String base = "/api/public/candidatures/" + lire(scolarite, get(API + "/campagnes/adresse-publique")).get("identifiant").asText();
        assertThat(lire(null, get(base)).get("campagnes")).isEmpty();
        Map<String, Object> ouverture = new HashMap<>(Map.of("campagneId", fermee, "nom", "Diallo", "prenom", "Awa", "telephone", "76 00 00 01"));
        appeler(null, post(base), ouverture).andExpect(status().isNotFound());

        jdbc.update("UPDATE univ_campagne SET en_ligne = TRUE");
        assertThat(lire(null, get(base)).at("/campagnes/0/pieces/0").asText()).isEqualTo("Relevé du bac");
        JsonNode acces = objectMapper.readTree(appeler(null, post(base), ouverture).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsByteArray());
        String numero = acces.get("numero").asText();
        String code = acces.get("code").asText();
        assertThat(jdbc.queryForObject("SELECT code_empreinte FROM univ_candidature", String.class)).doesNotContain(code);

        appeler(null, avec(get(base + "/dossier"), numero, "AAAA-AAAA-AAAA"), null).andExpect(status().isConflict());
        JsonNode dossier = lire(null, avec(get(base + "/dossier"), numero, code.toLowerCase().replace("-", " ")));
        assertThat(dossier.get("manques").toString()).contains("sexe").contains("Relevé du bac");
        appeler(null, avec(post(base + "/dossier/envoyer"), numero, code), null).andExpect(status().isConflict());

        Map<String, Object> complet = new HashMap<>(Map.of("nom", "Diallo", "prenom", "Awa", "dateNaissance", "2004-05-06",
                "lieuNaissance", "Ségou", "sexe", "F", "nationalite", "Malienne", "telephone", "76000001", "diplome", "Baccalauréat"));
        complet.putAll(Map.of("diplomeSerie", "TSE", "diplomeAnnee", 2023, "diplomeMention", "Bien", "matriculeExistant", "2020-00001"));
        appeler(null, avec(put(base + "/dossier"), numero, code), complet).andExpect(status().isOk());
        String piece = dossier.at("/pieces/0/pieceId").asText();
        deposer(base, numero, code, piece).andExpect(status().isOk());
        appeler(null, avec(post(base + "/dossier/envoyer"), numero, code), null).andExpect(status().isOk());
        appeler(null, avec(put(base + "/dossier"), numero, code), complet).andExpect(status().isConflict());
        deposer(base, numero, code, piece).andExpect(status().isConflict());

        // Une pièce rejetée se remplace, et l'agent voit que le dossier vient du candidat.
        JsonNode vue = lire(scolarite, get(API + "/campagnes/" + fermee + "/candidatures")).get(0);
        assertThat(vue.get("enLigne").asBoolean()).isTrue();
        String id = vue.get("id").asText();
        appeler(scolarite, post(API + "/candidatures/" + id + "/pieces/" + piece + "/controle"),
                Map.of("conforme", false, "motif", "Illisible")).andExpect(status().isOk());
        assertThat(lire(null, avec(get(base + "/dossier"), numero, code)).at("/pieces/0/motif").asText()).isEqualTo("Illisible");
        deposer(base, numero, code, piece).andExpect(status().isOk());
        appeler(scolarite, post(API + "/candidatures/" + id + "/pieces/" + piece + "/controle"), Map.of("conforme", true)).andExpect(status().isOk());
        appeler(responsable, post(API + "/candidatures/" + id + "/decision"), Map.of("decision", "ADMISE")).andExpect(status().isOk());
        assertThat(lire(null, avec(get(base + "/dossier"), numero, code)).get("statut").asText()).isEqualTo("ADMISE");

        // Code perdu : la scolarité en donne un autre, l'ancien ne sert plus.
        String nouveau = lire(scolarite, post(API + "/candidatures/" + id + "/nouveau-code")).get("code").asText();
        appeler(null, avec(get(base + "/dossier"), numero, code), null).andExpect(status().isConflict());
        appeler(null, avec(get(base + "/dossier"), numero, nouveau), null).andExpect(status().isOk());
    }

    @Test
    void unDossierEnDoubleEstSignaleALAgentSeulement() throws Exception {
        String campagne = campagne(true);
        creer(scolarite, "/campagnes/" + campagne + "/candidatures", Map.of("nom", "Diallo", "prenom", "Awa", "telephone", "76000001"));
        String base = "/api/public/candidatures/" + UNIVERSITE;
        appeler(null, post(base), Map.of("campagneId", campagne, "nom", "Diallo", "prenom", "Awa", "telephone", "76000001"))
                .andExpect(status().isCreated());
        jdbc.update("UPDATE univ_candidature SET statut = 'SOUMISE' WHERE en_ligne");
        String id = jdbc.queryForObject("SELECT CAST(id AS text) FROM univ_candidature WHERE en_ligne", String.class);
        assertThat(lire(scolarite, get(API + "/candidatures/" + id)).get("doublons")).hasSize(1);
    }

    @Test
    void uneEcoleNaPasDePageDeCandidature() throws Exception {
        String ecole = jdbc.queryForObject("SELECT CAST(id AS text) FROM etablissement WHERE profil <> 'UNIVERSITE' LIMIT 1", String.class);
        appeler(null, get("/api/public/candidatures/" + ecole), null).andExpect(status().isNotFound());
        appeler(null, get("/api/public/candidatures/inconnue"), null).andExpect(status().isNotFound());
    }

    // --- Aides ---

    private String campagne(boolean enLigne) throws Exception {
        return creer(scolarite, "/campagnes", Map.of("anneeId", annee, "formationId", formation, "niveau", 1, "debut", JOUR.toString(),
                "fin", JOUR.toString(), "capacite", 10, "enLigne", enLigne,
                "pieces", List.of(Map.of("intitule", "Relevé du bac", "obligatoire", true)))).get("id").asText();
    }

    private long eleves() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM eleve WHERE etablissement_id = ?", Long.class, UNIVERSITE);
    }

    private static MockHttpServletRequestBuilder avec(MockHttpServletRequestBuilder requete, String numero, String code) {
        return requete.header("X-Candidature-Numero", numero).header("X-Candidature-Code", code);
    }

    private ResultActions deposer(String base, String numero, String code, String piece) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.multipart(base + "/dossier/pieces/" + piece)
                .file(new MockMultipartFile("fichier", "releve.pdf", "application/pdf", PDF))
                .header("X-Candidature-Numero", numero).header("X-Candidature-Code", code));
    }

    private JsonNode importer(String jeton, String chemin, byte[] classeur) throws Exception {
        return objectMapper.readTree(envoyer(jeton, chemin, classeur).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
    }

    private ResultActions envoyer(String jeton, String chemin, byte[] classeur) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.multipart(API + "/imports" + chemin)
                .file(new MockMultipartFile("fichier", "liste.xlsx", null, classeur)).header("Authorization", jeton));
    }

    private static byte[] classeur(String[] entetes, Object[]... lignes) throws Exception {
        try (XSSFWorkbook classeur = new XSSFWorkbook(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            Sheet feuille = classeur.createSheet();
            var styleDate = classeur.createCellStyle();
            styleDate.setDataFormat(classeur.createDataFormat().getFormat("dd/mm/yyyy"));
            remplir(feuille.createRow(0), entetes, styleDate);
            for (int i = 0; i < lignes.length; i++) {
                remplir(feuille.createRow(i + 1), lignes[i], styleDate);
            }
            classeur.write(sortie);
            return sortie.toByteArray();
        }
    }

    private static void remplir(Row rangee, Object[] valeurs, org.apache.poi.ss.usermodel.CellStyle styleDate) {
        for (int i = 0; i < valeurs.length; i++) {
            if (valeurs[i] instanceof Number n) {
                rangee.createCell(i).setCellValue(n.doubleValue());
            } else if (valeurs[i] instanceof LocalDate d) {
                rangee.createCell(i).setCellValue(d);
                rangee.getCell(i).setCellStyle(styleDate);
            } else if (valeurs[i] != null) {
                rangee.createCell(i).setCellValue(valeurs[i].toString());
            }
        }
    }
}
