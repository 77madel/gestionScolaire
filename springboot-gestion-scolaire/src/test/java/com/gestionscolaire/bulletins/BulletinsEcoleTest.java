package com.gestionscolaire.bulletins;

import com.fasterxml.jackson.databind.JsonNode;
import com.gestionscolaire.gateway.EmailGateway;
import com.gestionscolaire.gateway.SmsGateway;
import com.gestionscolaire.gateway.WhatsAppGateway;
import com.gestionscolaire.messages.EnvoiMessagesFamilles;
import com.gestionscolaire.notes.RelancesNotesService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.ClasseurSimple;
import com.gestionscolaire.support.EcoleNeuveTest;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.http.HttpMethod.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** Du calcul de la classe à la remise aux parents (cahier V2, § 4.6). */
@TestPropertySource(properties = {"app.whatsapp.secret=cle-de-test", "app.whatsapp.verification=mot-de-test"})
class BulletinsEcoleTest extends EcoleNeuveTest {

    private static final String B = "/api/bulletins";

    @MockitoBean private SmsGateway sms;
    @MockitoBean private EmailGateway email;
    @MockitoBean private WhatsAppGateway whatsapp;
    @Autowired private EnvoiMessagesFamilles envoi;
    @Autowired private RelancesNotesService relances;
    @Autowired private BulletinsService bulletins;
    @Autowired private RemiseBulletins remise;

    private String classe, periode, awa, bakary, maitre;

    @BeforeEach
    void preparer() {
        when(sms.estConfiguree()).thenReturn(true);
        when(sms.envoyer(any(), any())).thenReturn(true);
        jdbc.update("DELETE FROM message_famille");
        classe = classe("7e A", 60);
        maitre = enseignant("Moussa", "Diarra");
        jdbc.update("UPDATE classe SET professeur_principal_id = ?::uuid WHERE id = ?::uuid", maitre, classe);
        periode = periode("1er trimestre", debutAnnee, LocalDate.now().plusDays(10), false);
        awa = eleve(classe, "Traoré", "Awa", "F");
        bakary = eleve(classe, "Koné", "Bakary", "M");
    }

    // --- Calcul ---

    @Test
    void lExempleDuCahierDonneDouzeDixNeuf() throws Exception {
        Object[][] annexe = {{"Français", 3, 12, 9}, {"Mathématiques", 3, 14, 11}, {"Anglais", 2, 11.5, 10}, {"Physique-chimie", 2, 13, 12.5}, {"Histoire-géographie", 2, 15, 12}, {"Biologie", 2, 10, 13},
                {"Éducation physique", 1, 16, 14}};
        for (Object[] m : annexe) {
            String matiere = matiere((String) m[0], 3);
            jdbc.update("UPDATE matiere_niveau SET coefficient = ? WHERE matiere_id = ?::uuid", m[1], matiere);
            affecter(maitre, classe, matiere, 3);
            note(evaluation(matiere, "DEVOIR"), awa, m[2]);
            note(evaluation(matiere, "COMPOSITION"), awa, m[3]);
        }
        calculer();
        JsonNode b = bulletin(awa);
        assertThat(b.get("moyenne").asDouble()).isEqualTo(12.19);
        assertThat(b.get("rang").asInt()).isEqualTo(1);
        JsonNode lignes = corps(200, GET, B + "/" + b.get("id").asText() + "/lignes", direction, null);
        assertThat(lignes.get(0).get("matiere").asText()).isEqualTo("Français");
        assertThat(lignes.get(0).get("total").asDouble()).isEqualTo(30.0);
        String projet = pdf(GET, B + "/" + b.get("id").asText() + "/pdf", direction);
        assertThat(projet).contains("PROJET").contains("195,00").contains("12,19 / 20").contains("12,67").contains("25,33").contains("14,67").contains("Conduite").contains("18,00").contains("Moussa Diarra");
    }

    @Test
    void lesExAequoPartagentLeurRang_etUneAbsenceNEstPasUnZero() throws Exception {
        String maths = matiere("Mathématiques", 4), devoir = evaluation(maths, "DEVOIR"), compo = evaluation(maths, "COMPOSITION");
        String issa = eleve(classe, "Sow", "Issa", "M"), fanta = eleve(classe, "Sow", "Fanta", "F");
        noter(devoir, awa, 15, bakary, 12, issa, 12, fanta, 9);
        noter(compo, awa, 15, bakary, 12, issa, 12);
        absent(compo, fanta, "ABSENT_JUSTIFIE");
        sansConduite();
        calculer();
        assertThat(List.of(bulletin(awa), bulletin(bakary), bulletin(issa), bulletin(fanta)).stream().map(b -> b.get("rang").asInt()).toList()).containsExactly(1, 2, 2, 4);
        assertThat(bulletin(issa).get("exAequo").asBoolean()).isTrue();
        assertThat(bulletin(fanta).get("moyenne").asDouble()).isEqualTo(9.0);
        JsonNode vue = classe();
        assertThat(vue.get("moyenneClasse").asDouble()).isEqualTo(12.0);
        assertThat(vue.get("moyenneMax").asDouble()).isEqualTo(15.0);

        // Une absence non justifiée compte zéro seulement si l'école le veut.
        absent(compo, fanta, "ABSENT_NON_JUSTIFIE");
        calculer();
        assertThat(bulletin(fanta).get("moyenne").asDouble()).isEqualTo(9.0);
        regler(true, false);
        calculer();
        assertThat(bulletin(fanta).get("moyenne").asDouble()).isEqualTo(3.0);
    }

    @Test
    void arriveTropTardPourComposer_nonClasse() throws Exception {
        String maths = matiere("Mathématiques", 4), devoir = evaluation(maths, "DEVOIR"), compo = evaluation(maths, "COMPOSITION");
        noter(devoir, awa, 10, bakary, 18);
        noter(compo, awa, 10);
        jdbc.update("UPDATE inscription SET date_inscription = ? WHERE eleve_id = ?::uuid", LocalDate.now().minusDays(3), bakary);
        calculer();
        assertThat(bulletin(bakary).get("rang").isNull()).isTrue();
        assertThat(bulletin(awa).get("rang").asInt()).isEqualTo(1);
        assertThat(pdf(GET, B + "/" + bulletin(bakary).get("id").asText() + "/pdf", direction)).contains("non classé");
    }

    @Test
    void leCoefficientDeLaFiliereRemplaceCeluiDuNiveau_etLeNiveauPeutEtreNoteSurDix() throws Exception {
        String maths = matiere("Mathématiques", 4), francais = matiere("Français", 4), filiere = id();
        jdbc.update("INSERT INTO filiere (id, libelle, code, etablissement_id) VALUES (?::uuid, 'Sciences', ?, ?::uuid)", filiere, filiere.substring(0, 8), ecole);
        jdbc.update("INSERT INTO matiere_niveau (id, matiere_id, niveau_id, filiere_id, coefficient, volume_horaire_hebdo, etablissement_id) VALUES (gen_random_uuid(), ?::uuid, ?::uuid, ?::uuid, 6, 4, ?::uuid)", maths, niveau, filiere, ecole);
        jdbc.update("UPDATE classe SET filiere_id = ?::uuid WHERE id = ?::uuid", filiere, classe);
        note(evaluation(maths, "COMPOSITION"), awa, 16);
        note(evaluation(francais, "COMPOSITION"), awa, 8);
        sansConduite();
        calculer();
        // (16 x 6 + 8 x 2) / 8, et non avec les deux lignes de mathématiques.
        assertThat(bulletin(awa).get("moyenne").asDouble()).isEqualTo(14.0);
        jdbc.update("UPDATE niveau SET bareme = 10 WHERE id = ?::uuid", niveau);
        calculer();
        assertThat(bulletin(awa).get("moyenne").asDouble()).isEqualTo(7.0);
        assertThat(classe().get("bareme").asInt()).isEqualTo(10);
    }

    @Test
    void laDernierePeriodeDonneLaMoyenneAnnuelleEtLaDecisionValidee() throws Exception {
        String maths = matiere("Mathématiques", 4), derniere = periode("3e trimestre", LocalDate.now().minusDays(5), LocalDate.now().plusDays(30), true);
        note(evaluation(maths, "COMPOSITION"), awa, 10);
        sansConduite();
        calculer();
        note(evaluation(maths, "COMPOSITION", derniere), awa, 13);
        jdbc.update("INSERT INTO decision_fin_annee (id, eleve_id, annee_scolaire_id, type_decision, statut, etablissement_id) VALUES (gen_random_uuid(), ?::uuid, ?::uuid, 'PASSAGE', 'EN_ATTENTE', ?::uuid)", awa, annee, ecole);
        corps(200, POST, B + "/calculer?classeId=" + classe + "&periodeId=" + derniere, direction, null);
        JsonNode b = bulletin(awa, derniere);
        assertThat(b.get("moyenneAnnuelle").asDouble()).isEqualTo(11.5);
        String adresse = B + "/" + b.get("id").asText() + "/pdf";
        assertThat(pdf(GET, adresse, direction)).contains("Moyenne annuelle : 11,50").doesNotContain("Passage");
        jdbc.update("UPDATE decision_fin_annee SET statut = 'VALIDEE' WHERE eleve_id = ?::uuid", awa);
        corps(200, POST, B + "/calculer?classeId=" + classe + "&periodeId=" + derniere, direction, null);
        assertThat(pdf(GET, adresse, direction)).contains("Passage en classe supérieure");
    }

    @Test
    void lesOublisSeVoientAvantLeCalcul() throws Exception {
        String maths = matiere("Mathématiques", 4), francais = matiere("Français", 4);
        note(evaluation(maths, "DEVOIR"), awa, 15);
        List<String> types = new ArrayList<>();
        classe().get("anomalies").forEach(a -> types.add(a.get("type").asText() + " " + a.get("matiere").asText("")));
        assertThat(types).contains("SANS_EVALUATION Français", "SANS_COMPOSITION Mathématiques", "CASES_VIDES Mathématiques", "SANS_NOTE Mathématiques").anyMatch(t -> t.startsWith("SANS_MOYENNE"));

        String suivante = periode("2e trimestre", LocalDate.now().plusDays(11), LocalDate.now().plusDays(60), false);
        note(evaluation(maths, "DEVOIR", suivante), awa, 5);
        assertThat(corps(200, GET, B + "/classe?classeId=" + classe + "&periodeId=" + suivante, direction, null).get("anomalies").toString()).contains("Awa Traoré passe de 15,00 à 5,00");
        JsonNode avancement = corps(200, GET, B + "/avancement?periodeId=" + periode, direction, null).get(0);
        assertThat(avancement.get("notesSaisies").asInt()).isEqualTo(1);
        assertThat(avancement.get("notesAttendues").asInt()).isEqualTo(2);
    }

    // --- Appréciations, contrôle, publication ---

    @Test
    void chacunEcritSesAppreciations_etElleRestentApresUnNouveauCalcul() throws Exception {
        String maths = matiere("Mathématiques", 4), autre = enseignant("Oumar", "Sow");
        affecter(maitre, classe, maths, 4);
        note(evaluation(maths, "COMPOSITION"), awa, 15);
        calculer();
        String lignes = B + "/appreciations?classeId=" + classe + "&periodeId=" + periode + "&matiereId=" + maths;
        appel(403, GET, lignes, loginDe(autre), null);
        JsonNode sienne = null;
        for (JsonNode l : corps(200, GET, lignes, loginDe(maitre), null)) {
            sienne = l.get("eleveId").asText().equals(awa) ? l : sienne;
        }
        Map<String, Object> saisie = Map.of("appreciations", List.of(Map.of("ligneId", sienne.get("ligneId").asText(), "texte", "Très bon travail")));
        appel(403, PUT, B + "/appreciations", loginDe(autre), saisie);
        appel(204, PUT, B + "/appreciations", loginDe(maitre), saisie);
        String conseil = B + "/" + bulletin(awa).get("id").asText() + "/conseil";
        affecter(autre, classe, maths, 4);
        appel(403, PUT, conseil, loginDe(autre), Map.of("appreciation", "Bien"));
        appel(204, PUT, conseil, loginDe(maitre), Map.of("appreciation", "Bon trimestre", "mention", "Tableau d'honneur"));

        calculer();
        assertThat(corps(200, GET, lignes, loginDe(maitre), null).toString()).contains("Très bon travail");
        assertThat(bulletin(awa).get("mention").asText()).isEqualTo("Tableau d'honneur");
        appel(403, POST, B + "/controler?classeId=" + classe + "&periodeId=" + periode, loginDe(maitre), null);
        corps(200, POST, B + "/controler?classeId=" + classe + "&periodeId=" + periode, direction, null);
        assertThat(texte(409, PUT, conseil, loginDe(maitre), Map.of("appreciation", "Autre"))).contains("déjà contrôlé");

        appel(403, POST, B + "/publier", loginDe(maitre), publication(null, awa));
        publier(awa);
        assertThat(texte(409, PUT, conseil, loginDe(maitre), Map.of("appreciation", "Autre"))).contains("déjà publié");
        assertThat(texte(409, PUT, B + "/appreciations", loginDe(maitre), saisie)).contains("déjà publié");
        assertThat(pdf(GET, B + "/" + bulletin(awa).get("id").asText() + "/pdf", direction)).contains("Bon trimestre").contains("Très bon travail").contains("Tableau d'honneur");
    }

    @Test
    void unBulletinPublieNeChangePlus_saufParUneVersionCorrigee() throws Exception {
        String maths = matiere("Mathématiques", 4), compo = evaluation(maths, "COMPOSITION");
        noter(compo, awa, 12, bakary, 8);
        sansConduite();
        publier(awa, bakary);
        String id = bulletin(awa).get("id").asText(), adresse = B + "/" + id + "/pdf";
        appel(409, DELETE, B + "/" + id, direction, null);
        assertThat(pdf(GET, adresse, direction)).doesNotContain("DUPLICATA").doesNotContain("PROJET");
        assertThat(pdf(GET, adresse, direction)).contains("DUPLICATA");

        jdbc.update("UPDATE note SET valeur = 16 WHERE evaluation_id = ?::uuid AND eleve_id = ?::uuid", compo, awa);
        jdbc.update("UPDATE eleve SET nom = 'Changé' WHERE id = ?::uuid", awa);
        calculer();
        assertThat(pdf(GET, adresse, direction)).contains("12,00 / 20").contains("Traoré");
        appel(409, POST, B + "/publier", direction, publication(null, awa));

        appel(403, POST, B + "/" + id + "/nouvelle-version", loginDe(maitre), null);
        appel(201, POST, B + "/" + id + "/nouvelle-version", direction, null);
        appel(409, POST, B + "/" + id + "/nouvelle-version", direction, null);
        assertThat(statut(id)).isEqualTo("PUBLIE");
        publier(awa);
        assertThat(statut(id)).isEqualTo("REMPLACE");
        JsonNode corrige = bulletin(awa);
        assertThat(corrige.get("version").asInt()).isEqualTo(2);
        assertThat(corrige.get("moyenne").asDouble()).isEqualTo(16.0);
        assertThat(pdf(GET, B + "/" + corrige.get("id").asText() + "/pdf", direction)).contains("bulletin corrigé, version 2");
        assertThat(corps(200, GET, B + "/eleve/" + awa, direction, null)).hasSize(2);

        // Le QR code dit qu'un bulletin remplacé n'a plus de valeur.
        String ancienCode = jdbc.queryForObject("SELECT code_verification FROM bulletin WHERE id = ?::uuid", String.class, id);
        JsonNode verifie = corps(200, GET, "/api/public/documents-scolaires/" + ancienCode, null, null);
        assertThat(verifie.get("concerne").asText()).contains("Awa C.").contains("moyenne 12");
        assertThat(verifie.get("annuleLe").isNull()).isFalse();
    }

    @Test
    void uneMatiereSansNoteDemandeUnMotif() throws Exception {
        note(evaluation(matiere("Mathématiques", 4), "COMPOSITION"), awa, 12);
        matiere("Français", 4);
        assertThat(texte(409, POST, B + "/publier", direction, publication(null))).contains("Français");
        assertThat(corps(200, POST, B + "/publier", direction, publication("Professeur absent tout le trimestre")).get("publies").asInt()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT motif_incomplet FROM bulletin WHERE eleve_id = ?::uuid", String.class, awa)).startsWith("Professeur absent");
        // Bakary n'a aucune note : rien n'est publié pour lui.
        assertThat(bulletin(bakary).get("statut").asText()).isEqualTo("BROUILLON");
        assertThat(pdf(GET, B + "/pdf?classeId=" + classe + "&periodeId=" + periode, direction)).contains("Awa").doesNotContain("Bakary");
    }

    @Test
    void unEnseignantNeVoitQueSesClasses_etLaNuitNeDefaitPasUnControle() throws Exception {
        String maths = matiere("Mathématiques", 4), ailleurs = loginDe(enseignant("Oumar", "Sow"));
        note(evaluation(maths, "COMPOSITION"), awa, 12);
        appel(403, GET, B + "/classe?classeId=" + classe + "&periodeId=" + periode, ailleurs, null);
        assertThat(corps(200, GET, B + "/avancement?periodeId=" + periode, ailleurs, null)).isEmpty();
        assertThat(corps(200, GET, B + "/avancement?periodeId=" + periode, loginDe(maitre), null).get(0).get("retenus").isNull()).isTrue();
        for (String famille : new String[]{parent(awa)}) {
            appel(403, GET, B + "/eleve/" + awa, famille, null);
            appel(403, GET, B + "/classe?classeId=" + classe + "&periodeId=" + periode, famille, null);
        }
        calculer();
        corps(200, POST, B + "/controler?classeId=" + classe + "&periodeId=" + periode, direction, null);
        String issa = eleve(classe, "Sow", "Issa", "M");
        TenantContext.set(UUID.fromString(ecole));
        try {
            assertThat(bulletins.completer(UUID.fromString(classe), UUID.fromString(periode), false)).as("des notes manquent encore").isZero();
            assertThat(bulletins.completer(UUID.fromString(classe), UUID.fromString(periode), true)).isEqualTo(1);
        } finally {
            TenantContext.clear();
        }
        assertThat(bulletin(awa).get("statut").asText()).isEqualTo("CONTROLE");
        assertThat(bulletin(issa).get("statut").asText()).isEqualTo("BROUILLON");
    }

    @Test
    void toutUnNiveauSeCalculeEnUneFois_sansToucherAuxPublies() throws Exception {
        String autre = classe("7e B", 60), maths = matiere("Mathématiques", 4), ali = eleve(autre, "Sow", "Ali", "M");
        noter(evaluation(maths, "COMPOSITION"), awa, 12, bakary, 10);
        publier(awa);
        String adresse = B + "/calculer-niveau?niveauId=" + niveau + "&periodeId=" + periode;
        appel(403, POST, adresse, loginDe(maitre), null);
        JsonNode classes = corps(200, POST, adresse, direction, null);
        assertThat(classes).hasSize(2);
        assertThat(classes.toString()).contains("7e A").contains("7e B");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM bulletin WHERE eleve_id IN (?::uuid, ?::uuid)", Integer.class, awa, ali)).isEqualTo(2);
        assertThat(bulletin(awa).get("statut").asText()).isEqualTo("PUBLIE");
    }

    @Test
    void lesHeuresDAbsenceSuiventLEmploiDuTemps() throws Exception {
        String maths = matiere("Mathématiques", 4), version = id(), salle = salle("Salle", 50, "ORDINAIRE");
        affecter(maitre, classe, maths, 4);
        note(evaluation(maths, "COMPOSITION"), awa, 12);
        LocalDate jour = LocalDate.now().minusDays(7);
        while (jour.getDayOfWeek().getValue() == 7) {
            jour = jour.minusDays(1);
        }
        String nomJour = List.of("LUNDI", "MARDI", "MERCREDI", "JEUDI", "VENDREDI", "SAMEDI").get(jour.getDayOfWeek().ordinal());
        jdbc.update("INSERT INTO emploi_du_temps (id, annee_scolaire_id, version, statut, date_effet, cree_le, publie_le, etablissement_id) VALUES (?::uuid, ?::uuid, 1, 'PUBLIE', ?, now(), now(), ?::uuid)", version, annee, debutAnnee, ecole);
        for (String[] h : new String[][]{{"08:00", "10:00"}, {"15:00", "16:30"}}) {
            jdbc.update("INSERT INTO creneau_edt (id, classe_id, matiere_id, enseignant_id, salle_id, annee_scolaire_id, jour_semaine, heure_debut, heure_fin, emploi_du_temps_id, etablissement_id) "
                    + "VALUES (gen_random_uuid(), ?::uuid, ?::uuid, ?::uuid, ?::uuid, ?::uuid, ?, ?::time, ?::time, ?::uuid, ?::uuid)", classe, maths, maitre, salle, annee, nomJour, h[0], h[1], version, ecole);
        }
        jdbc.update("INSERT INTO absence (id, eleve_id, date, type, statut_justification, saisi_par_utilisateur_id, date_saisie, etablissement_id) SELECT gen_random_uuid(), ?::uuid, ?, 'ABSENCE', 'JUSTIFIE', id, now(), etablissement_id FROM utilisateur WHERE login = ?", awa, jour, direction);
        calculer();
        assertThat(bulletin(awa).get("heuresAbsence").asDouble()).isEqualTo(3.5);
        assertThat(bulletin(bakary).get("heuresAbsence").asDouble()).isZero();
    }

    // --- Remise ---

    @Test
    void leLienNOuvreRienSansLeCodeEnvoyeAuParent() throws Exception {
        String mere = parent(awa);
        note(evaluation(matiere("Mathématiques", 4), "COMPOSITION"), awa, 13);
        publier(awa);
        envoi.envoyer();
        String message = dernierSms();
        assertThat(message).contains("Awa T.").contains("1er trimestre").doesNotContain("13");
        String jeton = message.replaceAll("(?s).*/#/bulletin/(\\S+).*", "$1"), page = "/api/public/bulletins/" + jeton;
        assertThat(corps(200, GET, "/api/messages-ecole", direction, null).toString()).doesNotContain(jeton);

        JsonNode accueil = corps(200, GET, page, null, null);
        assertThat(accueil.toString()).doesNotContain("Awa").contains("•• 00");
        appel(404, GET, "/api/public/bulletins/inconnu", null, null);
        assertThat(texte(409, POST, page + "/ouvrir", null, Map.of("code", "123456"))).contains("ne marche plus");
        corps(200, POST, page + "/code", null, null);
        assertThat(texte(409, POST, page + "/code", null, null)).contains("Attendez");
        envoi.envoyer();
        String code = dernierSms().replaceAll("\\D*(\\d{6}).*", "$1"), faux = code.equals("000000") ? "000001" : "000000";
        assertThat(jdbc.queryForObject("SELECT string_agg(contenu, ' ') FROM message_famille", String.class)).doesNotContain(code);
        assertThat(texte(409, POST, page + "/ouvrir", null, Map.of("code", faux))).contains("pas le bon code");
        JsonNode ouvert = corps(200, POST, page + "/ouvrir", null, Map.of("code", code));
        assertThat(ouvert.get("eleve").asText()).isEqualTo("Awa Traoré");
        assertThat(texte(409, POST, page + "/ouvrir", null, Map.of("code", code))).as("le code ne sert qu'une fois").contains("pas le bon code");
        String acces = ouvert.get("acces").asText();
        assertThat(lire(200, GET, page + "/pdf", acces)).contains("COPIE").contains("13,00");
        assertThat(envois(awa).get("suivi").asText()).isEqualTo("OUVERT");
        assertThat(avecAcces(409, GET, page + "/pdf", "x".repeat(24)).getContentAsString(StandardCharsets.UTF_8)).contains("temps est dépassé");
        avecAcces(204, POST, page + "/confirmer", acces);
        assertThat(envois(awa).get("suivi").asText()).isEqualTo("CONFIRME");

        // Dans l'application, le message renvoie à l'espace parent, sans lien personnel.
        assertThat(messages(mere)).anyMatch(m -> m.contains("dans votre espace parent")).noneMatch(m -> m.contains("/#/bulletin/"));
        jdbc.update("UPDATE diffusion_bulletin SET expire_le = now() - interval '1 day'");
        appel(404, GET, page, null, null);
    }

    @Test
    void cinqMauvaisCodesFermentLeCode() throws Exception {
        parent(awa);
        note(evaluation(matiere("Mathématiques", 4), "COMPOSITION"), awa, 13);
        publier(awa);
        envoi.envoyer();
        String page = "/api/public/bulletins/" + dernierSms().replaceAll("(?s).*/#/bulletin/(\\S+).*", "$1");
        corps(200, POST, page + "/code", null, null);
        envoi.envoyer();
        String code = dernierSms().replaceAll("\\D*(\\d{6}).*", "$1"), faux = code.equals("000000") ? "000001" : "000000";
        for (int i = 0; i < 5; i++) {
            appel(409, POST, page + "/ouvrir", null, Map.of("code", faux));
        }
        assertThat(texte(409, POST, page + "/ouvrir", null, Map.of("code", code))).contains("ne marche plus");
    }

    @Test
    void unBulletinRetenuAttendLePaiement_etPersonneDAutreNeLeSait() throws Exception {
        String mere = parent(awa), oncle = parent(awa), cEstAwa = compteEleve(awa);
        jdbc.update("UPDATE eleve_tuteur SET responsable_paiement = TRUE WHERE tuteur_id = (SELECT t.id FROM tuteur t JOIN utilisateur u ON u.id = t.utilisateur_id WHERE u.login = ?)", mere);
        jdbc.update("INSERT INTO grille_tarifaire (id, niveau_id, annee_scolaire_id, montant_frais_inscription, montant_scolarite_annuelle, etablissement_id) VALUES (gen_random_uuid(), ?::uuid, ?::uuid, 10000, 0, ?::uuid)", niveau, annee, ecole);
        jdbc.update("UPDATE inscription SET date_inscription = ? WHERE eleve_id = ?::uuid", debutAnnee, awa);
        String maths = matiere("Mathématiques", 4);
        affecter(maitre, classe, maths, 4);
        note(evaluation(maths, "COMPOSITION"), awa, 13);
        regler(false, true);
        assertThat(corps(200, POST, B + "/publier", direction, publication(null, awa)).get("retenus").asInt()).isEqualTo(1);
        String id = bulletin(awa).get("id").asText();

        // Qui paie voit le montant ; l'autre responsable, seulement que le bulletin attend ; l'élève et l'enseignant, rien.
        JsonNode vu = corps(200, GET, "/api/espace-eleve/bulletins/" + awa, mere, null).get(0);
        assertThat(vu.get("disponible").asBoolean()).isFalse();
        assertThat(vu.get("montantDu").asInt()).isEqualTo(10000);
        assertThat(vu.get("moyenne").isNull()).isTrue();
        assertThat(corps(200, GET, "/api/espace-eleve/bulletins/" + awa, oncle, null).get(0).get("montantDu").isNull()).isTrue();
        assertThat(corps(200, GET, "/api/espace-eleve/bulletins/" + awa, cEstAwa, null)).isEmpty();
        appel(404, GET, "/api/espace-eleve/bulletins/" + awa + "/" + id + "/pdf", mere, null);
        assertThat(messages(mere)).anyMatch(m -> m.contains("10 000 F CFA"));
        assertThat(messages(oncle)).noneMatch(m -> m.contains("Bulletin"));
        JsonNode pourLeMaitre = corps(200, GET, B + "/classe?classeId=" + classe + "&periodeId=" + periode, loginDe(maitre), null).get("bulletins");
        assertThat(pourLeMaitre.toString()).doesNotContain("RETENU").doesNotContain("10000");
        for (String adresse : new String[]{B + "/retenus", B + "/envois?classeId=" + classe + "&periodeId=" + periode}) {
            appel(403, GET, adresse, loginDe(maitre), null);
            appel(403, GET, adresse, compte("SECRETARIAT", "Awa", "Keïta"), null);
        }
        assertThat(texte(409, GET, B + "/" + id + "/pdf", direction, null)).contains("retenu");
        assertThat(corps(200, GET, B + "/retenus", direction, null).get(0).get("montantDu").asInt()).isEqualTo(10000);

        payer(4000);
        assertThat(etat(id)).isEqualTo("RETENU");
        payer(6000);
        assertThat(etat(id)).isEqualTo("LIBERE");
        assertThat(messages(oncle)).anyMatch(m -> m.contains("dans votre espace parent"));
        assertThat(lireAvec(200, "/api/espace-eleve/bulletins/" + awa + "/" + id + "/pdf", mere)).contains("COPIE");
        appel(204, POST, "/api/espace-eleve/bulletins/" + awa + "/" + id + "/confirmer", mere, null);
        assertThat(corps(200, GET, "/api/espace-eleve/bulletins/" + awa, mere, null).get(0).get("confirmeLe").isNull()).isFalse();
        appel(409, POST, "/api/espace-eleve/bulletins/" + awa + "/" + id + "/confirmer", cEstAwa, null);
        appel(403, GET, "/api/espace-eleve/bulletins/" + bakary, mere, null);
    }

    @Test
    void laDirectionLibereAvecUnMotif_etUneRetenueAbandonneeRendTout() throws Exception {
        jdbc.update("INSERT INTO grille_tarifaire (id, niveau_id, annee_scolaire_id, montant_frais_inscription, montant_scolarite_annuelle, etablissement_id) VALUES (gen_random_uuid(), ?::uuid, ?::uuid, 10000, 0, ?::uuid)", niveau, annee, ecole);
        jdbc.update("UPDATE inscription SET date_inscription = ? WHERE classe_id = ?::uuid", debutAnnee, classe);
        String compo = evaluation(matiere("Mathématiques", 4), "COMPOSITION");
        noter(compo, awa, 13, bakary, 9);
        regler(false, true);
        assertThat(corps(200, POST, B + "/publier", direction, publication(null)).get("retenus").asInt()).isEqualTo(2);
        String id = bulletin(awa).get("id").asText();
        appel(400, POST, B + "/" + id + "/liberer", direction, Map.of("motif", " "));
        appel(204, POST, B + "/" + id + "/liberer", direction, Map.of("motif", "Délai accordé à la famille"));
        assertThat(etat(id)).isEqualTo("LIBERE");
        assertThat(pdf(GET, B + "/pdf?classeId=" + classe + "&periodeId=" + periode, direction)).contains("Awa").doesNotContain("Bakary");
        regler(false, false);
        remise.revoirLesRetenus();
        assertThat(etat(bulletin(bakary).get("id").asText())).isEqualTo("LIBERE");
    }

    @Test
    void ceQueLeMessageNAPasToucheSeRelance_ouSeRemetSurPapier() throws Exception {
        parent(awa);
        String compo = evaluation(matiere("Mathématiques", 4), "COMPOSITION");
        noter(compo, awa, 13, bakary, 9);
        jdbc.update("UPDATE utilisateur SET statut_actif = FALSE WHERE role = 'PARENT' AND etablissement_id = ?::uuid", ecole);
        publier(awa, bakary);
        jdbc.update("UPDATE message_famille SET statut = 'ECHEC', erreur = 'Numéro coupé'");
        assertThat(envois(awa).get("suivi").asText()).isEqualTo("ECHEC");
        assertThat(envois(bakary).get("suivi").asText()).isEqualTo("SANS_ADRESSE");
        String fin = "?classeId=" + classe + "&periodeId=" + periode;
        assertThat(pdf(GET, B + "/envois/emargement" + fin, direction)).contains("Awa Traoré").contains("Fanta Traoré").contains("Bakary Koné");
        assertThat(corps(200, POST, B + "/envois/relancer" + fin, direction, null).get("nombre").asInt()).isEqualTo(1);
        assertThat(envois(awa).get("suivi").asText()).isEqualTo("EN_ATTENTE");
        appel(204, POST, B + "/envois/papier", direction, Map.of("bulletins", List.of(bulletin(awa).get("id").asText())));
        assertThat(envois(awa).get("suivi").asText()).isEqualTo("PAPIER");
        assertThat(texte(409, POST, B + "/envois/papier", direction, Map.of("bulletins", List.of(bulletin(bakary).get("id").asText())))).contains("pas de responsable");
    }

    @Test
    void surWhatsappLeBulletinPartEnPdf() throws Exception {
        parent(awa);
        when(whatsapp.estConfiguree()).thenReturn(true);
        jdbc.update("UPDATE etablissement SET telephone = '20 20 00 00' WHERE id = ?::uuid", ecole);
        when(whatsapp.envoyerModeleEtDocument(any(), any(), any(), any(), any())).thenReturn(new WhatsAppGateway.Resultat("ref-" + id(), null, false, false));
        jdbc.update("UPDATE tuteur SET whatsapp_accord_le = now() WHERE etablissement_id = ?::uuid", ecole);
        jdbc.update("INSERT INTO reglage_message_ecole (etablissement_id, whatsapp_numero_id, essai, sms_secours_minutes, cout_whatsapp, cout_sms, alerte_pct) VALUES (?::uuid, ?, FALSE, 60, 10, 20, 80)", ecole, "9" + System.nanoTime());
        jdbc.update("INSERT INTO modele_message_ecole (id, etablissement_id, type, whatsapp_nom) VALUES (gen_random_uuid(), ?::uuid, 'BULLETIN', 'bulletin_ecole')", ecole);
        note(evaluation(matiere("Mathématiques", 4), "COMPOSITION"), awa, 13);
        publier(awa);
        envoi.envoyer();
        ArgumentCaptor<WhatsAppGateway.Document> document = ArgumentCaptor.forClass(WhatsAppGateway.Document.class);
        verify(whatsapp).envoyerModeleEtDocument(any(), eq("+22370000000"), eq("bulletin_ecole"), any(), document.capture());
        assertThat(document.getValue().nom()).startsWith("bulletin-n-").endsWith("1er-trimestre.pdf");
        try (PDDocument pdf = PDDocument.load(document.getValue().contenu())) {
            assertThat(new PDFTextStripper().getText(pdf)).contains("COPIE").contains("Traoré Awa");
        }
        verify(sms, never()).envoyer(any(), any());
    }

    // --- Autour des notes ---

    @Test
    void unClasseurSeRelitSansRienEnregistrer() throws Exception {
        String maths = matiere("Mathématiques", 4), devoir = evaluation(maths, "DEVOIR"), adresse = "/api/notes/feuilles/" + devoir + "/excel";
        affecter(maitre, classe, maths, 4);
        assertThat(appel(200, GET, adresse, loginDe(maitre), null).getContentAsByteArray()).startsWith('P', 'K');
        String a = matricule(awa), b = matricule(bakary);
        JsonNode lu = deposer(200, adresse, ClasseurSimple.generer("Notes", List.of("Matricule", "Nom", "Note sur 20"), List.of(List.of(a, "Traoré", "12,5"), List.of(b, "Koné", "aj"), List.of("ZZZ", "?", 11))));
        assertThat(lu.get("notes").get(awa).get("valeur").asDouble()).isEqualTo(12.5);
        assertThat(lu.get("notes").get(bakary).get("statut").asText()).isEqualTo("ABSENT_JUSTIFIE");
        assertThat(lu.get("erreurs").toString()).contains("Ligne 4").contains("ZZZ");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM note WHERE evaluation_id = ?::uuid", Integer.class, devoir)).isZero();
        lu = deposer(200, adresse, ClasseurSimple.generer("Notes", List.of("Matricule", "Note"), List.of(List.of(a, 21), List.of(b, "beaucoup"))));
        assertThat(lu.get("notes")).isEmpty();
        assertThat(lu.get("erreurs")).hasSize(2);
        assertThat(deposer(409, adresse, ClasseurSimple.generer("Notes", List.of("Élève"), List.of())).toString()).contains("Matricule");
        assertThat(deposer(409, adresse, "PK\3\4 ceci n'est pas un classeur".getBytes()).toString()).contains("lisible");
        assertThat(pdf(GET, "/api/notes/feuilles/fiche-vierge/" + classe, loginDe(maitre))).contains("FICHE DE NOTES, 7e A").contains("Koné Bakary");
    }

    @Test
    void lesEnseignantsSontPrevenusAvantLaDateLimite_uneSeuleFoisParPalier() {
        String maths = matiere("Mathématiques", 4);
        affecter(maitre, classe, maths, 4);
        note(evaluation(maths, "DEVOIR"), awa, 12);
        limite(9);
        rappeler();
        assertThat(messages(loginDe(maitre))).isEmpty();
        limite(3);
        rappeler();
        rappeler();
        assertThat(messages(loginDe(maitre))).hasSize(1).first().asString().contains("dans 3 jours").contains("Mathématiques en 7e A (1 note)");
        jdbc.update("INSERT INTO reglage_bulletin (etablissement_id, relances_enseignants) VALUES (?::uuid, FALSE)", ecole);
        limite(1);
        rappeler();
        assertThat(messages(loginDe(maitre))).hasSize(1);
    }

    // --- Données ---

    private void rappeler() {
        TenantContext.set(UUID.fromString(ecole));
        try {
            relances.rappeler();
        } finally {
            TenantContext.clear();
        }
    }

    private void limite(int jours) {
        jdbc.update("UPDATE periode SET date_limite_saisie_notes = ? WHERE id = ?::uuid", LocalDate.now().plusDays(jours), periode);
    }

    private String periode(String libelle, LocalDate debut, LocalDate fin, boolean finale) {
        String id = id();
        jdbc.update("INSERT INTO periode (id, annee_scolaire_id, libelle, date_debut, date_fin, date_limite_saisie_notes, periode_finale, etablissement_id) VALUES (?::uuid, ?::uuid, ?, ?, ?, ?, ?, ?::uuid)", id, annee, libelle, debut, fin, fin, finale, ecole);
        return id;
    }

    private String evaluation(String matiere, String type) {
        return evaluation(matiere, type, periode);
    }

    private String evaluation(String matiere, String type, String periode) {
        String id = id();
        jdbc.update("INSERT INTO evaluation (id, matiere_id, classe_id, enseignant_id, periode_id, type_evaluation, date, bareme, coefficient, etablissement_id) "
                + "VALUES (?::uuid, ?::uuid, ?::uuid, ?::uuid, ?::uuid, ?, ?, 20, 1, ?::uuid)", id, matiere, classe, maitre, periode, type, LocalDate.now().minusDays(1), ecole);
        return id;
    }

    private void noter(String evaluation, Object... elevesEtNotes) {
        for (int i = 0; i < elevesEtNotes.length; i += 2) {
            note(evaluation, (String) elevesEtNotes[i], elevesEtNotes[i + 1]);
        }
    }

    private void note(String evaluation, String eleve, Object valeur) {
        ecrire(evaluation, eleve, "NOTE", new BigDecimal(valeur.toString()));
    }

    private void absent(String evaluation, String eleve, String statut) {
        jdbc.update("DELETE FROM note WHERE evaluation_id = ?::uuid AND eleve_id = ?::uuid", evaluation, eleve);
        ecrire(evaluation, eleve, statut, null);
    }

    private void ecrire(String evaluation, String eleve, String statut, BigDecimal valeur) {
        jdbc.update("INSERT INTO note (id, evaluation_id, eleve_id, statut, valeur, saisi_par_utilisateur_id, date_saisie, etablissement_id) SELECT gen_random_uuid(), ?::uuid, ?::uuid, ?, ?, id, now(), etablissement_id FROM utilisateur WHERE login = ?",
                evaluation, eleve, statut, valeur, direction);
    }

    private void sansConduite() {
        jdbc.update("UPDATE etablissement SET bulletin_coef_conduite = 0 WHERE id = ?::uuid", ecole);
    }

    private void regler(boolean zero, boolean retenue) throws Exception {
        corps(200, PUT, B + "/reglages", direction, Map.of("zeroAbsenceNonJustifiee", zero, "ecartInhabituel", 5, "relancesEnseignants", true, "afficherRangMatiere", true, "retenueImpayes", retenue, "lienJours", 30));
    }

    private void calculer() throws Exception {
        corps(200, POST, B + "/calculer?classeId=" + classe + "&periodeId=" + periode, direction, null);
    }

    private void publier(String... eleves) throws Exception {
        assertThat(corps(200, POST, B + "/publier", direction, publication(null, eleves)).get("publies").asInt()).isEqualTo(eleves.length);
    }

    private Map<String, Object> publication(String motif, String... eleves) {
        Map<String, Object> p = new HashMap<>(Map.of("classeId", classe, "periodeId", periode, "eleves", List.of(eleves)));
        p.put("motif", motif);
        return p;
    }

    private JsonNode classe() throws Exception {
        return corps(200, GET, B + "/classe?classeId=" + classe + "&periodeId=" + periode, direction, null);
    }

    private JsonNode bulletin(String eleve) throws Exception {
        return bulletin(eleve, periode);
    }

    private JsonNode bulletin(String eleve, String periode) throws Exception {
        for (JsonNode b : corps(200, GET, B + "/classe?classeId=" + classe + "&periodeId=" + periode, direction, null).get("bulletins")) {
            if (b.get("eleveId").asText().equals(eleve)) {
                return b;
            }
        }
        throw new AssertionError("Pas de bulletin pour " + eleve);
    }

    private JsonNode envois(String eleve) throws Exception {
        String id = bulletin(eleve).get("id").asText();
        for (JsonNode e : corps(200, GET, B + "/envois?classeId=" + classe + "&periodeId=" + periode, direction, null)) {
            if (e.get("bulletinId").asText().equals(id)) {
                return e;
            }
        }
        throw new AssertionError("Pas d'envoi pour " + eleve);
    }

    private String statut(String id) {
        return jdbc.queryForObject("SELECT statut FROM bulletin WHERE id = ?::uuid", String.class, id);
    }

    private String etat(String id) {
        return jdbc.queryForObject("SELECT etat_remise FROM bulletin WHERE id = ?::uuid", String.class, id);
    }

    private String matricule(String eleve) {
        return jdbc.queryForObject("SELECT matricule FROM eleve WHERE id = ?::uuid", String.class, eleve);
    }

    private String compteEleve(String eleve) {
        String login = compte("ELEVE", "Awa", "Traoré");
        jdbc.update("UPDATE eleve SET utilisateur_id = (SELECT id FROM utilisateur WHERE login = ?) WHERE id = ?::uuid", login, eleve);
        return login;
    }

    private void payer(int montant) throws Exception {
        corps(201, POST, "/api/paiements-scolarite", direction, Map.of("eleveId", awa, "anneeScolaireId", annee, "montant", montant, "datePaiement", LocalDate.now().toString(), "mode", "ESPECES"));
    }

    private String dernierSms() {
        ArgumentCaptor<String> textes = ArgumentCaptor.forClass(String.class);
        verify(sms, atLeastOnce()).envoyer(any(), textes.capture());
        return textes.getValue();
    }

    private MockHttpServletResponse avecAcces(int attendu, HttpMethod methode, String adresse, String acces) throws Exception {
        MockHttpServletResponse reponse = mvc.perform(request(methode, adresse).header("X-Bulletin-Acces", acces)).andReturn().getResponse();
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(attendu);
        return reponse;
    }

    private String lire(int attendu, HttpMethod methode, String adresse, String acces) throws Exception {
        try (PDDocument pdf = PDDocument.load(avecAcces(attendu, methode, adresse, acces).getContentAsByteArray())) {
            return new PDFTextStripper().getText(pdf);
        }
    }

    private String lireAvec(int attendu, String adresse, String login) throws Exception {
        try (PDDocument pdf = PDDocument.load(appel(attendu, GET, adresse, login, null).getContentAsByteArray())) {
            return new PDFTextStripper().getText(pdf);
        }
    }

    private JsonNode deposer(int attendu, String adresse, byte[] contenu) throws Exception {
        MockHttpServletResponse reponse = mvc.perform(multipart(adresse).file(new MockMultipartFile("fichier", "notes.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", contenu))
                .header("Authorization", "Bearer " + jeton(loginDe(maitre)))).andReturn().getResponse();
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(attendu);
        return json.readTree(reponse.getContentAsString(StandardCharsets.UTF_8));
    }
}
