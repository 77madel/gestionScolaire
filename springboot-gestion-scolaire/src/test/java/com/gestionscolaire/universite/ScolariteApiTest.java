package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Espace université, lot 2 : années et calendriers, frais, groupes, admissions et inscriptions. */
@Tag("universite")
class ScolariteApiTest extends UniversiteTestBase {

    private static final LocalDate JOUR = LocalDate.now();
    private static final byte[] PDF = "%PDF-1.4 test".getBytes();

    private String formation;

    @BeforeEach
    void creerFormation() throws Exception {
        formation = formation("LINFO", 4);
    }

    // --- Années (EF-STR-02, 03, 04) ---

    @Test
    void uneAnneeSansPeriodeNeSOuvrePas() throws Exception {
        String annee = annee(0);
        assertThat(lire(direction, get(API + "/annees/" + annee)).get("manques")).hasSize(4);
        appeler(direction, post(API + "/annees/" + annee + "/ouvrir"), null).andExpect(status().isConflict());

        calendrier(annee, "", 0);
        JsonNode detail = lire(direction, get(API + "/annees/" + annee));
        assertThat(detail.get("manques")).isEmpty();
        assertThat(detail.get("avertissements").toString()).contains("aucune maquette validée").contains("frais d'inscription");
        appeler(scolarite, post(API + "/annees/" + annee + "/ouvrir"), null).andExpect(status().isForbidden());
        assertThat(lire(direction, post(API + "/annees/" + annee + "/ouvrir")).at("/annee/etat").asText()).isEqualTo("OUVERTE");
    }

    @Test
    void uneAnneeQuiNaPasCommenceNeSOuvrePas() throws Exception {
        String future = annee(1);
        calendrier(future, "", 0);
        assertThat(lire(direction, get(API + "/annees/" + future)).get("manques").toString()).contains("ne s'ouvre pas avant cette date");
        appeler(direction, post(API + "/annees/" + future + "/ouvrir"), null).andExpect(status().isConflict());
        assertThat(lire(direction, get(API + "/annees/" + future)).at("/annee/etat").asText()).isEqualTo("PREPARATION");

        // Une année déjà ouverte ne peut pas non plus être repoussée dans le futur.
        String ouverte = anneeOuverte(0);
        LocalDate demain = JOUR.plusDays(1);
        appeler(direction, put(API + "/annees/" + ouverte), Map.of("libelle", debut(0).getYear() + "-" + (debut(0).getYear() + 1),
                "dateDebut", demain.toString(), "dateFin", demain.plusDays(300).toString())).andExpect(status().isConflict());
    }

    @Test
    void uneNaissanceOuUnDiplomeDansLeFuturSontRefuses() throws Exception {
        String url = API + "/campagnes/" + campagne(annee(0), 1, JOUR, JOUR, 5) + "/candidatures";
        for (Map<String, Object> erreur : List.<Map<String, Object>>of(Map.of("dateNaissance", JOUR.plusDays(1).toString()),
                Map.of("diplomeAnnee", JOUR.getYear() + 1))) {
            Map<String, Object> dossier = dossier("Diallo", "76000001");
            dossier.putAll(erreur);
            appeler(scolarite, post(url), dossier).andExpect(status().isConflict());
        }
    }

    @Test
    void uneAnneeNeDepassePasDouzeMois() throws Exception {
        Map<String, Object> saisie = new HashMap<>(Map.of("libelle", "2026-2027", "dateDebut", "2026-10-05", "dateFin", "2028-06-30"));
        appeler(scolarite, post(API + "/annees"), saisie).andExpect(status().isConflict());
        saisie.put("dateFin", "2027-10-05");
        appeler(scolarite, post(API + "/annees"), saisie).andExpect(status().isConflict());

        saisie.putAll(Map.of("dateDebut", "2027-10-05", "dateFin", "2028-06-30"));
        appeler(scolarite, post(API + "/annees"), saisie).andExpect(status().isConflict());
        saisie.put("dateDebut", "2026-10-05");

        // Une année déjà enregistrée avec ces dates ne s'ouvre pas, mais se corrige.
        saisie.put("dateFin", "2027-06-30");
        String id = creer(scolarite, "/annees", saisie).at("/annee/id").asText();
        jdbc.update("UPDATE annee_scolaire SET date_fin = '2028-06-30' WHERE id = ?", UUID.fromString(id));
        assertThat(lire(direction, get(API + "/annees/" + id)).get("manques").toString()).contains("plus de douze mois");
        appeler(scolarite, put(API + "/annees/" + id), saisie).andExpect(status().isOk());
        assertThat(lire(direction, get(API + "/annees/" + id)).get("manques").toString()).doesNotContain("plus de douze mois");
    }

    @Test
    void uneAnneeClotureeSeRouvre() throws Exception {
        String url = API + "/annees/" + anneeOuverte(0);
        lire(direction, post(url + "/cloturer"));
        assertThat(lire(direction, post(url + "/ouvrir")).at("/annee/etat").asText()).isEqualTo("OUVERTE");

        // Avec des dates à corriger, elle repasse en préparation : sinon elle resterait bloquée.
        lire(direction, post(url + "/cloturer"));
        UUID id = UUID.fromString(url.substring(url.lastIndexOf('/') + 1));
        jdbc.update("UPDATE annee_scolaire SET date_fin = ? WHERE id = ?", debut(1).plusDays(200), id);
        Map<String, Object> dates = Map.of("libelle", debut(0).getYear() + "-" + (debut(0).getYear() + 1),
                "dateDebut", debut(0).toString(), "dateFin", debut(0).plusDays(330).toString());
        appeler(direction, put(url), dates).andExpect(status().isConflict());
        assertThat(lire(direction, post(url + "/ouvrir")).at("/annee/etat").asText()).isEqualTo("PREPARATION");
        appeler(direction, put(url), dates).andExpect(status().isOk());
        assertThat(lire(direction, post(url + "/ouvrir")).at("/annee/etat").asText()).isEqualTo("OUVERTE");
    }

    @Test
    void lesDatesSeCorrigentMemeSiLeCalendrierDeborde() throws Exception {
        String url = API + "/annees/" + annee(0);
        String id = url.substring(url.lastIndexOf('/') + 1);
        calendrier(id, "", 0);
        Map<String, Object> courte = Map.of("libelle", debut(0).getYear() + "-" + (debut(0).getYear() + 1),
                "dateDebut", debut(0).toString(), "dateFin", debut(0).plusDays(220).toString());

        appeler(direction, put(url), courte).andExpect(status().isOk());
        assertThat(lire(direction, get(url)).get("manques").toString()).contains("rattrapage du semestre 2").doesNotContain("cours du semestre");
        appeler(direction, post(url + "/ouvrir"), null).andExpect(status().isConflict());

        // Une année ouverte garde un calendrier juste : le refus nomme la période.
        Map<String, Object> longue = new HashMap<>(courte);
        longue.put("dateFin", debut(0).plusDays(330).toString());
        appeler(direction, put(url), longue).andExpect(status().isOk());
        lire(direction, post(url + "/ouvrir"));
        String refus = appeler(direction, put(url), courte).andExpect(status().isConflict()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(refus).contains("rattrapage du semestre 2");
    }

    @Test
    void deuxAnneesRestentOuvertesEnsembleEtUneSeuleEstCourante() throws Exception {
        String ancienne = anneeOuverte(-1);
        String nouvelle = anneeOuverte(0);
        JsonNode annees = lire(direction, get(API + "/annees"));
        assertThat(annees.findValuesAsText("etat")).containsExactly("OUVERTE", "OUVERTE");
        assertThat(lire(direction, get(API + "/annees/" + ancienne)).at("/annee/courante").asBoolean()).isTrue();

        lire(direction, post(API + "/annees/" + nouvelle + "/courante"));
        JsonNode apres = lire(direction, get(API + "/annees/" + ancienne)).get("annee");
        assertThat(apres.get("courante").asBoolean()).isFalse();
        assertThat(apres.get("etat").asText()).isEqualTo("OUVERTE");
    }

    @Test
    void uneFormationPeutSuivreSonPropreCalendrier() throws Exception {
        String annee = anneeOuverte(0);
        calendrier(annee, "?formation=" + formation, 14);
        JsonNode calendriers = lire(direction, get(API + "/annees/" + annee)).get("calendriers");
        assertThat(calendriers).hasSize(2);
        assertThat(calendriers.at("/0/periodes/0/debut").asText()).isNotEqualTo(calendriers.at("/1/periodes/0/debut").asText());
        assertThat(lire(direction, delete(API + "/annees/" + annee + "/calendrier?formation=" + formation)).get("calendriers")).hasSize(1);
    }

    @Test
    void unCalendrierIncoherentEstRefuse() throws Exception {
        String annee = annee(0);
        LocalDate debut = debut(0);
        List<List<Map<String, Object>>> refuses = List.of(
                List.of(periode(1, "COURS", debut.minusDays(1), debut.plusDays(50))),
                List.of(periode(1, "COURS", debut.plusDays(20), debut.plusDays(10))),
                List.of(periode(1, "COURS", debut, debut.plusDays(50)), periode(1, "SESSION_NORMALE", debut.plusDays(40), debut.plusDays(60))),
                List.of(periode(1, "COURS", debut.plusDays(60), debut.plusDays(90)), periode(2, "COURS", debut, debut.plusDays(30))),
                List.of(periode(1, "COURS", debut, debut.plusDays(5)), periode(1, "COURS", debut, debut.plusDays(9))));
        for (List<Map<String, Object>> periodes : refuses) {
            appeler(scolarite, put(API + "/annees/" + annee + "/calendrier"), Map.of("periodes", periodes)).andExpect(status().isConflict());
        }
    }

    @Test
    void laReconductionReprendFraisEtGroupesSansLesEtudiants() throws Exception {
        String source = anneeOuverte(-1);
        tarif(source, 1, 50000, 20000);
        groupe(source, "TD1", 2);
        String cible = annee(0);
        appeler(direction, post(API + "/annees/" + cible + "/reconduire"), Map.of("anneeSourceId", source)).andExpect(status().isOk());
        appeler(direction, post(API + "/annees/" + cible + "/reconduire"), Map.of("anneeSourceId", source)).andExpect(status().isOk());
        assertThat(lire(direction, get(API + "/annees/" + cible + "/tarifs"))).hasSize(1);
        JsonNode groupes = lire(direction, get(API + "/groupes?annee=" + cible));
        assertThat(groupes).hasSize(1);
        assertThat(groupes.at("/0/effectif").asInt()).isZero();
        appeler(scolarite, delete(API + "/formations/" + formation), null).andExpect(status().isConflict());
    }

    // --- Admissions (EF-ADM-01 à 09) ---

    @Test
    void lUniversiteChoisitLesCriteresDeClassement() throws Exception {
        String annee = annee(0);
        String campagne = campagne(annee, 1, JOUR.minusDays(2), JOUR.plusDays(20), 10);
        Map<String, Object> litteraire = dossier("Barry", "76000001");
        litteraire.putAll(Map.of("diplomeSerie", "TLL", "diplomeMoyenne", 15));
        Map<String, Object> scientifique = dossier("Coulibaly", "76000002");
        scientifique.put("diplomeMoyenne", 12);
        creer(scolarite, "/campagnes/" + campagne + "/candidatures", litteraire);
        creer(scolarite, "/campagnes/" + campagne + "/candidatures", scientifique);
        assertThat(lire(scolarite, get(API + "/campagnes/" + campagne + "/candidatures")).at("/0/nom").asText()).isEqualTo("Barry");

        Map<String, Object> saisie = new HashMap<>(Map.of("anneeId", annee, "formationId", formation, "niveau", 1, "debut", JOUR.minusDays(2).toString(),
                "fin", JOUR.plusDays(20).toString(), "capacite", 10, "pieces", List.of()));
        for (Map<String, Object> refuse : List.<Map<String, Object>>of(Map.of("moyenne", 60, "mention", 0, "serie", 30, "anciennete", 0, "seriesPreferees", "TSE"),
                Map.of("moyenne", 60, "mention", 0, "serie", 40, "anciennete", 0, "seriesPreferees", " , "))) {
            saisie.put("classement", refuse);
            appeler(scolarite, put(API + "/campagnes/" + campagne), saisie).andExpect(status().isConflict());
        }
        saisie.put("classement", Map.of("moyenne", 60, "mention", 0, "serie", 40, "anciennete", 0, "seriesPreferees", "TSEXP, tse"));
        appeler(scolarite, put(API + "/campagnes/" + campagne), saisie).andExpect(status().isOk());

        JsonNode classes = lire(scolarite, get(API + "/campagnes/" + campagne + "/candidatures"));
        assertThat(classes.at("/0/nom").asText()).isEqualTo("Coulibaly");
        assertThat(classes.at("/0/points").asDouble()).isEqualTo(76.0);
        assertThat(classes.at("/0/calcul/0").asText()).isEqualTo("Moyenne (12,00/20) : 36,00 sur 60");
        assertThat(classes.at("/1/rang").asInt()).isEqualTo(2);
    }

    @Test
    void aucuneCandidatureHorsPeriode() throws Exception {
        String annee = annee(0);
        String campagne = campagne(annee, 1, JOUR.plusDays(2), JOUR.plusDays(20), 10);
        appeler(scolarite, post(API + "/campagnes/" + campagne + "/candidatures"), dossier("Diallo", "76000001")).andExpect(status().isConflict());
    }

    @Test
    void uneCampagneResteDansSonAnnee() throws Exception {
        String annee = annee(0);
        for (LocalDate[] dates : new LocalDate[][]{{debut(0).minusMonths(10), JOUR}, {JOUR, debut(0).plusDays(331)}}) {
            appeler(scolarite, post(API + "/campagnes"), Map.of("anneeId", annee, "formationId", formation, "niveau", 1, "debut", dates[0].toString(),
                    "fin", dates[1].toString(), "capacite", 10, "pieces", List.of())).andExpect(status().isConflict());
        }
    }

    @Test
    void unDossierIncompletNeSeSoumetPasEtLaDecisionRevientAUnAutre() throws Exception {
        String campagne = campagne(annee(0), 1, JOUR, JOUR, 1);
        JsonNode brouillon = creer(scolarite, "/campagnes/" + campagne + "/candidatures", Map.of("nom", "Diallo", "prenom", "Awa"));
        String id = brouillon.get("id").asText();
        assertThat(brouillon.get("manques").toString()).contains("sexe").contains("Relevé du bac");
        appeler(scolarite, post(API + "/candidatures/" + id + "/soumettre"), null).andExpect(status().isConflict());

        appeler(scolarite, put(API + "/candidatures/" + id), dossier("Diallo", "123")).andExpect(status().isConflict());
        appeler(scolarite, put(API + "/candidatures/" + id), dossier("Diallo", "+223 76 00 00 01")).andExpect(status().isOk());
        String piece = brouillon.at("/pieces/0/pieceId").asText();
        deposer(id, piece, "faux".getBytes(), 409);
        deposer(id, piece, PDF, 200);
        JsonNode soumis = lire(scolarite, post(API + "/candidatures/" + id + "/soumettre"));
        assertThat(soumis.get("statut").asText()).isEqualTo("SOUMISE");
        assertThat(soumis.at("/dossier/telephone").asText()).isEqualTo("76000001");

        // Admission impossible tant que la pièce n'est pas contrôlée ; un rejet exige un motif.
        appeler(responsable, post(API + "/candidatures/" + id + "/decision"), Map.of("decision", "ADMISE")).andExpect(status().isConflict());
        String controle = API + "/candidatures/" + id + "/pieces/" + piece + "/controle";
        appeler(scolarite, post(controle), Map.of("conforme", false)).andExpect(status().isConflict());
        appeler(scolarite, post(controle), Map.of("conforme", true)).andExpect(status().isOk());
        appeler(scolarite, post(API + "/candidatures/" + id + "/decision"), Map.of("decision", "ADMISE")).andExpect(status().isForbidden());
        appeler(responsable, post(API + "/candidatures/" + id + "/decision"), Map.of("decision", "REFUSEE")).andExpect(status().isConflict());
        appeler(responsable, post(API + "/candidatures/" + id + "/decision"), Map.of("decision", "ADMISE")).andExpect(status().isOk());

        // Une seule place : le suivant ne peut plus être admis, mais peut attendre.
        String second = candidatSoumis(campagne, scolarite, "Keita", "76000002");
        appeler(responsable, post(API + "/candidatures/" + second + "/decision"), Map.of("decision", "ADMISE")).andExpect(status().isConflict());
        appeler(responsable, post(API + "/candidatures/" + second + "/decision"), Map.of("decision", "LISTE_ATTENTE", "motif", "Complet"))
                .andExpect(status().isOk());

        String saisiParDirection = candidatSoumis(campagne, direction, "Sidibe", "76000003");
        appeler(direction, post(API + "/candidatures/" + saisiParDirection + "/decision"), Map.of("decision", "REFUSEE", "motif", "x"))
                .andExpect(status().isConflict());
    }

    @Test
    void unDoublonEstSignaleAvantLaCreation() throws Exception {
        String campagne = campagne(annee(0), 1, JOUR, JOUR, 5);
        creer(scolarite, "/campagnes/" + campagne + "/candidatures", dossier("Diallo", "76000001"));
        String url = API + "/campagnes/" + campagne;
        assertThat(objectMapper.readTree(appeler(scolarite, post(url + "/doublons"), dossier("DIALLO", "70000000"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray())).hasSize(1);
        appeler(scolarite, post(url + "/candidatures"), dossier("Autre", "76000001")).andExpect(status().isConflict());
        appeler(scolarite, post(url + "/candidatures"), dossier("Autre", "76000009")).andExpect(status().isCreated());
        appeler(scolarite, post(url + "/candidatures?confirme=true"), dossier("Diallo", "76000001")).andExpect(status().isCreated());
    }

    @Test
    void uneEntreeEnDeuxiemeAnneeExigeUneEquivalence() throws Exception {
        String id = candidatSoumis(campagne(annee(0), 2, JOUR, JOUR, 5), scolarite, "Diallo", "76000001");
        appeler(responsable, post(API + "/candidatures/" + id + "/decision"), Map.of("decision", "ADMISE")).andExpect(status().isConflict());
        appeler(responsable, post(API + "/candidatures/" + id + "/decision"),
                Map.of("decision", "ADMISE", "equivalence", "PV du 3 octobre", "creditsReconnus", 60)).andExpect(status().isOk());
    }

    // --- Inscriptions (EF-INS-01 à 04, 06, 07, 09) ---

    @Test
    void unAdmisSInscritSansRessaisieEtPaieAvantValidation() throws Exception {
        String annee = anneePrete(0);
        String candidature = admis(annee, "Diallo", "76000001");
        appeler(scolarite, post(API + "/candidatures/" + candidature + "/inscrire"), null).andExpect(status().isConflict()); // frais absents
        tarif(annee, 1, 50000, 20000);
        JsonNode inscription = creer(scolarite, "/candidatures/" + candidature + "/inscrire", null);
        String url = "/inscriptions/" + inscription.get("id").asText();
        assertThat(inscription.get("nom").asText()).isEqualTo("Diallo");
        assertThat(inscription.get("matricule").asText()).isNotBlank();
        assertThat(inscription.get("montant").asLong()).isEqualTo(50000);
        assertThat(inscription.at("/semestres/0/credits").asInt()).isEqualTo(30);
        appeler(scolarite, post(API + "/candidatures/" + candidature + "/inscrire"), null).andExpect(status().isConflict());

        appeler(scolarite, get(API + url + "/certificat"), null).andExpect(status().isConflict());
        versement(url, 15000, 409); // caisse fermée
        ouvrirCaisse(scolarite, 0);
        versement(url, 15000, 201);
        appeler(scolarite, post(API + url + "/valider"), null).andExpect(status().isConflict());
        versement(url, 40000, 409);
        JsonNode paye = versement(url, 5000, 201);
        assertThat(paye.get("verse").asLong()).isEqualTo(20000);
        appeler(scolarite, post(API + url + "/valider"), null).andExpect(status().isOk());

        String recu = paye.at("/versements/0/id").asText();
        assertThat(appeler(scolarite, get(API + url + "/versements/" + recu + "/recu"), null).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray()).startsWith("%PDF".getBytes());
        appeler(scolarite, get(API + url + "/certificat"), null).andExpect(status().isOk());
        appeler(scolarite, get(API + "/inscriptions/liste?annee=" + annee), null).andExpect(status().isOk());
        appeler(direction, post(API + url + "/versements/" + recu + "/annuler"), Map.of("motif", "erreur")).andExpect(status().isConflict());

        // Un tarif modifié ensuite ne change pas le dossier.
        tarif(annee, 1, 90000, 20000);
        assertThat(lire(scolarite, get(API + url)).get("montant").asLong()).isEqualTo(50000);
    }

    @Test
    void laDerogationRemplaceLeVersementMinimal() throws Exception {
        String url = "/inscriptions/" + inscrit(anneePrete(0), "Diallo", "76000001").get("id").asText();
        Map<String, Object> derogation = Map.of("motif", "Bourse en cours", "echeance", JOUR.plusDays(30).toString());
        appeler(scolarite, post(API + url + "/derogation"), derogation).andExpect(status().isForbidden());
        appeler(direction, post(API + url + "/derogation"), Map.of("motif", "x", "echeance", JOUR.minusDays(1).toString())).andExpect(status().isConflict());
        appeler(direction, post(API + url + "/derogation"), derogation).andExpect(status().isOk());
        JsonNode validee = lire(scolarite, post(API + url + "/valider"));
        assertThat(validee.get("derogationPar").asText()).isEqualTo("Aminata Traore");
    }

    @Test
    void leParcoursEstVerifieALaReinscription() throws Exception {
        String ancienne = anneePrete(-1);
        tarif(ancienne, 1, 0, 0);
        String matricule = valide(inscrit(ancienne, "Diallo", "76000001")).get("matricule").asText();
        String nouvelle = anneeOuverte(0);
        tarif(nouvelle, 1, 0, 0);
        tarif(nouvelle, 2, 0, 0);
        appeler(scolarite, post(API + "/inscriptions"), reinscription(matricule, nouvelle, 3, false)).andExpect(status().isConflict());
        JsonNode passage = creer(scolarite, "/inscriptions", reinscription(matricule, nouvelle, 2, false));
        assertThat(passage.get("type").asText()).isEqualTo("PASSAGE");
        assertThat(passage.get("matricule").asText()).isEqualTo(matricule);

        appeler(direction, post(API + "/inscriptions/" + passage.get("id").asText() + "/annuler"), Map.of("motif", "erreur")).andExpect(status().isOk());
        assertThat(creer(scolarite, "/inscriptions", reinscription(matricule, nouvelle, 1, false)).get("type").asText()).isEqualTo("REDOUBLEMENT");
    }

    @Test
    void lesGroupesRespectentLeurEffectif() throws Exception {
        String annee = anneePrete(0);
        tarif(annee, 1, 0, 0);
        String td1 = groupe(annee, "TD1", 1);
        String td2 = groupe(annee, "TD2", 1);
        List<String> inscriptions = new ArrayList<>();
        String[] noms = {"Ba", "Camara", "Diallo"};
        for (int i = 0; i < noms.length; i++) {
            inscriptions.add(inscrit(annee, noms[i], "7600000" + i).get("id").asText());
        }
        appeler(scolarite, post(API + "/groupes/" + td1 + "/membres"), Map.of("inscriptionId", inscriptions.get(0))).andExpect(status().isConflict());
        for (String id : inscriptions) {
            lire(scolarite, post(API + "/inscriptions/" + id + "/valider"));
        }
        JsonNode resultat = objectMapper.readTree(appeler(scolarite, post(API + "/groupes/repartir"),
                Map.of("anneeId", annee, "formationId", formation, "semestre", 1, "type", "TD")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());
        assertThat(resultat.get("affectes").asInt()).isEqualTo(2);
        assertThat(resultat.get("sansPlace").asInt()).isEqualTo(1);

        JsonNode detail = lire(scolarite, get(API + "/groupes/" + td1));
        String reste = detail.at("/sansGroupe/0/inscriptionId").asText();
        appeler(scolarite, post(API + "/groupes/" + td1 + "/membres"), Map.of("inscriptionId", reste)).andExpect(status().isConflict());
        appeler(scolarite, post(API + "/groupes/" + td1 + "/membres"), Map.of("inscriptionId", reste, "derogation", "Accord du chef"))
                .andExpect(status().isOk());
        JsonNode complet = lire(scolarite, get(API + "/groupes/" + td1));
        assertThat(complet.at("/groupe/effectif").asInt()).isEqualTo(2);
        assertThat(complet.get("membres").findValuesAsText("derogation")).contains("Accord du chef");
        appeler(scolarite, delete(API + "/groupes/" + td2), null).andExpect(status().isConflict());
        appeler(direction, post(API + "/inscriptions/" + reste + "/annuler"), Map.of("motif", "Abandon")).andExpect(status().isOk());
        assertThat(lire(scolarite, get(API + "/groupes/" + td1)).at("/groupe/effectif").asInt()).isEqualTo(1);
    }

    @Test
    void lEtudiantRetientUneSeuleUeParGroupeDOptions() throws Exception {
        String annee = anneeOuverte(0);
        tarif(annee, 1, 0, 0);
        UUID maquette = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_maquette (id, etablissement_id, formation_id, version, promotion, statut) VALUES (?, ?, ?, 1, '2026', 'VALIDEE')",
                maquette, UNIVERSITE, UUID.fromString(formation));
        UUID tronc = insererUe(maquette, "UE1", 24, "FONDAMENTALE", null);
        UUID anglais = insererUe(maquette, "ANG", 6, "OPTIONNELLE", "Langue");
        UUID arabe = insererUe(maquette, "ARA", 6, "OPTIONNELLE", "Langue");
        JsonNode inscription = inscrit(annee, "Diallo", "76000001");
        assertThat(inscription.at("/semestres/0/credits").asInt()).isEqualTo(24);
        String url = API + "/inscriptions/" + inscription.get("id").asText() + "/options";
        appeler(scolarite, put(url), Map.of("options", List.of(anglais, arabe))).andExpect(status().isConflict());
        appeler(scolarite, put(url), Map.of("options", List.of(tronc))).andExpect(status().isConflict());
        appeler(scolarite, put(url), Map.of("options", List.of(anglais))).andExpect(status().isOk());
        JsonNode apres = objectMapper.readTree(appeler(scolarite, put(url), Map.of("options", List.of(arabe))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());
        assertThat(apres.at("/semestres/0/credits").asInt()).isEqualTo(30);
    }

    // --- Droits et étanchéité ---

    @Test
    void lesDonneesDUneAutreUniversiteEtDesEcolesRestentFermees() throws Exception {
        String ecole = jetonDe("admin.lyceeb");
        String annee = annee(0);
        for (String chemin : new String[]{"/annees", "/groupes?annee=" + annee, "/campagnes?annee=" + annee, "/inscriptions?annee=" + annee}) {
            appeler(ecole, get(API + chemin), null).andExpect(status().isNotFound());
        }
        UUID autre = UUID.randomUUID();
        UUID autreAnnee = UUID.randomUUID();
        jdbc.update("INSERT INTO etablissement (id, nom, adresse, profil) VALUES (?, 'Université D (test)', 'Sikasso', 'UNIVERSITE')", autre);
        jdbc.update("INSERT INTO annee_scolaire (id, etablissement_id, libelle, date_debut, date_fin, statut) "
                + "VALUES (?, ?, '2026-2027', '2026-10-01', '2027-07-31', 'ACTIVE')", autreAnnee, autre);
        for (String chemin : new String[]{"/annees/" + autreAnnee, "/groupes?annee=" + autreAnnee, "/campagnes?annee=" + autreAnnee,
                "/inscriptions?annee=" + autreAnnee, "/annees/" + autreAnnee + "/tarifs"}) {
            appeler(direction, get(API + chemin), null).andExpect(status().isForbidden());
        }
        jdbc.update("DELETE FROM annee_scolaire WHERE id = ?", autreAnnee);
        jdbc.update("DELETE FROM etablissement WHERE id = ?", autre);
        appeler(scolarite, put(API + "/annees/" + annee + "/tarifs"), Map.of("formationId", formation, "niveau", 1, "montant", 1, "minimum", 0))
                .andExpect(status().isForbidden());
    }

    // --- Aides ---

    private static LocalDate debut(int decalage) {
        return JOUR.minusDays(20).plusYears(decalage);
    }

    private String annee(int decalage) throws Exception {
        LocalDate debut = debut(decalage);
        return creer(scolarite, "/annees", Map.of("libelle", debut.getYear() + "-" + (debut.getYear() + 1),
                "dateDebut", debut.toString(), "dateFin", debut.plusDays(330).toString())).at("/annee/id").asText();
    }

    private static Map<String, Object> periode(int semestre, String type, LocalDate debut, LocalDate fin) {
        return Map.of("semestre", semestre, "type", type, "debut", debut.toString(), "fin", fin.toString());
    }

    private void calendrier(String annee, String parametres, int jours) throws Exception {
        LocalDate debut = LocalDate.parse(lire(scolarite, get(API + "/annees/" + annee)).at("/annee/dateDebut").asText()).plusDays(jours);
        appeler(scolarite, put(API + "/annees/" + annee + "/calendrier" + parametres), Map.of("periodes", List.of(
                periode(1, "COURS", debut, debut.plusDays(90)), periode(1, "SESSION_NORMALE", debut.plusDays(91), debut.plusDays(100)),
                periode(2, "COURS", debut.plusDays(110), debut.plusDays(200)),
                periode(2, "SESSION_NORMALE", debut.plusDays(201), debut.plusDays(210)),
                periode(2, "RATTRAPAGE", debut.plusDays(230), debut.plusDays(240))))).andExpect(status().isOk());
    }

    private String anneeOuverte(int decalage) throws Exception {
        String annee = annee(decalage);
        calendrier(annee, "", 0);
        lire(direction, post(API + "/annees/" + annee + "/ouvrir"));
        return annee;
    }

    /** Année ouverte et maquette validée. */
    private String anneePrete(int decalage) throws Exception {
        UUID maquette = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_maquette (id, etablissement_id, formation_id, version, promotion, statut) VALUES (?, ?, ?, 1, '2026', 'VALIDEE')",
                maquette, UNIVERSITE, UUID.fromString(formation));
        insererUe(maquette, "UE1", 30, "FONDAMENTALE", null);
        return anneeOuverte(decalage);
    }

    private UUID insererUe(UUID maquette, String code, int credits, String nature, String groupe) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_ue (id, etablissement_id, maquette_id, semestre, code, intitule, nature, credits, groupe_option) "
                + "VALUES (?, ?, ?, 1, ?, ?, ?, ?, ?)", id, UNIVERSITE, maquette, code, code, nature, credits, groupe);
        return id;
    }

    private void tarif(String annee, int niveau, long montant, long minimum) throws Exception {
        appeler(direction, put(API + "/annees/" + annee + "/tarifs"),
                Map.of("formationId", formation, "niveau", niveau, "montant", montant, "minimum", minimum)).andExpect(status().isOk());
    }

    private String groupe(String annee, String code, int capacite) throws Exception {
        return creer(scolarite, "/groupes", Map.of("anneeId", annee, "formationId", formation, "semestre", 1, "type", "TD",
                "code", code, "capacite", capacite)).get("id").asText();
    }

    private String campagne(String annee, int niveau, LocalDate debut, LocalDate fin, int capacite) throws Exception {
        return creer(scolarite, "/campagnes", Map.of("anneeId", annee, "formationId", formation, "niveau", niveau,
                "debut", debut.toString(), "fin", fin.toString(), "capacite", capacite,
                "pieces", List.of(Map.of("intitule", "Relevé du bac", "obligatoire", true)))).get("id").asText();
    }

    private static Map<String, Object> dossier(String nom, String telephone) {
        Map<String, Object> dossier = new HashMap<>(Map.of("nom", nom, "prenom", "Awa", "dateNaissance", "2004-05-06",
                "lieuNaissance", "Ségou", "sexe", "F", "nationalite", "Malienne", "telephone", telephone));
        dossier.putAll(Map.of("diplome", "Baccalauréat", "diplomeSerie", "TSE", "diplomeAnnee", 2023, "diplomeMention", "Bien"));
        return dossier;
    }

    private void deposer(String candidature, String piece, byte[] contenu, int attendu) throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.multipart(API + "/candidatures/" + candidature + "/pieces/" + piece)
                .file(new MockMultipartFile("fichier", "relevé.pdf", "application/pdf", contenu))
                .header("Authorization", scolarite)).andExpect(status().is(attendu));
    }

    private String candidatSoumis(String campagne, String agent, String nom, String telephone) throws Exception {
        JsonNode candidature = creer(agent, "/campagnes/" + campagne + "/candidatures", dossier(nom, telephone));
        String id = candidature.get("id").asText();
        String piece = candidature.at("/pieces/0/pieceId").asText();
        deposer(id, piece, PDF, 200);
        lire(scolarite, post(API + "/candidatures/" + id + "/soumettre"));
        appeler(scolarite, post(API + "/candidatures/" + id + "/pieces/" + piece + "/controle"), Map.of("conforme", true)).andExpect(status().isOk());
        return id;
    }

    private String admis(String annee, String nom, String telephone) throws Exception {
        JsonNode campagnes = lire(scolarite, get(API + "/campagnes?annee=" + annee));
        String campagne = campagnes.at("/0/id").asText();
        if (campagnes.isEmpty()) {
            LocalDate debut = LocalDate.parse(lire(scolarite, get(API + "/annees/" + annee)).at("/annee/dateDebut").asText());
            campagne = campagne(annee, 1, debut, debut, 50);
            // L'admission se fait aujourd'hui, même quand le test porte sur une année passée.
            jdbc.update("UPDATE univ_campagne SET debut = ?, fin = ? WHERE id = ?", JOUR, JOUR, UUID.fromString(campagne));
        }
        String id = candidatSoumis(campagne, scolarite, nom, telephone);
        appeler(responsable, post(API + "/candidatures/" + id + "/decision"), Map.of("decision", "ADMISE")).andExpect(status().isOk());
        return id;
    }

    private JsonNode inscrit(String annee, String nom, String telephone) throws Exception {
        if (lire(direction, get(API + "/annees/" + annee + "/tarifs")).isEmpty()) {
            tarif(annee, 1, 50000, 20000);
        }
        return creer(scolarite, "/candidatures/" + admis(annee, nom, telephone) + "/inscrire", null);
    }

    private JsonNode valide(JsonNode inscription) throws Exception {
        return lire(scolarite, post(API + "/inscriptions/" + inscription.get("id").asText() + "/valider"));
    }

    private JsonNode versement(String url, long montant, int attendu) throws Exception {
        return objectMapper.readTree(appeler(scolarite, post(API + url + "/versements"), Map.of("montant", montant, "mode", "ESPECES"))
                .andExpect(status().is(attendu)).andReturn().getResponse().getContentAsByteArray());
    }

    private Map<String, Object> reinscription(String matricule, String annee, int niveau, boolean equivalence) {
        return Map.of("matricule", matricule, "anneeId", annee, "formationId", formation, "niveau", niveau,
                "justification", "PV du jury", "equivalence", equivalence);
    }
}
