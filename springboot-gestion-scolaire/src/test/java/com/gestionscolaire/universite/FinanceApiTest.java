package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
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

/** Frais et paiements de l'université (EF-FIN-01 à 12, RG-FIN-01 à 08). Awa doit 50 000 FCFA, dont 20 000 au minimum. */
@Tag("universite")
class FinanceApiTest extends PlanningTestBase {

    private static final String FINANCES = API + "/finances";
    private static final byte[] PDF = "%PDF-1.4 test".getBytes();

    private final UUID compteDeux = UUID.randomUUID();
    /** Deuxième personne de la direction : valide et annule ce que la première a saisi. */
    private String direction2;
    private String awa;
    private String url;

    @BeforeEach
    void preparerFinances() throws Exception {
        jdbc.update("INSERT INTO utilisateur (id, etablissement_id, nom, prenom, login, mot_de_passe_hash, role, statut_actif, date_creation) "
                + "VALUES (?, ?, 'Sow', 'Binta', 'direction2.univc', ?, 'ADMINISTRATEUR', true, now())", compteDeux, UNIVERSITE, MOT_DE_PASSE);
        direction2 = jetonDe("direction2.univc");
        awa = jetonDe("awa.planning");
        url = API + "/inscriptions/" + inscriptionAwa;
    }

    @AfterEach
    void retirerFinances() {
        for (String table : new String[]{"univ_relance", "univ_remise", "univ_versement", "univ_caisse", "notification_interne"}) {
            jdbc.update("DELETE FROM " + table + " WHERE etablissement_id = ?", UNIVERSITE);
        }
        jdbc.update("DELETE FROM refresh_token WHERE utilisateur_id = ?", compteDeux);
        jdbc.update("DELETE FROM journal_audit WHERE utilisateur_id = ?", compteDeux);
        jdbc.update("DELETE FROM utilisateur WHERE id = ?", compteDeux);
    }

    // --- Versements (EF-FIN-03, 04, 07) ---

    @Test
    void unPaiementImpossibleEstRefuseParLeServeur() throws Exception {
        ouvrirCaisse(scolarite, 0);
        verser(scolarite, 0, "ESPECES", null, null, false, 400);
        verser(scolarite, -500, "ESPECES", null, null, false, 400);
        verser(scolarite, 60000, "ESPECES", null, null, false, 409);
        verser(scolarite, 1000, "VIREMENT", "V1", JOUR.plusDays(1), false, 409);
        verser(scolarite, 1000, "VIREMENT", "V1", JOUR.minusYears(2), false, 409);
        verser(scolarite, 1000, "ESPECES", null, JOUR.minusDays(1), false, 409);
        verser(scolarite, 1000, "CHEQUE", " ", null, false, 409);
        verser(scolarite, 1000, "AVANCE", "x", null, false, 409);
        verser(responsable, 1000, "ESPECES", null, null, false, 403);
        assertThat(lire(scolarite, get(url)).at("/compte/verse").asLong()).isZero();

        JsonNode apres = verser(scolarite, 1000, "VIREMENT", "V1", JOUR.minusDays(3), false, 201);
        assertThat(apres.at("/versements/0/dateOperation").asText()).isEqualTo(JOUR.minusDays(3).toString());
        assertThat(apres.at("/compte/reste").asLong()).isEqualTo(49000);
    }

    /** Le super admin voit les totaux de chaque université ; personne d'autre n'y accède. */
    @Test
    void leSuperAdminVoitLesChiffresDeLUniversite() throws Exception {
        verser(scolarite, 30000, "VIREMENT", "V1", null, false, 201);
        verser(direction, 4000, "VIREMENT", "V2", null, false, 201);
        annuler(direction2, lire(scolarite, get(url)).at("/versements/1/id").asText(), 200);
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO utilisateur (id, nom, prenom, login, mot_de_passe_hash, role, statut_actif, date_creation) "
                + "VALUES (?, 'Super', 'Admin', 'super.univc', ?, 'SUPER_ADMIN', true, now())", id, MOT_DE_PASSE);
        try {
            String chemin = "/api/statistiques/plateforme/universites";
            JsonNode fiche = null;
            for (JsonNode f : lire(jetonDe("super.univc"), get(chemin))) {
                fiche = f.get("id").asText().equals(UNIVERSITE.toString()) ? f : fiche;
            }
            assertThat(fiche).isNotNull();
            assertThat(fiche.has("verse")).as("l'argent d'une université ne regarde qu'elle").isFalse();
            assertThat(fiche.get("etudiants").asLong()).isEqualTo(jdbc.queryForObject(
                    "SELECT count(DISTINCT eleve_id) FROM univ_inscription WHERE etablissement_id = ? AND statut = 'VALIDEE'", Long.class, UNIVERSITE));
            assertThat(fiche.get("facultes").asLong()).isEqualTo(1);
            assertThat(fiche.get("formations").asLong()).isPositive();
            for (String jeton : new String[]{direction, scolarite, awa}) {
                appeler(jeton, get(chemin), null).andExpect(status().isForbidden());
            }
        } finally {
            for (String table : new String[]{"refresh_token", "journal_audit"}) {
                jdbc.update("DELETE FROM " + table + " WHERE utilisateur_id = ?", id);
            }
            jdbc.update("DELETE FROM utilisateur WHERE id = ?", id);
        }
    }

    @Test
    void unPaiementMobileNeCompteQuUneFois() throws Exception {
        verser(scolarite, 1000, "MOBILE_MONEY", "OM-77 81", null, false, 201);
        assertThat(message(verser(scolarite, 1000, "MOBILE_MONEY", "om7781", null, false, 409))).contains("déjà enregistré");
        // Annulé, il peut être ressaisi correctement.
        jdbc.update("UPDATE univ_inscription SET statut = 'EN_ATTENTE' WHERE id = ?", inscriptionAwa);
        annuler(direction, lire(scolarite, get(url)).at("/versements/0/id").asText(), 200);
        verser(scolarite, 1500, "MOBILE_MONEY", "OM7781", null, false, 201);
    }

    @Test
    void uneAnnulationEstUneEcritureInverseFaiteParUneAutrePersonne() throws Exception {
        ouvrirCaisse(direction, 0);
        verser(direction, 30000, "ESPECES", null, null, false, 201);
        JsonNode paye = verser(direction, 10000, "ESPECES", null, null, false, 201);
        String second = paye.at("/versements/1/id").asText();
        annuler(scolarite, second, 403);
        assertThat(message(annuler(direction, second, 409))).contains("une autre personne");
        JsonNode apres = annuler(direction2, second, 200);
        annuler(direction2, second, 409);
        annuler(direction2, apres.at("/versements/2/id").asText(), 409);

        assertThat(apres.at("/compte/verse").asLong()).isEqualTo(30000);
        assertThat(apres.get("versements")).hasSize(3);
        assertThat(apres.at("/versements/1/annulation").asText()).isEqualTo("Erreur");
        assertThat(apres.at("/versements/2/numero").asText()).startsWith("A-");
        assertThat(apres.at("/versements/2/type").asText()).isEqualTo("ANNULATION");
        // L'inscription validée ne descend pas sous son minimum.
        assertThat(message(annuler(direction2, paye.at("/versements/0/id").asText(), 409))).contains("minimum");
        // Le reçu annulé reste lisible, avec la mention.
        assertThat(texte(scolarite, url + "/versements/" + second + "/recu")).contains("ANNULÉ").contains("Erreur");
    }

    @Test
    void leRecuSeVerifieEtSaReimpressionEstUnDuplicata() throws Exception {
        String id = verser(scolarite, 25000, "VIREMENT", "BDM-1", null, false, 201).at("/versements/0/id").asText();
        String recu = url + "/versements/" + id + "/recu";
        assertThat(texte(scolarite, recu)).contains("25 000 FCFA").contains("Fanta Coulibaly").doesNotContain("DUPLICATA");
        assertThat(texte(scolarite, recu)).contains("DUPLICATA");
        String code = jdbc.queryForObject("SELECT code FROM univ_versement WHERE id = ?", String.class, UUID.fromString(id));
        JsonNode public1 = lire(null, get("/api/public/recus/" + code));
        assertThat(public1.get("valide").asBoolean()).isTrue();
        assertThat(public1.get("montant").asLong()).isEqualTo(25000);
        jdbc.update("UPDATE univ_inscription SET statut = 'EN_ATTENTE' WHERE id = ?", inscriptionAwa);
        annuler(direction, id, 200);
        assertThat(lire(null, get("/api/public/recus/" + code)).get("valide").asBoolean()).isFalse();
        appeler(null, get("/api/public/recus/AAAA-BBBB-CCCC"), null).andExpect(status().isNotFound());
        assertThat(texte(scolarite, url + "/releve-compte")).contains("RELEVÉ DE COMPTE").contains("Annulation : Erreur");
    }

    @Test
    void uneAvanceSeDeclarePuisSeReporte() throws Exception {
        assertThat(message(verser(scolarite, 70000, "CHEQUE", "CH1", null, false, 409))).contains("Déclarez une avance");
        JsonNode avance = verser(scolarite, 70000, "CHEQUE", "CH1", null, true, 201);
        assertThat(avance.at("/compte/avance").asLong()).isEqualTo(20000);
        appeler(scolarite, post(url + "/avance"), null).andExpect(status().isConflict());

        UUID suivante = autreInscription(30000);
        String autre = API + "/inscriptions/" + suivante;
        assertThat(lire(scolarite, get(autre)).get("avanceAilleurs").asLong()).isEqualTo(20000);
        JsonNode apres = lire(scolarite, post(autre + "/avance"));
        assertThat(apres.at("/compte/reste").asLong()).isEqualTo(10000);
        assertThat(lire(scolarite, get(url)).at("/compte/avance").asLong()).isZero();
        appeler(scolarite, post(autre + "/avance"), null).andExpect(status().isConflict());
        // L'argent reporté ne peut plus être annulé à sa source, et n'est encaissé qu'une fois.
        jdbc.update("UPDATE univ_inscription SET statut = 'EN_ATTENTE' WHERE id = ?", inscriptionAwa);
        assertThat(message(annuler(direction, avance.at("/versements/0/id").asText(), 409))).contains("reportée");
        assertThat(lire(scolarite, get(FINANCES + "/encaissements").param("debut", JOUR.toString()).param("fin", JOUR.toString())).get("encaisse").asLong()).isEqualTo(70000);
    }

    @Test
    void uneDetteSeRegleApresLaClotureEtUneInscriptionAnnuleeLibereLArgent() throws Exception {
        jdbc.update("UPDATE univ_annee SET etat = 'CLOTUREE' WHERE annee_id = ?", annee);
        verser(scolarite, 20000, "VIREMENT", "B1", null, false, 201);
        jdbc.update("UPDATE univ_annee SET etat = 'OUVERTE' WHERE annee_id = ?", annee);
        lire(direction, post(url + "/annuler").contentType("application/json").content("{\"motif\":\"Désistement\"}"));
        JsonNode annulee = lire(scolarite, get(url));
        assertThat(annulee.at("/compte/reste").asLong()).isZero();
        assertThat(annulee.at("/compte/avance").asLong()).isEqualTo(20000);
        verser(scolarite, 1000, "VIREMENT", "B2", null, true, 409);
    }

    // --- Grille et statuts (EF-FIN-01) ---

    @Test
    void uneGrilleUtiliseeEstRemplaceeEtNonModifiee() throws Exception {
        tarif("Normal", 50000, 20000, 200);
        tarif("Normal", 80000, 20000, 200);
        assertThat(jdbc.queryForList("SELECT montant FROM univ_tarif WHERE annee_id = ? ORDER BY montant", Long.class, annee)).containsExactly(50000L, 80000L);
        JsonNode grille = lire(scolarite, get(API + "/annees/" + annee + "/tarifs"));
        assertThat(grille).hasSize(1);
        assertThat(grille.at("/0/montant").asLong()).isEqualTo(80000);
        assertThat(lire(scolarite, get(url)).at("/compte/frais").asLong()).isEqualTo(50000);
    }

    @Test
    void chaqueStatutASesFrais() throws Exception {
        tarif("Étranger", 90000, 40000, 409);
        regler(Map.of("statuts", List.of("Étranger", "étranger", " Professionnel ")), 200);
        assertThat(lire(scolarite, get(FINANCES + "/reglage")).get("statuts").toString()).isEqualTo("[\"Normal\",\"Étranger\",\"Professionnel\"]");
        tarif("Étranger", 90000, 40000, 200);
        appeler(scolarite, put(url + "/statut-frais"), Map.of("statut", "Étranger")).andExpect(status().isConflict()); // validée : direction seulement
        appeler(direction, put(url + "/statut-frais"), Map.of("statut", "Professionnel")).andExpect(status().isConflict()); // frais non fixés
        JsonNode change = objectMapper.readTree(appeler(direction, put(url + "/statut-frais"), Map.of("statut", "étranger")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());
        assertThat(change.at("/compte/du").asLong()).isEqualTo(90000);
        assertThat(change.get("statutTarif").asText()).isEqualTo("Étranger");
    }

    // --- Échéancier (EF-FIN-02) ---

    @Test
    void lEcheancierSuitLAnneeOuLEtudiant() throws Exception {
        LocalDate passee = JOUR.minusDays(10);
        LocalDate future = JOUR.plusDays(30);
        tranches(List.of(tranche(passee, 40), tranche(future, 50)), 409);
        tranches(List.of(tranche(passee, 50), tranche(passee, 50)), 409);
        tranches(List.of(tranche(passee, 40), tranche(JOUR.plusYears(3), 60)), 409);
        tranches(List.of(tranche(passee, 40), tranche(future, 60)), 200);
        JsonNode commun = lire(scolarite, get(url));
        assertThat(commun.at("/echeances/0/montant").asLong()).isEqualTo(20000);
        assertThat(commun.at("/compte/retard").asLong()).isEqualTo(20000);
        assertThat(commun.get("echeancierPersonnel").asBoolean()).isFalse();

        appeler(scolarite, put(url + "/echeancier"), Map.of("echeances", List.of(echeance(future, 49999)))).andExpect(status().isConflict());
        appeler(scolarite, put(url + "/echeancier"), Map.of("echeances", List.of(echeance(future, 10000), echeance(future.plusDays(30), 40000)))).andExpect(status().isOk());
        JsonNode sien = lire(scolarite, get(url));
        assertThat(sien.at("/compte/retard").asLong()).isZero();
        assertThat(sien.get("echeancierPersonnel").asBoolean()).isTrue();
        assertThat(lire(scolarite, delete(url + "/echeancier")).at("/compte/retard").asLong()).isEqualTo(20000);
    }

    // --- Bourses et remises (EF-FIN-08) ---

    @Test
    void uneAideEstSaisieParUnePersonneEtValideeParUneAutre() throws Exception {
        aide(scolarite, "BOURSE", "50", null, "CENOU", false, 409); // sans décision
        aide(scolarite, "BOURSE", "50", null, null, true, 409);
        aide(scolarite, "BOURSE", "50", "1000", "CENOU", true, 409);
        aide(scolarite, "REMISE", null, "60000", null, true, 409);
        String id = aide(direction, "BOURSE", "50", null, "CENOU", true, 201).get("id").asText();
        assertThat(lire(scolarite, get(url)).at("/compte/remises").asLong()).isZero();
        appeler(scolarite, post(FINANCES + "/remises/" + id + "/valider"), null).andExpect(status().isForbidden());
        appeler(direction, post(FINANCES + "/remises/" + id + "/valider"), null).andExpect(status().isConflict());
        assertThat(lire(direction2, post(FINANCES + "/remises/" + id + "/valider")).get("decideePar").asText()).isEqualTo("Binta Sow");

        JsonNode aide = lire(scolarite, get(url));
        assertThat(aide.at("/compte/du").asLong()).isEqualTo(25000);
        // Deux aides ne dépassent jamais les frais.
        aide(scolarite, "REMISE", "60", null, null, true, 409);
        String seconde = aide(scolarite, "EXONERATION", null, "20000", null, true, 201).get("id").asText();
        lire(direction, post(FINANCES + "/remises/" + seconde + "/valider"));
        // Le minimum à verser ne dépasse pas ce qui reste dû.
        assertThat(lire(scolarite, get(url)).get("minimum").asLong()).isEqualTo(5000);
        appeler(direction, put(url + "/statut-frais"), Map.of("statut", "Normal")).andExpect(status().isOk());

        appeler(direction, post(FINANCES + "/remises/" + id + "/annuler"), Map.of("motif", "Bourse retirée")).andExpect(status().isOk());
        assertThat(lire(scolarite, get(url)).at("/compte/du").asLong()).isEqualTo(30000);
        assertThat(lire(scolarite, get(FINANCES + "/remises").param("annee", annee.toString()))).hasSize(2);
        appeler(scolarite, get(FINANCES + "/remises/" + id + "/decision"), null).andExpect(status().isOk());
        appeler(responsable, get(FINANCES + "/remises/" + id + "/decision"), null).andExpect(status().isForbidden());
    }

    // --- Caisse (EF-FIN-09) ---

    @Test
    void laCaisseSeCompteEtNeSeRouvrePas() throws Exception {
        assertThat(message(verser(scolarite, 5000, "ESPECES", null, null, false, 409))).contains("Ouvrez votre caisse");
        ouvrirCaisse(scolarite, 10000);
        appeler(scolarite, post(FINANCES + "/caisse"), Map.of("fond", 0)).andExpect(status().isConflict());
        String versement = verser(scolarite, 5000, "ESPECES", null, null, false, 201).at("/versements/0/id").asText();
        verser(scolarite, 7000, "ESPECES", null, null, false, 201);
        verser(scolarite, 9000, "VIREMENT", "B1", null, false, 201);
        jdbc.update("UPDATE univ_inscription SET statut = 'EN_ATTENTE' WHERE id = ?", inscriptionAwa);
        annuler(direction, versement, 200);

        JsonNode caisse = lire(scolarite, get(FINANCES + "/caisse")).at("/ouverte/caisse");
        assertThat(caisse.get("attendu").asLong()).isEqualTo(17000);
        String fermer = FINANCES + "/caisses/" + caisse.get("id").asText() + "/fermer";
        assertThat(message(json(appeler(scolarite, post(fermer), Map.of("compte", 16000)).andExpect(status().isConflict())))).contains("-1 000 FCFA");
        JsonNode fermee = json(appeler(scolarite, post(fermer), Map.of("compte", 16000, "explication", "Billet manquant")).andExpect(status().isOk())).get("caisse");
        assertThat(fermee.get("ecart").asLong()).isEqualTo(-1000);
        appeler(scolarite, post(fermer), Map.of("compte", 17000)).andExpect(status().isConflict());
        appeler(scolarite, post(FINANCES + "/caisse"), Map.of("fond", 0)).andExpect(status().isConflict());
        verser(scolarite, 1000, "ESPECES", null, null, false, 409);

        // Une annulation faite après la fermeture ne touche plus la caisse.
        annuler(direction, lire(scolarite, get(url)).at("/versements/1/id").asText(), 200);
        assertThat(lire(direction, get(FINANCES + "/caisses/" + caisse.get("id").asText())).at("/caisse/attendu").asLong()).isEqualTo(17000);
        assertThat(texte(scolarite, FINANCES + "/caisses/" + caisse.get("id").asText() + "/pdf")).contains("Billet manquant").contains("17 000 FCFA");

        // Chacun voit les siennes, la direction toutes.
        ouvrirCaisse(direction, 0);
        assertThat(lire(scolarite, periode(get(FINANCES + "/caisses")))).hasSize(1);
        assertThat(lire(direction, periode(get(FINANCES + "/caisses")))).hasSize(2);
        String autre = lire(direction, get(FINANCES + "/caisse")).at("/ouverte/caisse/id").asText();
        appeler(scolarite, get(FINANCES + "/caisses/" + autre), null).andExpect(status().isNotFound());
    }

    @Test
    void uneCaisseOublieeLaVeilleSeFermeDAbord() throws Exception {
        ouvrirCaisse(scolarite, 0);
        jdbc.update("UPDATE univ_caisse SET jour = jour - 1");
        assertThat(message(verser(scolarite, 5000, "ESPECES", null, null, false, 409))).contains("Fermez d'abord");
        appeler(scolarite, post(FINANCES + "/caisse"), Map.of("fond", 0)).andExpect(status().isConflict());
        regler(Map.of("caisseExigee", false), 200);
        verser(scolarite, 5000, "ESPECES", null, null, false, 201);
    }

    // --- Rapprochement mobile (EF-FIN-10) ---

    @Test
    void leReleveMobileSeRapprocheSansDoublon() throws Exception {
        verser(scolarite, 5000, "MOBILE_MONEY", "OM-1", null, false, 201);
        verser(scolarite, 6000, "MOBILE_MONEY", "OM-2", null, false, 201);
        verser(scolarite, 2000, "MOBILE_MONEY", "OM-9", null, false, 201);
        String jour = JOUR.toString();
        byte[] releve = classeur(List.of("Référence", "Montant", "Date", "Téléphone", "Matricule"), List.of("OM1", "5000", jour, "", ""), List.of("OM-2", "6500", jour, "", ""),
                List.of("OM-3", "45000", jour, "76000001", "P-0001"), List.of("OM-4", "800", jour, "", ""), List.of("OM-5", "-3", jour, "", ""), List.of("OM-6", "10", JOUR.plusDays(2).toString(), "", ""));
        JsonNode rapport = importer(releve);
        assertThat(rapport.get("nouvelles").asInt()).isEqualTo(4);
        assertThat(rapport.get("rejets")).hasSize(2);
        assertThat(importer(releve).get("dejaConnues").asInt()).isEqualTo(4);

        JsonNode etat = lire(scolarite, get(FINANCES + "/mobiles"));
        assertThat(etat(etat, "OM1")).isEqualTo("RAPPROCHE");
        assertThat(etat(etat, "OM-2")).isEqualTo("ECART");
        assertThat(etat(etat, "OM-3")).isEqualTo("A_ATTRIBUER");
        assertThat(etat.at("/absents/0/reference").asText()).isEqualTo("OM-9");

        // Le relevé porte un matricule : l'encaissement va au compte d'Awa, le trop-perçu en avance.
        JsonNode apres = lire(scolarite, post(FINANCES + "/mobiles/attribuer"));
        assertThat(etat(apres, "OM-3")).isEqualTo("RAPPROCHE");
        assertThat(lire(scolarite, get(url)).at("/compte/avance").asLong()).isEqualTo(8000);
        appeler(scolarite, post(FINANCES + "/mobiles/attribuer"), null).andExpect(status().isConflict());

        String quatre = id(apres, "OM-4");
        appeler(scolarite, post(FINANCES + "/mobiles/" + quatre + "/attribuer"), Map.of("matricule", "INCONNU")).andExpect(status().isConflict());
        assertThat(etat(json(appeler(scolarite, post(FINANCES + "/mobiles/" + quatre + "/ecarter"), Map.of("motif", "Achat de carte")).andExpect(status().isOk())), "OM-4")).isEqualTo("ECARTE");
        assertThat(etat(lire(scolarite, post(FINANCES + "/mobiles/" + quatre + "/reprendre")), "OM-4")).isEqualTo("A_ATTRIBUER");
    }

    @Test
    void leReleveDeLaBanqueRetrouveLEtudiantDansLeMotifDuVirement() throws Exception {
        verser(scolarite, 5000, "VIREMENT", "VIR 100", null, false, 201);
        verser(scolarite, 7000, "CHEQUE", "CHQ-55", null, false, 201);
        verser(scolarite, 3000, "MOBILE_MONEY", "OM-1", null, false, 201);
        String jour = JOUR.toString();
        byte[] releve = classeur(List.of("Référence", "Montant", "Date", "Libellé"), List.of("VIR100", "5 000", jour, "VIREMENT"),
                List.of("VIR200", "10000", jour, "Frais scolarité p-0001 semestre 1"), List.of("VIR300", "-9000", jour, "Loyer"), List.of("VIR400", "2500", jour, "Don anonyme 2026"));
        assertThat(importer(releve, "BANQUE").get("nouvelles").asInt()).isEqualTo(3);
        assertThat(importer(releve, "BANQUE").get("dejaConnues").asInt()).isEqualTo(3);
        String banque = FINANCES + "/mobiles?canal=BANQUE";
        JsonNode etat = lire(scolarite, get(banque));
        assertThat(etat(etat, "VIR100")).isEqualTo("RAPPROCHE");
        assertThat(etat.at("/absents")).hasSize(1);
        assertThat(etat.at("/absents/0/reference").asText()).isEqualTo("CHQ-55");
        assertThat(lire(scolarite, get(FINANCES + "/mobiles")).get("lignes")).isEmpty();
        JsonNode apres = lire(scolarite, post(FINANCES + "/mobiles/attribuer?canal=BANQUE"));
        assertThat(etat(apres, "VIR200")).isEqualTo("RAPPROCHE");
        assertThat(etat(apres, "VIR400")).isEqualTo("A_ATTRIBUER");
        assertThat(jdbc.queryForObject("SELECT mode FROM univ_versement WHERE reference = 'VIR200'", String.class)).isEqualTo("VIREMENT");
        assertThat(message(json(appeler(scolarite, post(FINANCES + "/mobiles/" + id(apres, "VIR200") + "/attribuer"), Map.of("matricule", "P-0001"))
                .andExpect(status().isConflict())))).contains("déjà enregistré");
    }

    // --- Relances (EF-FIN-11) ---

    private static Map<String, Object> avec(Map<String, Object> modele, String texte) {
        Map<String, Object> complet = new java.util.HashMap<>(modele);
        complet.put("texte", texte);
        return complet;
    }

    @Test
    void lesRetardsSeRelancent() throws Exception {
        tranches(List.of(tranche(JOUR.minusDays(5), 100)), 200);
        UUID sansCompte = etudiant("P-0002", "Kone", "Issa", null);
        JsonNode situation = lire(scolarite, get(FINANCES + "/situation").param("annee", annee.toString()));
        assertThat(situation.at("/total/retard").asLong()).isEqualTo(100000);
        assertThat(situation.get("lignes")).hasSize(2);

        String modele = API + "/messagerie/modeles/RELANCE";
        Map<String, Object> texte = Map.of("parEmail", true, "parSms", false, "objet", "Frais", "texteSms", "Frais");
        appeler(direction, put(modele), avec(texte, "Bonjour {prenon}")).andExpect(status().isConflict());
        appeler(direction, put(modele), avec(texte, "{prenom} doit {retard} FCFA depuis le {echeance}.")).andExpect(status().isOk());
        JsonNode resultat = json(appeler(scolarite, post(FINANCES + "/relances"), Map.of("inscriptionIds", List.of(inscriptionAwa, sansCompte))).andExpect(status().isOk()));
        assertThat(resultat.get("envoyees").asInt()).isEqualTo(1);
        assertThat(resultat.get("sansContact").asInt()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT message FROM univ_relance", String.class)).startsWith("Awa doit 50 000 FCFA depuis le ");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notification_interne WHERE destinataire_utilisateur_id = ? AND lien_cible = '/espace-eleve/paiements'", Integer.class, compteAwa)).isEqualTo(1);
        appeler(scolarite, get(FINANCES + "/situation/export").param("annee", annee.toString()).param("retards", "true"), null).andExpect(status().isOk());

        verser(scolarite, 50000, "VIREMENT", "B1", null, false, 201);
        assertThat(json(appeler(scolarite, post(FINANCES + "/relances"), Map.of("inscriptionIds", List.of(inscriptionAwa)))).get("ignores").asInt()).isEqualTo(1);
    }

    // --- Export comptable (EF-FIN-12) ---

    @Test
    void leTotalExporteEstLeTotalEncaisse() throws Exception {
        regler(Map.of("compteVirement", "5211"), 200);
        verser(scolarite, 20000, "VIREMENT", "B1", null, false, 201);
        verser(scolarite, 10000, "MOBILE_MONEY", "OM-1", null, false, 201);
        String annule = verser(scolarite, 4000, "CHEQUE", "C;1", null, false, 201).at("/versements/2/id").asText();
        annuler(direction, annule, 200);

        JsonNode encaissements = lire(scolarite, periode(get(FINANCES + "/encaissements")));
        assertThat(encaissements.get("encaisse").asLong()).isEqualTo(30000);
        String csv = new String(appeler(scolarite, periode(get(FINANCES + "/encaissements/export")).param("csv", "true"), null).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(csv).contains(";5211;").contains("\"Frais, P-0001 Diallo Awa, réf. C;1\"");
        byte[] excel = appeler(scolarite, periode(get(FINANCES + "/encaissements/export")), null).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        try (XSSFWorkbook classeur = new XSSFWorkbook(new ByteArrayInputStream(excel))) {
            XSSFSheet feuille = classeur.getSheetAt(0);
            double tresorerie = 0;
            for (int i = 1; i < feuille.getLastRowNum(); i++) {
                if (!feuille.getRow(i).getCell(3).getStringCellValue().equals("411")) {
                    tresorerie += feuille.getRow(i).getCell(5).getNumericCellValue() - feuille.getRow(i).getCell(6).getNumericCellValue();
                }
            }
            assertThat(tresorerie).isEqualTo(30000);
            assertThat(feuille.getRow(feuille.getLastRowNum()).getCell(5).getNumericCellValue()).isEqualTo(feuille.getRow(feuille.getLastRowNum()).getCell(6).getNumericCellValue());
        }
    }

    // --- Droits et espace de l'étudiant (PR-20) ---

    @Test
    void lEtudiantVoitSonCompteEtLuiSeul() throws Exception {
        String id = verser(scolarite, 20000, "VIREMENT", "B1", null, false, 201).at("/versements/0/id").asText();
        JsonNode miens = lire(awa, get(API + "/mes-paiements"));
        assertThat(miens).hasSize(1);
        assertThat(miens.at("/0/compte/reste").asLong()).isEqualTo(30000);
        assertThat(texte(awa, API + "/mes-paiements/" + inscriptionAwa + "/" + id + "/recu")).contains("20 000 FCFA");
        UUID autre = etudiant("P-0002", "Kone", "Issa", null);
        appeler(awa, get(API + "/mes-paiements/" + autre + "/" + id + "/recu"), null).andExpect(status().isNotFound());
        for (String chemin : List.of("/finances/reglage", "/finances/mobiles", "/finances/caisse", "/inscriptions/" + inscriptionAwa)) {
            appeler(awa, get(API + chemin), null).andExpect(status().isForbidden());
            appeler(professeur(), get(API + chemin), null).andExpect(status().isForbidden());
        }
        appeler(scolarite, put(FINANCES + "/reglage"), reglage(Map.of())).andExpect(status().isForbidden());
        appeler(scolarite, get(API + "/mes-paiements"), null).andExpect(status().isForbidden());
        // Une autre école n'atteint pas ces données.
        String ecole = jetonDe("admin.lyceeb");
        appeler(ecole, get(url), null).andExpect(status().isNotFound());
    }

    // --- Aides ---

    private String professeur() throws Exception {
        return jetonDe("keita.planning");
    }

    private JsonNode verser(String jeton, long montant, String mode, String reference, LocalDate date, boolean avance, int attendu) throws Exception {
        Map<String, Object> corps = new HashMap<>(Map.of("montant", montant, "mode", mode, "avance", avance));
        corps.put("reference", reference);
        corps.put("date", date == null ? null : date.toString());
        return json(appeler(jeton, post(url + "/versements"), corps).andExpect(status().is(attendu)));
    }

    private JsonNode annuler(String jeton, String versement, int attendu) throws Exception {
        return json(appeler(jeton, post(url + "/versements/" + versement + "/annuler"), Map.of("motif", "Erreur")).andExpect(status().is(attendu)));
    }

    private JsonNode json(ResultActions reponse) throws Exception {
        // Un refus de validation ou de droit n'est pas écrit en UTF-8 : seul son code compte ici.
        var retour = reponse.andReturn().getResponse();
        return retour.getStatus() < 300 || retour.getStatus() == 409 ? objectMapper.readTree(retour.getContentAsByteArray()) : objectMapper.createObjectNode();
    }

    private static String message(JsonNode reponse) {
        return reponse.get("message").asText();
    }

    private String texte(String jeton, String chemin) throws Exception {
        byte[] pdf = appeler(jeton, get(chemin), null).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        try (PDDocument document = PDDocument.load(pdf)) {
            return new PDFTextStripper().getText(document);
        }
    }

    private void tarif(String statut, long montant, long minimum, int attendu) throws Exception {
        appeler(direction, put(API + "/annees/" + annee + "/tarifs"), Map.of("formationId", formation, "niveau", 1, "montant", montant, "minimum", minimum, "statut", statut))
                .andExpect(status().is(attendu));
    }

    private Map<String, Object> reglage(Map<String, Object> changements) throws Exception {
        @SuppressWarnings("unchecked")
        Map<String, Object> reglage = objectMapper.convertValue(lire(direction, get(FINANCES + "/reglage")), Map.class);
        reglage.putAll(changements);
        return reglage;
    }

    private void regler(Map<String, Object> changements, int attendu) throws Exception {
        appeler(direction, put(FINANCES + "/reglage"), reglage(changements)).andExpect(status().is(attendu));
    }

    private static Map<String, Object> tranche(LocalDate date, int part) {
        return Map.of("echeance", date.toString(), "part", part);
    }

    private static Map<String, Object> echeance(LocalDate date, long montant) {
        return Map.of("date", date.toString(), "montant", montant);
    }

    private void tranches(List<Map<String, Object>> tranches, int attendu) throws Exception {
        appeler(direction, put(FINANCES + "/tranches").param("annee", annee.toString()), Map.of("tranches", tranches)).andExpect(status().is(attendu));
    }

    private JsonNode aide(String jeton, String type, String pourcentage, String montant, String organisme, boolean decision, int attendu) throws Exception {
        MockMultipartHttpServletRequestBuilder requete = multipart(FINANCES + "/remises");
        if (decision) {
            requete.file(new MockMultipartFile("decision", "decision.pdf", "application/pdf", PDF));
        }
        requete.param("inscription", inscriptionAwa.toString()).param("type", type).param("motif", "Décision n° 12");
        for (String[] p : new String[][]{{"pourcentage", pourcentage}, {"montant", montant}, {"organisme", organisme}}) {
            if (p[1] != null) {
                requete.param(p[0], p[1]);
            }
        }
        return json(mockMvc.perform(requete.header("Authorization", jeton)).andExpect(status().is(attendu)));
    }

    private static MockHttpServletRequestBuilder periode(MockHttpServletRequestBuilder requete) {
        return requete.param("debut", JOUR.minusDays(1).toString()).param("fin", JOUR.toString());
    }

    private JsonNode importer(byte[] classeur) throws Exception {
        return importer(classeur, "MOBILE");
    }

    private JsonNode importer(byte[] classeur, String canal) throws Exception {
        return json(mockMvc.perform(multipart(FINANCES + "/mobiles").file(new MockMultipartFile("fichier", "releve.xlsx", "application/octet-stream", classeur))
                .param("canal", canal).header("Authorization", scolarite)).andExpect(status().isOk()));
    }

    @SafeVarargs
    private static byte[] classeur(List<String>... lignes) throws Exception {
        try (XSSFWorkbook classeur = new XSSFWorkbook(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            XSSFSheet feuille = classeur.createSheet();
            for (int i = 0; i < lignes.length; i++) {
                feuille.createRow(i);
                for (int j = 0; j < lignes[i].size(); j++) {
                    feuille.getRow(i).createCell(j).setCellValue(lignes[i].get(j));
                }
            }
            classeur.write(sortie);
            return sortie.toByteArray();
        }
    }

    private static JsonNode ligne(JsonNode rapprochement, String reference) {
        for (JsonNode ligne : rapprochement.get("lignes")) {
            if (ligne.get("reference").asText().equals(reference)) {
                return ligne;
            }
        }
        throw new AssertionError(reference);
    }

    private static String etat(JsonNode rapprochement, String reference) {
        return ligne(rapprochement, reference).get("etat").asText();
    }

    private static String id(JsonNode rapprochement, String reference) {
        return ligne(rapprochement, reference).get("id").asText();
    }

    /** Awa dans une seconde formation, pour qu'elle ait deux comptes. */
    private UUID autreInscription(long montant) {
        UUID autre = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_formation (id, etablissement_id, unite_id, code, intitule, diplome, nombre_semestres) SELECT ?, etablissement_id, unite_id, 'LGEST', 'Licence LGEST', "
                + "diplome, nombre_semestres FROM univ_formation WHERE id = ?", autre, formation);
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_inscription (id, etablissement_id, annee_id, formation_id, maquette_id, eleve_id, niveau, type, statut, date_inscription, montant, minimum) "
                + "SELECT ?, etablissement_id, annee_id, ?, maquette_id, eleve_id, 1, 'REPRISE', 'EN_ATTENTE', date_inscription, ?, 0 FROM univ_inscription WHERE id = ?", id, autre, montant, inscriptionAwa);
        return id;
    }
}
