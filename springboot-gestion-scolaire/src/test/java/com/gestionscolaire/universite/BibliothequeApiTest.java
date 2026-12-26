package com.gestionscolaire.universite;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.service.PretService;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Bibliothèque (EF-BIB-01 à 06). */
class BibliothequeApiTest extends PlanningTestBase {

    private static final String BIB = API + "/bibliotheque";
    private static final MockMultipartFile PDF = new MockMultipartFile("fichier", "livre.pdf", "application/pdf", "%PDF-1.4 test".getBytes());

    @Autowired
    private PretService pretService;

    private final UUID compteBah = UUID.randomUUID();
    private String awa;
    private String bah;
    private String enseignant;
    private UUID eleveAwa;
    private UUID eleveBah;

    @BeforeEach
    void preparerLecteurs() throws Exception {
        jdbc.update("INSERT INTO utilisateur (id, etablissement_id, nom, prenom, login, mot_de_passe_hash, role, statut_actif, date_creation) "
                + "VALUES (?, ?, 'Bah', 'Issa', ?, ?, 'ELEVE', true, now())", compteBah, UNIVERSITE, "bah." + compteBah, MOT_DE_PASSE);
        etudiant("P-0002", "Bah", "Issa", compteBah);
        awa = jetonDe("awa.planning");
        bah = jetonDe("bah." + compteBah);
        enseignant = jetonDe("keita.planning");
        eleveAwa = eleve("P-0001");
        eleveBah = eleve("P-0002");
    }

    @AfterEach
    void retirerBah() {
        TenantContext.clear();
        jdbc.update("UPDATE eleve SET utilisateur_id = NULL WHERE utilisateur_id = ?", compteBah);
        jdbc.update("DELETE FROM notification_interne WHERE etablissement_id = ?", UNIVERSITE);
        jdbc.update("DELETE FROM refresh_token WHERE utilisateur_id = ?", compteBah);
        jdbc.update("DELETE FROM utilisateur WHERE id = ?", compteBah);
    }

    // --- Catalogue ---

    @Test
    void leCatalogueSeCherchePartoutSansAccents() throws Exception {
        Map<String, Object> saisie = ouvrageDto("L'économie du Mali à 100%", "K. Traoré", "005 TRA");
        saisie.put("sujets", "Développement ; coton");
        saisie.put("isbn", "978-2-07-036822-8");
        String id = creer(scolarite, "/bibliotheque/ouvrages", saisie).at("/ouvrage/id").asText();
        creer(scolarite, "/bibliotheque/ouvrages", ouvrageDto("Algorithmique", "T. Cormen", "004 COR"));
        for (String mots : List.of("ECONOMIE mali", "traore", "developpement", "005 tra", "9782070368228", "100%")) {
            assertThat(chercher(awa, mots)).as(mots).containsExactly("L'économie du Mali à 100%");
        }
        assertThat(chercher(awa, "")).hasSize(2);
        assertThat(chercher(awa, "1_0%")).isEmpty();

        assertThat(message(appeler(scolarite, post(BIB + "/ouvrages"), saisie))).contains("déjà au catalogue");
        saisie.put("isbn", "123");
        assertThat(message(appeler(scolarite, post(BIB + "/ouvrages"), saisie))).contains("10 ou 13");
        saisie.put("isbn", null);
        saisie.put("lien", "javascript:alert(1)");
        appeler(scolarite, post(BIB + "/ouvrages"), saisie).andExpect(status().isBadRequest());
        for (String jeton : List.of(awa, enseignant, responsable)) {
            appeler(jeton, post(BIB + "/ouvrages"), ouvrageDto("X", "Y", "Z")).andExpect(status().isForbidden());
            appeler(jeton, get(BIB + "/prets"), null).andExpect(status().isForbidden());
            appeler(jeton, get(BIB + "/catalogue"), null).andExpect(status().isOk());
        }

        appeler(scolarite, post(BIB + "/ouvrages/" + id + "/archivage?archive=true"), null).andExpect(status().isOk());
        assertThat(chercher(awa, "")).containsExactly("Algorithmique");
        assertThat(lire(awa, get(BIB + "/catalogue?archives=true")).get("total").asInt()).isEqualTo(1);
        assertThat(lire(scolarite, get(BIB + "/catalogue?archives=true")).at("/ouvrages/0/id").asText()).isEqualTo(id);
    }

    @Test
    void lesExemplairesOntChacunLeurCode() throws Exception {
        String id = ouvrage("Algorithmique");
        JsonNode detail = lireCorps(appeler(scolarite, post(BIB + "/ouvrages/" + id + "/exemplaires"), Map.of("nombre", 2)).andExpect(status().isCreated()));
        assertThat(detail.at("/exemplaires/1/code").asText()).startsWith("BIB-").endsWith("-00002");
        assertThat(message(exemplaire(id, "bib-7"))).contains("donnés par DoniSo");
        exemplaire(id, "A1").andExpect(status().isCreated());
        assertThat(message(exemplaire(id, "a1"))).contains("déjà pris");
        String numerique = creer(scolarite, "/bibliotheque/ouvrages", avec(ouvrageDto("Cours en ligne", "ONU", "N1"), "genre", "NUMERIQUE")).at("/ouvrage/id").asText();
        assertThat(message(exemplaire(numerique, "N1"))).contains("numérique");
        String a1 = lire(scolarite, get(BIB + "/ouvrages/" + id)).at("/exemplaires/0/id").asText();
        JsonNode retire = lireCorps(appeler(scolarite, post(BIB + "/exemplaires/" + a1 + "/etat?etat=RETIRE"), null).andExpect(status().isOk()));
        assertThat(retire.at("/ouvrage/exemplaires").asInt()).isEqualTo(2);
        assertThat(message(preter("A1", eleveAwa))).contains("retiré du service");
    }

    // --- Prêts ---

    @Test
    void laDisponibiliteSuitLesPretsEtLesRetours() throws Exception {
        String id = ouvrage("Algorithmique");
        exemplaire(id, "A1");
        JsonNode fiche = lireCorps(preter("a1", eleveAwa).andExpect(status().isCreated()));
        assertThat(fiche.at("/prets/0/echeance").asText()).isEqualTo(JOUR.plusDays(14).toString());
        JsonNode vu = lire(bah, get(BIB + "/catalogue")).at("/ouvrages/0");
        assertThat(vu.get("disponibles").asInt()).isZero();
        assertThat(vu.get("prochainRetour").asText()).isEqualTo(JOUR.plusDays(14).toString());
        assertThat(message(preter("A1", eleveBah))).contains("déjà prêté à Awa Diallo");
        assertThat(message(appeler(scolarite, post(BIB + "/ouvrages/" + id + "/archivage?archive=true"), null))).contains("chez des lecteurs");
        assertThat(lire(scolarite, get(BIB + "/prets")).at("/prets/0/lecteur/nom").asText()).isEqualTo("Awa Diallo");
        rendre("A1").andExpect(status().isOk());
        assertThat(message(rendre("A1"))).contains("n'est pas prêté");
        assertThat(message(rendre("ZZ"))).contains("Aucun exemplaire");
        assertThat(lire(bah, get(BIB + "/catalogue")).at("/ouvrages/0/disponibles").asInt()).isEqualTo(1);
        assertThat(lire(awa, get(BIB + "/moi")).get("rendus")).hasSize(1);

        appeler(scolarite, put(BIB + "/ouvrages/" + id), avec(ouvrageDto("Algorithmique", "X", "1"), "surPlace", true)).andExpect(status().isOk());
        assertThat(message(preter("A1", eleveAwa))).contains("se consulte sur place");
    }

    @Test
    void lesQuotasEtLesDureesDependentDuProfil() throws Exception {
        regler(Map.of("quotaEtudiant", 1, "dureeEnseignant", 60));
        appeler(scolarite, put(BIB + "/reglage"), reglage()).andExpect(status().isForbidden());
        exemplaire(ouvrage("Un"), "U1");
        exemplaire(ouvrage("Deux"), "D1");
        preter("U1", eleveAwa).andExpect(status().isCreated());
        assertThat(message(preter("D1", eleveAwa))).contains("Quota atteint").contains("maximum est de 1 pour un étudiant");
        JsonNode prof = lireCorps(appeler(scolarite, post(BIB + "/prets"), Map.of("code", "D1", "profil", "ENSEIGNANT", "lecteurId", keita)).andExpect(status().isCreated()));
        assertThat(prof.at("/prets/0/echeance").asText()).isEqualTo(JOUR.plusDays(60).toString());
        assertThat(lire(enseignant, get(BIB + "/moi")).get("prets")).hasSize(1);

        jdbc.update("UPDATE univ_inscription SET statut = 'ANNULEE' WHERE eleve_id = ?", eleveBah);
        exemplaire(ouvrage("Trois"), "T1");
        assertThat(message(preter("T1", eleveBah))).contains("pas d'inscription validée");
        assertThat(lire(scolarite, get(BIB + "/lecteurs?texte=diallo awa"))).hasSize(1);
        assertThat(lire(scolarite, get(BIB + "/lecteurs?texte=P-000"))).hasSize(2);
        assertThat(lire(scolarite, get(BIB + "/lecteurs?texte=Keita")).at("/0/profil").asText()).isEqualTo("ENSEIGNANT");
    }

    @Test
    void unRetardBloqueEtUnPretSeProlongeUneFois() throws Exception {
        exemplaire(ouvrage("Un"), "U1");
        exemplaire(ouvrage("Deux"), "D1");
        preter("U1", eleveAwa).andExpect(status().isCreated());
        String pret = lire(awa, get(BIB + "/moi")).at("/prets/0/id").asText();
        appeler(bah, post(BIB + "/moi/prets/" + pret + "/prolonger"), null).andExpect(status().isNotFound());
        JsonNode prolonge = lireCorps(appeler(awa, post(BIB + "/moi/prets/" + pret + "/prolonger"), null).andExpect(status().isOk()));
        assertThat(prolonge.at("/prets/0/echeance").asText()).isEqualTo(JOUR.plusDays(28).toString());
        assertThat(prolonge.at("/prets/0/refusProlongation").asText()).contains("maximum");
        assertThat(message(appeler(awa, post(BIB + "/moi/prets/" + pret + "/prolonger"), null))).contains("déjà été prolongé 1 fois");
        jdbc.update("UPDATE univ_pret SET echeance = ?, prolongations = 0", JOUR.minusDays(3));
        assertThat(lire(scolarite, get(BIB + "/prets")).at("/prets/0/joursDeRetard").asInt()).isEqualTo(3);
        assertThat(message(appeler(scolarite, post(BIB + "/prets/" + pret + "/prolonger"), null))).contains("en retard");
        assertThat(message(preter("D1", eleveAwa))).contains("livre en retard");
        regler(Map.of("retardBloque", false));
        preter("D1", eleveAwa).andExpect(status().isCreated());
    }

    // --- Réservations ---

    @Test
    void unLivreRenduAttendLePremierLecteurPuisPasseAuSuivant() throws Exception {
        String id = ouvrage("Algorithmique");
        assertThat(message(reserver(awa, id))).contains("aucun exemplaire");
        exemplaire(id, "A1");
        assertThat(message(reserver(awa, id))).contains("venir le prendre");
        appeler(scolarite, post(BIB + "/prets"), Map.of("code", "A1", "profil", "ENSEIGNANT", "lecteurId", keita)).andExpect(status().isCreated());
        reserver(awa, id).andExpect(status().isCreated());
        assertThat(message(reserver(awa, id))).contains("déjà réservé");
        assertThat(message(reserver(enseignant, id))).contains("a déjà un exemplaire");
        assertThat(message(appeler(scolarite, post(BIB + "/ouvrages/" + id + "/reservations"), Map.of("matricule", "P-9")))).contains("Aucun lecteur");
        JsonNode detail = lireCorps(appeler(scolarite, post(BIB + "/ouvrages/" + id + "/reservations"), Map.of("matricule", "p-0002")).andExpect(status().isCreated()));
        assertThat(detail.at("/reservations/1/rang").asInt()).isEqualTo(2);
        assertThat(lire(enseignant, get(BIB + "/moi")).at("/prets/0/refusProlongation").asText()).contains("autre lecteur");
        assertThat(message(appeler(scolarite, put(BIB + "/ouvrages/" + id), avec(ouvrageDto("Algorithmique", "X", "1"), "surPlace", true)))).contains("ont réservé");

        assertThat(lireCorps(rendre("A1")).at("/misDeCotePour/lecteur/nom").asText()).isEqualTo("Awa Diallo");
        assertThat(titres(compteAwa)).containsExactly("Votre livre vous attend");
        assertThat(lire(bah, get(BIB + "/catalogue")).at("/ouvrages/0/disponibles").asInt()).isZero();
        assertThat(message(preter("A1", eleveBah))).contains("mis de côté pour Awa Diallo");

        // Awa ne vient pas : Issa passe devant.
        jdbc.update("UPDATE univ_reservation SET jusqu_au = ? WHERE statut = 'PRETE'", JOUR.minusDays(1));
        rappeler();
        assertThat(titres(compteAwa)).contains("Réservation expirée");
        assertThat(titres(compteBah)).containsExactly("Votre livre vous attend");
        preter("A1", eleveBah).andExpect(status().isCreated());
        assertThat(lire(bah, get(BIB + "/moi")).get("reservations")).isEmpty();

        // Une réservation annulée libère le livre mis de côté.
        reserver(awa, id).andExpect(status().isCreated());
        rendre("A1").andExpect(status().isOk());
        String reservation = lire(awa, get(BIB + "/moi")).at("/reservations/0/id").asText();
        appeler(bah, post(BIB + "/moi/reservations/" + reservation + "/annuler"), null).andExpect(status().isNotFound());
        appeler(awa, post(BIB + "/moi/reservations/" + reservation + "/annuler"), null).andExpect(status().isOk());
        assertThat(lire(bah, get(BIB + "/catalogue")).at("/ouvrages/0/disponibles").asInt()).isEqualTo(1);
    }

    @Test
    void unExemplaireRetireGardeLeTourDuLecteur() throws Exception {
        String id = ouvrage("Algorithmique");
        exemplaire(id, "A1");
        preter("A1", eleveBah).andExpect(status().isCreated());
        reserver(awa, id).andExpect(status().isCreated());
        rendre("A1").andExpect(status().isOk());
        String a1 = lire(scolarite, get(BIB + "/ouvrages/" + id)).at("/exemplaires/0/id").asText();
        appeler(scolarite, post(BIB + "/exemplaires/" + a1 + "/etat?etat=RETIRE"), null).andExpect(status().isOk());
        assertThat(lire(awa, get(BIB + "/moi")).at("/reservations/0/statut").asText()).isEqualTo("EN_ATTENTE");
        exemplaire(id, "A2").andExpect(status().isCreated());
        assertThat(lire(awa, get(BIB + "/moi")).at("/reservations/0/code").asText()).isEqualTo("A2");
    }

    // --- Rappels ---

    @Test
    void leLecteurEstPrevenuAvantEtApresLEcheance() throws Exception {
        exemplaire(ouvrage("Algorithmique"), "A1");
        preter("A1", eleveAwa).andExpect(status().isCreated());
        rappeler();
        assertThat(titres(compteAwa)).isEmpty();
        jdbc.update("UPDATE univ_pret SET echeance = ?", JOUR.plusDays(2));
        rappeler();
        rappeler();
        assertThat(titres(compteAwa)).containsExactly("Livre à rendre bientôt");
        jdbc.update("UPDATE univ_pret SET echeance = ?, rappele_le = ?", JOUR.minusDays(1), JOUR.minusDays(3));
        rappeler();
        rappeler();
        assertThat(titres(compteAwa)).hasSize(2).contains("Livre en retard");
        jdbc.update("UPDATE univ_pret SET echeance = ?, rappele_le = ?", JOUR.minusDays(8), JOUR.minusDays(7));
        rappeler();
        assertThat(titres(compteAwa)).hasSize(3);
    }

    // --- Quitus ---

    @Test
    void leQuitusEstRefuseTantQuUnLivreManque() throws Exception {
        exemplaire(ouvrage("Algorithmique"), "A1");
        preter("A1", eleveAwa).andExpect(status().isCreated());
        Map<String, Object> quitus = Map.of("inscriptionIds", List.of(inscriptionAwa), "service", "Bibliothèque", "donne", true);
        assertThat(message(appeler(scolarite, put(API + "/diplomes/quitus"), quitus))).contains("Awa Diallo (P-0001)").contains("« Algorithmique »");
        String fiche = BIB + "/lecteurs/ETUDIANT/" + eleveAwa;
        assertThat(message(appeler(scolarite, get(fiche + "/quitus"), null))).contains("il manque");
        assertThat(message(appeler(scolarite, post(fiche + "/quitus?donne=true"), null))).contains("il manque");

        // Un livre perdu manque toujours, jusqu'à ce qu'il soit réglé.
        String pret = lire(scolarite, get(fiche)).at("/prets/0/id").asText();
        assertThat(message(appeler(scolarite, post(BIB + "/prets/" + pret + "/reglement"), Map.of("observation", "Payé")))).contains("d'abord ce livre perdu");
        appeler(scolarite, post(BIB + "/prets/" + pret + "/perdu"), null).andExpect(status().isOk());
        assertThat(titres(compteAwa)).containsExactly("Livre noté perdu");
        assertThat(message(appeler(scolarite, post(fiche + "/quitus?donne=true"), null))).contains("il manque");
        appeler(scolarite, post(BIB + "/prets/" + pret + "/reglement"), Map.of("observation", "Payé 12 000 F, reçu 45")).andExpect(status().isOk());
        assertThat(message(preter("A1", eleveBah))).contains("noté perdu");

        JsonNode donne = lireCorps(appeler(scolarite, post(fiche + "/quitus?donne=true"), null).andExpect(status().isOk()));
        assertThat(donne.at("/quitus/donneLe").isNull()).isFalse();
        exemplaire(ouvrage("Deux"), "D1");
        assertThat(message(preter("D1", eleveAwa))).contains("déjà reçu le quitus");
        appeler(scolarite, post(fiche + "/quitus?donne=false"), null).andExpect(status().isOk());
        preter("D1", eleveAwa).andExpect(status().isCreated());
        rendre("D1").andExpect(status().isOk());
        byte[] pdf = appeler(scolarite, get(fiche + "/quitus"), null).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        try (PDDocument document = PDDocument.load(pdf)) {
            assertThat(new PDFTextStripper().getText(document)).contains("QUITUS", "Awa Diallo", "P-0001");
        }
    }

    @Test
    void unLivrePerduEtRapporteRevientEnService() throws Exception {
        exemplaire(ouvrage("Algorithmique"), "A1");
        preter("A1", eleveAwa).andExpect(status().isCreated());
        appeler(scolarite, post(BIB + "/prets/" + lire(awa, get(BIB + "/moi")).at("/prets/0/id").asText() + "/perdu"), null).andExpect(status().isOk());
        rendre("A1").andExpect(status().isOk());
        preter("A1", eleveBah).andExpect(status().isCreated());
    }

    // --- Mémoires et documents ---

    @Test
    void unMemoireConfidentielNeSeTelechargePas() throws Exception {
        UUID memoire = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_memoire (id, etablissement_id, inscription_id, genre, theme, resume, statut, propose_le, ec_id, directeur_id) "
                + "VALUES (?, ?, ?, 'MEMOIRE', 'Stocks des pharmacies', 'Résumé secret', 'SOUTENU', now(), ?, ?)", memoire, UNIVERSITE, inscriptionAwa, ec, keita);
        mockMvc.perform(multipart(API + "/mon-memoire/versions").file(PDF).header("Authorization", awa)).andExpect(status().isCreated());
        appeler(awa, post(API + "/mon-memoire/accord"), Map.of("diffusion", "LIBRE")).andExpect(status().isOk());
        assertThat(message(appeler(scolarite, post(BIB + "/memoires/" + memoire), Map.of("cote", "M 1")))).contains("pas encore été remis");
        appeler(scolarite, post(API + "/memoires/" + memoire + "/transmission"), null).andExpect(status().isOk());
        assertThat(lire(scolarite, get(BIB + "/memoires")).at("/0/auteur").asText()).isEqualTo("Awa Diallo");
        String id = creer(scolarite, "/bibliotheque/memoires/" + memoire, Map.of("cote", "M 1", "sujets", "Pharmacie")).at("/ouvrage/id").asText();
        assertThat(lire(scolarite, get(BIB + "/memoires"))).isEmpty();
        assertThat(chercher(bah, "pharmacie diallo")).containsExactly("Stocks des pharmacies");
        fichier(bah, id).andExpect(status().isOk());

        accord(id, "SUR_PLACE").andExpect(status().isOk());
        assertThat(message(fichier(bah, id))).contains("se lit à la bibliothèque");
        fichier(scolarite, id).andExpect(status().isOk());

        accord(id, "CONFIDENTIEL").andExpect(status().isOk());
        for (String jeton : List.of(bah, enseignant, responsable, scolarite, direction)) {
            assertThat(message(fichier(jeton, id))).contains("confidentiel");
        }
        JsonNode vu = lire(bah, get(BIB + "/catalogue")).at("/ouvrages/0");
        assertThat(vu.get("telechargeable").asBoolean()).isFalse();
        assertThat(vu.get("resume").isNull()).isTrue();
        assertThat(message(mockMvc.perform(multipart(BIB + "/ouvrages/" + id + "/fichier").file(PDF).header("Authorization", scolarite)))).contains("version finale");
    }

    @Test
    void unDocumentNumeriqueSuitSonAcces() throws Exception {
        Map<String, Object> saisie = avec(ouvrageDto("Statistiques", "INSTAT", "N 1"), "genre", "NUMERIQUE");
        saisie.put("lien", "https://exemple.ml/stat");
        String id = creer(scolarite, "/bibliotheque/ouvrages", saisie).at("/ouvrage/id").asText();
        fichier(awa, id).andExpect(status().isNotFound());
        mockMvc.perform(multipart(BIB + "/ouvrages/" + id + "/fichier").file(PDF).header("Authorization", scolarite)).andExpect(status().isOk());
        fichier(awa, id).andExpect(status().isOk());
        appeler(scolarite, put(BIB + "/ouvrages/" + id), avec(saisie, "diffusion", "SUR_PLACE")).andExpect(status().isOk());
        assertThat(message(fichier(awa, id))).contains("se lit à la bibliothèque");
        assertThat(lire(awa, get(BIB + "/catalogue")).at("/ouvrages/0/lien").isNull()).isTrue();
    }

    // --- Aides ---

    private UUID eleve(String matricule) {
        return jdbc.queryForObject("SELECT id FROM eleve WHERE matricule = ? AND etablissement_id = ?", UUID.class, matricule, UNIVERSITE);
    }

    private static Map<String, Object> ouvrageDto(String titre, String auteurs, String cote) {
        return new HashMap<>(Map.of("genre", "LIVRE", "titre", titre, "auteurs", auteurs, "cote", cote, "surPlace", false));
    }

    private static Map<String, Object> avec(Map<String, Object> dto, String champ, Object valeur) {
        dto.put(champ, valeur);
        return dto;
    }

    private String ouvrage(String titre) throws Exception {
        return creer(scolarite, "/bibliotheque/ouvrages", ouvrageDto(titre, "Auteur", "C 1")).at("/ouvrage/id").asText();
    }

    private ResultActions exemplaire(String ouvrage, String code) throws Exception {
        return appeler(scolarite, post(BIB + "/ouvrages/" + ouvrage + "/exemplaires"), Map.of("nombre", 1, "code", code));
    }

    private ResultActions preter(String code, UUID eleve) throws Exception {
        return appeler(scolarite, post(BIB + "/prets"), Map.of("code", code, "profil", "ETUDIANT", "lecteurId", eleve));
    }

    private ResultActions rendre(String code) throws Exception {
        return appeler(scolarite, post(BIB + "/retours"), Map.of("code", code));
    }

    private ResultActions reserver(String jeton, String ouvrage) throws Exception {
        return appeler(jeton, post(BIB + "/moi/reservations"), Map.of("ouvrageId", ouvrage));
    }

    private ResultActions accord(String ouvrage, String diffusion) throws Exception {
        return appeler(scolarite, post(BIB + "/ouvrages/" + ouvrage + "/accord"), Map.of("diffusion", diffusion, "motif", "Demande écrite"));
    }

    private ResultActions fichier(String jeton, String ouvrage) throws Exception {
        return appeler(jeton, get(BIB + "/catalogue/" + ouvrage + "/fichier"), null);
    }

    private List<String> chercher(String jeton, String mots) throws Exception {
        return lire(jeton, get(BIB + "/catalogue").param("texte", mots)).get("ouvrages").findValuesAsText("titre");
    }

    private Map<String, Object> reglage() throws Exception {
        return objectMapper.convertValue(lire(direction, get(BIB + "/reglage")), new TypeReference<HashMap<String, Object>>() { });
    }

    private void regler(Map<String, Object> changements) throws Exception {
        Map<String, Object> reglage = reglage();
        reglage.putAll(changements);
        appeler(direction, put(BIB + "/reglage"), reglage).andExpect(status().isOk());
    }

    /** Comme chaque matin. */
    private void rappeler() {
        TenantContext.set(UNIVERSITE);
        pretService.rappeler();
        TenantContext.clear();
    }

    private List<String> titres(UUID compte) {
        return jdbc.queryForList("SELECT titre FROM notification_interne WHERE destinataire_utilisateur_id = ? ORDER BY date_creation", String.class, compte);
    }

    private String message(ResultActions reponse) throws Exception {
        return lireCorps(reponse.andExpect(status().isConflict())).get("message").asText();
    }
}
