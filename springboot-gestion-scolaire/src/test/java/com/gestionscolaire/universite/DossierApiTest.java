package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import com.gestionscolaire.gateway.EmailGateway;
import com.gestionscolaire.storage.StorageService;
import com.gestionscolaire.universite.service.RelanceAutomatique;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

import java.nio.file.Files;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Dossier de l'étudiant : recherche, identité, pièces, sanctions, doublons et archivage (EF-DOS-01, 02, 07 à 10). */
@Tag("universite")
class DossierApiTest extends PlanningTestBase {

    private static final String DOSSIERS = API + "/dossiers";
    private static final String PIECES = API + "/pieces-etudiant";
    private static final String SANCTIONS = API + "/sanctions";
    private static final String DOUBLONS = API + "/doublons";
    private static final String ARCHIVES = API + "/archives";
    private static final byte[] PDF = "%PDF-1.4\n%%EOF".getBytes();

    @MockBean
    private EmailGateway emailGateway;
    @Autowired
    private RelanceAutomatique taches;
    @Autowired
    private StorageService storageService;
    private UUID awa;

    @BeforeEach
    void preparerDossier() {
        awa = eleve("P-0001");
    }

    // --- Dossier et identité ---

    @Test
    void leDossierSOuvreParNomMatriculeOuTelephone() throws Exception {
        etudiant("P-0002", "Kone", "Issa", null);
        contacts("70 11 22 33", "awa@test.ml", null).andExpect(status().isOk());
        for (String q : List.of("diallo", "awa dia", "P-0001", "70112233", "+223 70 11 22 33")) {
            assertThat(lire(scolarite, get(DOSSIERS).param("q", q)).get("dossiers").findValuesAsText("matricule")).as(q).containsExactly("P-0001");
        }
        assertThat(lire(scolarite, get(DOSSIERS)).get("total").asInt()).isEqualTo(2);
        assertThat(lire(scolarite, get(DOSSIERS).param("etat", "SORTI")).get("dossiers")).isEmpty();
        JsonNode dossier = lire(responsable, get(DOSSIERS + "/" + awa));
        assertThat(dossier.at("/inscriptions/0/formation").asText()).isEqualTo("Licence LINFO");
        assertThat(dossier.at("/identite/telephone").asText()).isEqualTo("70112233");
        assertThat(lire(scolarite, get(DOSSIERS + "/" + awa + "/paiements")).at("/0/compte/reste").asLong()).isEqualTo(50000);
        // Chaque partie suit son droit : le responsable pédagogique ne voit ni les paiements ni les pièces.
        appeler(responsable, get(DOSSIERS + "/" + awa + "/paiements"), null).andExpect(status().isForbidden());
        appeler(responsable, get(DOSSIERS + "/" + awa + "/pieces"), null).andExpect(status().isForbidden());
        appeler(jetonDe("awa.planning"), get(DOSSIERS + "/" + awa), null).andExpect(status().isForbidden());
    }

    @Test
    void unChangementDIdentiteGardeLAncienneValeurEtSaPiece() throws Exception {
        appeler(scolarite, put(DOSSIERS + "/" + awa + "/identite"), identite("Diarra", null)).andExpect(status().isConflict());
        String piece = deposer("Jugement", null).at("/0/id").asText();
        JsonNode apres = lireCorps(appeler(scolarite, put(DOSSIERS + "/" + awa + "/identite"), identite("Diarra", piece)).andExpect(status().isOk()));
        assertThat(apres.at("/identite/nom").asText()).isEqualTo("Diarra");
        assertThat(jdbc.queryForObject("SELECT nom FROM utilisateur WHERE id = ?", String.class, compteAwa)).isEqualTo("Diarra");
        JsonNode historique = lire(scolarite, get(DOSSIERS + "/" + awa + "/historique"));
        assertThat(historique).hasSize(1);
        assertThat(historique.at("/0/ancienne").asText()).isEqualTo("Diallo");
        assertThat(historique.at("/0/nouvelle").asText()).isEqualTo("Diarra");
        assertThat(historique.at("/0/piece").asText()).isEqualTo("Jugement");
        assertThat(historique.at("/0/auteur").asText()).isNotBlank();
        appeler(scolarite, put(DOSSIERS + "/" + awa + "/identite"), identite("Diarra", piece)).andExpect(status().isConflict());
        // La preuve reste au dossier, et la fiche de l'école ne permet pas de contourner l'historique.
        appeler(scolarite, delete(PIECES + "/" + piece), null).andExpect(status().isConflict());
        appeler(direction, put("/api/eleves/" + awa), Map.of("nom", "X")).andExpect(status().isForbidden());
        appeler(direction, delete("/api/eleves/" + awa), null).andExpect(status().isForbidden());

        appeler(scolarite, put(API + "/reglage-dossiers"), reglage(false, 30, 10)).andExpect(status().isForbidden());
        appeler(direction, put(API + "/reglage-dossiers"), reglage(false, 30, 10)).andExpect(status().isOk());
        appeler(scolarite, put(DOSSIERS + "/" + awa + "/identite"), identite("Diallo", null)).andExpect(status().isOk());
        contacts("70112233", null, "Kayes").andExpect(status().isOk());
        assertThat(lire(scolarite, get(DOSSIERS + "/" + awa + "/historique")).findValuesAsText("champ")).contains("TELEPHONE", "ADRESSE");
    }

    @Test
    void lUniversiteDitCeQuElleFaitDesDonneesPersonnelles() throws Exception {
        String page = "/api/public/confidentialite/" + jdbc.queryForObject("SELECT etablissement_id FROM eleve WHERE id = ?", UUID.class, awa);
        JsonNode avant = objectMapper.readTree(mockMvc.perform(get(page)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(avant.get("universite").asText()).isNotBlank();
        assertThat(avant.get("conservationAnnees").asInt()).isEqualTo(10);

        Map<String, Object> reglage = new java.util.HashMap<>(reglage(true, 30, 5));
        reglage.putAll(Map.of("responsableDonnees", "Le secrétaire général", "contactDonnees", "donnees@test.ml", "recepisseApdp", "APDP-12"));
        appeler(direction, put(API + "/reglage-dossiers"), reglage).andExpect(status().isOk());
        JsonNode apres = objectMapper.readTree(mockMvc.perform(get(page)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(apres.get("responsable").asText()).isEqualTo("Le secrétaire général");
        assertThat(apres.get("contact").asText()).isEqualTo("donnees@test.ml");
        assertThat(apres.get("recepisse").asText()).isEqualTo("APDP-12");
        assertThat(apres.get("conservationAnnees").asInt()).isEqualTo(5);
        mockMvc.perform(get("/api/public/confidentialite/inconnue")).andExpect(status().isNotFound());
    }

    @Test
    void laScolariteOuvreLeCompteDeLEtudiant() throws Exception {
        UUID issa = eleveDe(etudiant("P-0002", "Kone", "Issa", null));
        JsonNode dossier = lireCorps(appeler(scolarite, post(DOSSIERS + "/" + issa + "/compte"), Map.of("email", "issa@test.ml")).andExpect(status().isOk()));
        assertThat(dossier.at("/compte/active").asBoolean()).isFalse();
        verify(emailGateway).envoyer(eq("issa@test.ml"), eq("Activez votre compte"), any());
        appeler(scolarite, post(DOSSIERS + "/" + awa + "/compte"), Map.of("email", "issa@test.ml")).andExpect(status().isConflict());
        retirerCompte(issa);
    }

    // --- Pièces ---

    @Test
    void unePieceExpireeEstSignaleeUneFois() throws Exception {
        String carte = deposer("Carte d'identité", JOUR.plusDays(10)).at("/0/id").asText();
        deposer("Passeport", JOUR.plusDays(200));
        assertThat(lire(scolarite, get(PIECES)).findValuesAsText("etat")).containsExactly("BIENTOT");
        taches.rappelerLesPieces();
        taches.rappelerLesPieces();
        assertThat(rappels()).isEqualTo(1);
        appeler(scolarite, put(PIECES + "/" + carte), Map.of("jusquAu", JOUR.minusDays(1).toString())).andExpect(status().isOk());
        assertThat(lire(scolarite, get(PIECES)).at("/0/etat").asText()).isEqualTo("EXPIREE");
        taches.rappelerLesPieces();
        assertThat(rappels()).isEqualTo(2);
        // La nouvelle carte remplace l'ancienne, qui reste au dossier.
        JsonNode pieces = deposer("carte d'identite", JOUR.plusYears(5));
        assertThat(pieces.findValuesAsText("etat")).containsExactlyInAnyOrder("VALABLE", "VALABLE", "REMPLACEE");
        assertThat(lire(scolarite, get(PIECES))).isEmpty();
        appeler(scolarite, get(DOSSIERS + "/" + awa + "/pieces/" + carte), null).andExpect(status().isOk());
        UUID issa = eleveDe(etudiant("P-0002", "Kone", "Issa", null));
        appeler(scolarite, get(DOSSIERS + "/" + issa + "/pieces/" + carte), null).andExpect(status().isNotFound());
        envoyer(DOSSIERS + "/" + awa + "/pieces", "faux".getBytes(), Map.of("libelle", "Faux"), scolarite).andExpect(status().isConflict());
    }

    // --- Sanctions ---

    @Test
    void lesSanctionsSontReserveesEtLeurLectureEstTracee() throws Exception {
        appeler(scolarite, post(SANCTIONS), sanction("BLAME", null, null)).andExpect(status().isForbidden());
        appeler(direction, post(SANCTIONS), sanction("AUTRE", null, null)).andExpect(status().isConflict());
        appeler(direction, post(SANCTIONS), sanction("EXCLUSION_TEMPORAIRE", null, null)).andExpect(status().isConflict());
        appeler(direction, post(SANCTIONS), sanction("EXCLUSION_TEMPORAIRE", JOUR, JOUR.minusDays(1))).andExpect(status().isConflict());
        String id = creer(direction, "/sanctions", sanction("EXCLUSION_TEMPORAIRE", JOUR, JOUR.plusDays(7))).get("id").asText();
        envoyer(SANCTIONS + "/" + id + "/document", PDF, Map.of(), direction).andExpect(status().isOk());
        appeler(direction, get(SANCTIONS + "/" + id + "/document"), null).andExpect(status().isOk());
        appeler(scolarite, get(SANCTIONS), null).andExpect(status().isForbidden());
        appeler(scolarite, get(SANCTIONS + "/" + id + "/document"), null).andExpect(status().isForbidden());
        int lectures = lectures();
        assertThat(lire(direction, get(SANCTIONS).param("eleveId", awa.toString())).at("/0/faits").asText()).isEqualTo("Fraude à l'examen");
        assertThat(lectures()).isEqualTo(lectures + 1);
        // Ni le journal ni l'avis à l'étudiant ne disent les faits.
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM journal_audit WHERE COALESCE(nouvelle_valeur, '') LIKE '%Fraude%' AND etablissement_id = ?", Integer.class, UNIVERSITE)).isZero();
        assertThat(jdbc.queryForList("SELECT message FROM notification_interne WHERE destinataire_utilisateur_id = ? AND titre = 'Décision disciplinaire'", String.class, compteAwa)).hasSize(1)
                .noneMatch(m -> m.contains("Fraude"));
        assertThat(lire(scolarite, get(DOSSIERS + "/" + awa)).toString()).doesNotContain("Fraude");
        appeler(direction, post(SANCTIONS + "/" + id + "/annuler"), Map.of("motif", "Recours accepté")).andExpect(status().isOk());
        appeler(direction, post(SANCTIONS + "/" + id + "/annuler"), Map.of("motif", "Encore")).andExpect(status().isConflict());
    }

    // --- Doublons ---

    @Test
    void uneFusionSeValideEtSeDefait() throws Exception {
        UUID inscription = autreFormation(etudiant("P-0002", "DIALLO", "Awa", null));
        UUID doublon = eleveDe(inscription);
        jdbc.update("INSERT INTO univ_coordonnees (eleve_id, etablissement_id, telephone, mise_a_jour_le) VALUES (?, ?, '70112233', now())", doublon, UNIVERSITE);
        jdbc.update("INSERT INTO univ_etat_civil (eleve_id, etablissement_id, nationalite) VALUES (?, ?, 'Malienne'), (?, ?, 'Guinéenne')", awa, UNIVERSITE, doublon, UNIVERSITE);
        deposer("Passeport", null);
        JsonNode reperes = lire(scolarite, get(DOUBLONS));
        assertThat(reperes.get("ressemblances")).hasSize(1);
        assertThat(reperes.at("/ressemblances/0/raisons/0").asText()).isEqualTo("Même nom et même date de naissance");

        appeler(scolarite, post(DOUBLONS), fusion("P-0001", "P-0001")).andExpect(status().isConflict());
        String id = creer(scolarite, "/doublons", fusion("P-0001", "P-0002")).get("id").asText();
        appeler(scolarite, post(DOUBLONS), fusion("P-0002", "P-0001")).andExpect(status().isConflict());
        assertThat(lire(scolarite, get(DOUBLONS)).get("ressemblances")).isEmpty();
        appeler(scolarite, post(DOUBLONS + "/" + id + "/valider"), null).andExpect(status().isForbidden());
        appeler(direction, post(DOUBLONS + "/" + id + "/valider"), null).andExpect(status().isOk());

        assertThat(eleveDe(inscription)).isEqualTo(awa);
        JsonNode reuni = lire(scolarite, get(DOSSIERS + "/" + awa));
        assertThat(reuni.get("inscriptions")).hasSize(2);
        assertThat(reuni.at("/anciensMatricules/0").asText()).isEqualTo("P-0002");
        assertThat(reuni.at("/identite/telephone").asText()).isEqualTo("70112233");
        assertThat(reuni.at("/identite/nationalite").asText()).isEqualTo("Malienne");
        // L'ancien matricule mène au dossier gardé.
        assertThat(lire(scolarite, get(DOSSIERS).param("q", "P-0002")).get("dossiers").findValuesAsText("matricule")).containsExactly("P-0001");
        appeler(scolarite, get(DOSSIERS + "/" + doublon), null).andExpect(status().isNotFound());

        appeler(direction, post(DOUBLONS + "/" + id + "/separer"), Map.of("motif", "Deux homonymes")).andExpect(status().isOk());
        assertThat(eleveDe(inscription)).isEqualTo(doublon);
        assertThat(eleve("P-0001")).isEqualTo(awa);
        assertThat(eleveDe(inscriptionAwa)).isEqualTo(awa);
        assertThat(lire(scolarite, get(DOSSIERS + "/" + doublon)).at("/identite/telephone").asText()).isEqualTo("70112233");
        assertThat(lire(scolarite, get(DOSSIERS + "/" + doublon)).at("/identite/nationalite").asText()).isEqualTo("Guinéenne");
        assertThat(lire(scolarite, get(DOSSIERS + "/" + awa)).at("/identite/telephone").isNull()).isTrue();
        appeler(direction, post(DOUBLONS + "/" + id + "/separer"), Map.of("motif", "Encore")).andExpect(status().isConflict());
    }

    @Test
    void uneFusionDouteuseEstRefusee() throws Exception {
        UUID doublon = eleveDe(etudiant("P-0002", "Diallo", "Awa", null));
        // Même formation, même année : deux inscriptions vivantes ne peuvent pas tenir dans un dossier.
        appeler(scolarite, post(DOUBLONS), fusion("P-0001", "P-0002")).andExpect(status().isConflict());
        jdbc.update("UPDATE univ_inscription SET statut = 'ANNULEE' WHERE eleve_id = ?", doublon);
        String id = creer(scolarite, "/doublons", fusion("P-0002", "P-0001")).get("id").asText();
        appeler(direction, post(DOUBLONS + "/" + id + "/refuser"), Map.of("motif", "Homonymes")).andExpect(status().isOk());
        assertThat(lire(scolarite, get(DOUBLONS)).get("ressemblances")).isEmpty();
        appeler(direction, post(DOUBLONS + "/" + id + "/valider"), null).andExpect(status().isConflict());

        // Seul le double a un compte : il passe au dossier gardé, et revient à la séparation.
        id = creer(scolarite, "/doublons", fusion("P-0002", "P-0001")).get("id").asText();
        appeler(direction, post(DOUBLONS + "/" + id + "/valider"), null).andExpect(status().isOk());
        assertThat(compteDe(doublon)).isEqualTo(compteAwa);
        assertThat(lire(jetonDe("awa.planning"), get("/api/eleves/moi")).get("matricule").asText()).isEqualTo("P-0002");
        appeler(direction, post(DOUBLONS + "/" + id + "/separer"), Map.of("motif", "Erreur")).andExpect(status().isOk());
        assertThat(compteDe(doublon)).isNull();
        assertThat(compteDe(awa)).isEqualTo(compteAwa);
    }

    /** Une table ajoutée plus tard et reliée à un étudiant doit suivre la fusion. */
    @Test
    void chaqueTableDUnEtudiantSuitLaFusion() throws Exception {
        Class<?> reunion = Class.forName("com.gestionscolaire.universite.service.ReunionDossiers");
        var tables = reunion.getDeclaredField("TABLES");
        var exclues = reunion.getDeclaredField("NON_DEPLACEES");
        tables.setAccessible(true);
        exclues.setAccessible(true);
        List<String> connues = new java.util.ArrayList<>(((Map<?, ?>) tables.get(null)).keySet().stream().map(Object::toString).toList());
        ((List<?>) exclues.get(null)).forEach(t -> connues.add(t.toString()));
        assertThat(jdbc.queryForList("SELECT table_name FROM information_schema.columns WHERE table_schema = 'public' AND table_name LIKE 'univ\\_%' AND column_name = 'eleve_id' "
                + "AND table_name <> 'univ_localisation'", String.class)).containsExactlyInAnyOrderElementsOf(connues);
    }

    // --- Archivage ---

    @Test
    void lArchivageEffaceLesDonneesEtGardeLesResultats() throws Exception {
        garant("pere.awa", inscriptionAwa, true, true, true);
        contacts("70112233", "awa@test.ml", "Kayes").andExpect(status().isOk());
        deposer("Passeport", JOUR.plusDays(3));
        creer(direction, "/sanctions", sanction("BLAME", null, null));
        String chemin = jdbc.queryForObject("SELECT fichier FROM univ_piece_etudiant WHERE eleve_id = ?", String.class, awa);
        assertThat(Files.exists(storageService.resoudre(chemin))).isTrue();
        appeler(scolarite, get(ARCHIVES), null).andExpect(status().isForbidden());
        assertThat(lire(direction, get(ARCHIVES)).get("echus")).isEmpty();
        appeler(direction, post(ARCHIVES), Map.of("eleveIds", List.of(awa))).andExpect(status().isConflict());

        vieillir(JOUR.minusYears(10).plusDays(1));
        assertThat(lire(direction, get(ARCHIVES)).get("echus")).isEmpty();
        vieillir(JOUR.minusYears(10));
        assertThat(lire(direction, get(ARCHIVES)).get("echus").findValuesAsText("matricule")).containsExactly("P-0001");
        JsonNode apres = lireCorps(appeler(direction, post(ARCHIVES), Map.of("eleveIds", List.of(awa))).andExpect(status().isOk()));
        assertThat(apres.get("echus")).isEmpty();
        assertThat(apres.get("archives")).hasSize(1);
        assertThat(Files.exists(storageService.resoudre(chemin))).isFalse();
        for (String table : List.of("univ_piece_etudiant", "univ_sanction", "univ_coordonnees", "univ_garant", "univ_message")) {
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE eleve_id = ?", Integer.class, awa)).as(table).isZero();
        }
        assertThat(jdbc.queryForList("SELECT login FROM utilisateur WHERE login IN ('awa.planning', 'pere.awa') AND NOT statut_actif AND email IS NULL", String.class)).hasSize(2);

        // Identité, inscriptions et résultats restent consultables, mais rien ne change plus.
        JsonNode dossier = lire(scolarite, get(DOSSIERS + "/" + awa));
        assertThat(dossier.at("/identite/nom").asText()).isEqualTo("Diallo");
        assertThat(dossier.at("/identite/adresse").isNull()).isTrue();
        assertThat(dossier.get("inscriptions")).hasSize(1);
        appeler(scolarite, get(DOSSIERS + "/" + awa + "/resultats"), null).andExpect(status().isOk());
        contacts("70112233", null, null).andExpect(status().isConflict());
        assertThat(lire(scolarite, get(DOSSIERS)).get("dossiers")).isEmpty();
        assertThat(lire(scolarite, get(DOSSIERS).param("etat", "ARCHIVE")).get("dossiers")).hasSize(1);
        appeler(direction, delete(ARCHIVES + "/" + awa), null).andExpect(status().isNoContent());
        contacts("70112233", null, null).andExpect(status().isOk());
        appeler(scolarite, post(DOSSIERS + "/" + awa + "/compte"), Map.of("email", "awa@test.ml")).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT statut_actif FROM utilisateur WHERE id = ?", Boolean.class, compteAwa)).isTrue();
        jdbc.update("DELETE FROM token_reinitialisation_mot_de_passe WHERE utilisateur_id = ?", compteAwa);
    }

    // --- Aides ---

    private UUID eleve(String matricule) {
        return jdbc.queryForObject("SELECT id FROM eleve WHERE matricule = ? AND etablissement_id = ? AND NOT supprime", UUID.class, matricule, UNIVERSITE);
    }

    private UUID eleveDe(UUID inscription) {
        return jdbc.queryForObject("SELECT eleve_id FROM univ_inscription WHERE id = ?", UUID.class, inscription);
    }

    private UUID compteDe(UUID eleve) {
        return jdbc.queryForObject("SELECT utilisateur_id FROM eleve WHERE id = ?", UUID.class, eleve);
    }

    private void retirerCompte(UUID eleve) {
        UUID compte = compteDe(eleve);
        jdbc.update("UPDATE eleve SET utilisateur_id = NULL WHERE id = ?", eleve);
        jdbc.update("DELETE FROM token_reinitialisation_mot_de_passe WHERE utilisateur_id = ?", compte);
        jdbc.update("DELETE FROM utilisateur WHERE id = ?", compte);
    }

    /** Déplace l'inscription dans une autre formation. */
    private UUID autreFormation(UUID inscription) {
        UUID autre = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_formation SELECT (jsonb_populate_record(f, jsonb_build_object('id', CAST(? AS text), 'code', 'LGEST', 'intitule', 'Licence LGEST'))).* FROM univ_formation f WHERE f.id = ?", autre.toString(), formation);
        jdbc.update("DELETE FROM univ_groupe_membre WHERE inscription_id = ?", inscription);
        jdbc.update("UPDATE univ_inscription SET formation_id = ? WHERE id = ?", autre, inscription);
        return inscription;
    }

    /** Fait finir la seule année d'Awa ce jour-là. */
    private void vieillir(LocalDate fin) {
        jdbc.update("UPDATE eleve SET date_inscription_initiale = ? WHERE id = ?", fin.minusYears(1), awa);
        jdbc.update("UPDATE annee_scolaire SET date_debut = ?, date_fin = ? WHERE id = ?", fin.minusDays(330), fin, annee);
    }

    private int rappels() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM notification_interne WHERE destinataire_utilisateur_id = ? AND titre = 'Pièce à renouveler'", Integer.class, compteAwa);
    }

    private int lectures() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM journal_audit WHERE action = 'CONSULTATION_SANCTIONS' AND etablissement_id = ?", Integer.class, UNIVERSITE);
    }

    private ResultActions contacts(String telephone, String email, String adresse) throws Exception {
        Map<String, Object> dto = new HashMap<>();
        dto.put("telephone", telephone);
        dto.put("email", email);
        dto.put("adresse", adresse);
        return appeler(scolarite, put(DOSSIERS + "/" + awa + "/contacts"), dto);
    }

    private static Map<String, Object> identite(String nom, String piece) {
        Map<String, Object> dto = new HashMap<>(Map.of("nom", nom, "prenom", "Awa", "dateNaissance", "2004-05-06", "sexe", "F", "motif", "Jugement rectificatif"));
        dto.put("pieceId", piece);
        return dto;
    }

    private static Map<String, Object> reglage(boolean piece, int alerte, int conservation) {
        return Map.of("pieceIdentite", piece, "alerteJours", alerte, "conservationAnnees", conservation);
    }

    private static Map<String, Object> fusion(String garde, String doublon) {
        return Map.of("gardeMatricule", garde, "doubleMatricule", doublon, "motif", "Inscrite deux fois");
    }

    private Map<String, Object> sanction(String type, LocalDate debut, LocalDate fin) {
        Map<String, Object> dto = new HashMap<>(Map.of("eleveId", awa, "type", type, "instance", "Conseil de discipline", "decideeLe", JOUR.toString(), "faits", "Fraude à l'examen", "decision", "Sanction prononcée"));
        dto.put("debut", debut == null ? null : debut.toString());
        dto.put("fin", fin == null ? null : fin.toString());
        return dto;
    }

    private JsonNode deposer(String libelle, LocalDate jusquAu) throws Exception {
        return lireCorps(envoyer(DOSSIERS + "/" + awa + "/pieces", PDF, jusquAu == null ? Map.of("libelle", libelle) : Map.of("libelle", libelle, "jusquAu", jusquAu.toString()), scolarite).andExpect(status().isCreated()));
    }

    private ResultActions envoyer(String adresse, byte[] contenu, Map<String, String> champs, String jeton) throws Exception {
        MockMultipartHttpServletRequestBuilder requete = multipart(adresse);
        requete.file(new MockMultipartFile("fichier", "piece.pdf", "application/pdf", contenu));
        champs.forEach(requete::param);
        requete.header("Authorization", jeton);
        return mockMvc.perform(requete);
    }
}
