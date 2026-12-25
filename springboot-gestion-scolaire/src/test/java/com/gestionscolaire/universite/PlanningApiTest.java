package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Emploi du temps, affectations et contraintes (EF-EDT-01 à 10, RG-PLA-01 à 03, PR-14, PR-15, SR-14). */
@Tag("universite")
class PlanningApiTest extends PlanningTestBase {

    @Test
    void unConflitEstRefuseEtNommeLaSeance() throws Exception {
        placer(seance(cm, keita, grande, LUNDI, 8, 10));
        // Même enseignant, dans une autre salle (SR-14).
        Map<String, Object> autreSalle = seance(td2, keita, petite, LUNDI, 9, 11);
        autreSalle.put("remplacement", "Diarra est absent");
        assertRefus(autreSalle, "l'enseignant Oumar Keita a déjà « Algorithmique » (CM1, salle Amphi");
        assertRefus(seance(td2, diarra, grande, LUNDI, 9, 11), "la salle Amphi a déjà");
        // Tous les étudiants suivent l'unique groupe de CM : leurs TD ne peuvent pas avoir lieu en même temps.
        assertRefus(seance(td2, diarra, petite, LUNDI, 9, 11), "des étudiants du groupe TD2 ont déjà");
        placer(seance(td1, diarra, petite, LUNDI, 10, 12));
        // Deux groupes de TD distincts peuvent travailler en parallèle.
        Map<String, Object> parallele = seance(td2, keita, grande, LUNDI, 10, 12);
        parallele.put("remplacement", "Renfort");
        placer(parallele);
        assertRefus(seance(td1, diarra, grande, LUNDI, 11, 13), "Conflit");
    }

    @Test
    void laBaseRefuseElleMemeUnChevauchement() throws Exception {
        String id = placer(seance(td1, diarra, petite, LUNDI, 8, 10)).at("/0/id").asText();
        String insertion = "INSERT INTO univ_seance (id, etablissement_id, annee_id, ec_id, enseignant_id, salle_id, type, debut, fin) VALUES (?, ?, ?, ?, ?, ?, 'TD', ?, ?)";
        assertThatThrownBy(() -> jdbc.update(insertion, UUID.randomUUID(), UNIVERSITE, annee, ec, diarra, grande, LUNDI.atTime(9, 0), LUNDI.atTime(11, 0)))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(insertion, UUID.randomUUID(), UNIVERSITE, annee, ec, keita, petite, LUNDI.atTime(9, 0), LUNDI.atTime(11, 0)))
                .isInstanceOf(DataIntegrityViolationException.class);
        UUID autre = UUID.randomUUID();
        jdbc.update(insertion, autre, UNIVERSITE, annee, ec, keita, grande, LUNDI.atTime(9, 0), LUNDI.atTime(11, 0));
        String groupe = "INSERT INTO univ_seance_groupe (etablissement_id, seance_id, groupe_id, debut, fin, occupe) VALUES (?, ?, ?, ?, ?, true)";
        assertThatThrownBy(() -> jdbc.update(groupe, UNIVERSITE, autre, td1, LUNDI.atTime(9, 0), LUNDI.atTime(11, 0)))
                .isInstanceOf(DataIntegrityViolationException.class);
        // Reportée, la première séance libère le créneau, groupes compris.
        jdbc.update("UPDATE univ_seance SET publiee = true WHERE id = ?", UUID.fromString(id));
        reporter(id).andExpect(status().isOk());
        jdbc.update(groupe, UNIVERSITE, autre, td1, LUNDI.atTime(9, 0), LUNDI.atTime(11, 0));
    }

    @Test
    void uneSerieSauteLesJoursSansCoursEtUneOccurrenceSeDeplaceSeule() throws Exception {
        creer(scolarite, "/planning/jours-feries", Map.of("libelle", "Fête", "debut", LUNDI.plusWeeks(1).toString(), "fin", LUNDI.plusWeeks(1).toString()));
        Map<String, Object> serie = seance(td1, diarra, petite, LUNDI, 8, 10);
        serie.put("dates", IntStream.range(0, 4).mapToObj(i -> LUNDI.plusWeeks(i).toString()).toList());
        JsonNode verification = lireCorps(appeler(scolarite, post(PLANNING + "/seances/verifier"), serie).andExpect(status().isOk()));
        assertThat(verification.at("/occurrences/0/probleme").isNull()).isTrue();
        assertThat(verification.at("/occurrences/1/probleme").asText()).contains("Fête");
        // Une date impossible refuse toute la série ; sans elle, les autres sont créées.
        enregistrer(serie).andExpect(status().isConflict());
        assertThat(seances()).isEmpty();
        serie.put("dates", List.of(LUNDI.toString(), LUNDI.plusWeeks(2).toString(), LUNDI.plusWeeks(3).toString()));
        JsonNode creees = placer(serie);
        assertThat(creees).hasSize(3);

        String premiere = creees.at("/0/id").asText();
        String deuxieme = creees.at("/1/id").asText();
        modifier(deuxieme, seance(td1, diarra, petite, LUNDI.plusWeeks(2).plusDays(1), 14, 16), false).andExpect(status().isOk());
        assertThat(debuts()).containsExactly(LUNDI + "T08:00:00", LUNDI.plusWeeks(2).plusDays(1) + "T14:00:00", LUNDI.plusWeeks(3) + "T08:00:00");
        // Toute la série passe à 9 h ; la séance déplacée à part ne bouge plus.
        modifier(premiere, seance(td1, diarra, petite, LUNDI, 9, 11), true).andExpect(status().isOk());
        assertThat(debuts()).containsExactly(LUNDI + "T09:00:00", LUNDI.plusWeeks(2).plusDays(1) + "T14:00:00", LUNDI.plusWeeks(3) + "T09:00:00");
        modifier(premiere, seance(td1, diarra, petite, LUNDI.plusWeeks(1).plusDays(1), 9, 11), true).andExpect(status().isConflict());
        appeler(scolarite, post(PLANNING + "/seances/" + premiere + "/retirer"), Map.of("suivantes", true)).andExpect(status().isNoContent());
        assertThat(seances()).hasSize(1);
    }

    @Test
    void lesReglesDeSaisieSontVerifiees() throws Exception {
        assertRefus(seance(td1, keita, petite, LUNDI, 8, 10), "n'est pas affecté");
        assertRefus(seance(td1, diarra, petite, JOUR.plusWeeks(13), 8, 10), "Hors des cours du semestre 1");
        assertRefus(seance(td1, diarra, petite, LUNDI, 10, 8), "se terminer après son début");
        assertRefus(seance(td2, diarra, salle("Labo", 20), LUNDI, 8, 10), "La salle Labo a 20 places pour 30 étudiants");
        // La maquette prévoit 8 h de TD : au-delà, il faut confirmer.
        Map<String, Object> trop = seance(td1, diarra, petite, LUNDI, 8, 13);
        trop.put("dates", List.of(LUNDI.toString(), LUNDI.plusDays(2).toString()));
        assertRefus(trop, "10 h de TD planifiées pour 8 h");
        trop.put("confirme", true);
        placer(trop);
        creer(scolarite, "/planning/indisponibilites", Map.of("enseignantId", diarra, "debut", LUNDI.toString(), "fin", LUNDI.plusWeeks(4).toString(),
                "jour", 2, "heureDebut", "08:00", "heureFin", "12:00", "motif", "Autre université"));
        assertRefus(seance(td2, diarra, petite, LUNDI.plusDays(1), 11, 13), "indisponible de 08:00 à 12:00 (Autre université)");
        // Une contrainte posée après coup signale les séances déjà placées.
        creer(scolarite, "/planning/jours-feries", Map.of("libelle", "Fête", "debut", LUNDI.toString(), "fin", LUNDI.toString()));
        assertThat(seances().at("/0/alertes/0").asText()).contains("Fête");
        appeler(scolarite, delete(API + "/groupes/" + td2), null).andExpect(status().isConflict());
    }

    @Test
    void laPublicationPrevientEtLeReportGardeSonLien() throws Exception {
        String etudiante = jetonDe("awa.planning");
        String professeur = jetonDe("keita.planning");
        String id = placer(seance(cm, keita, grande, PASSE, 8, 10)).at("/0/id").asText();
        placer(seance(td2, diarra, petite, PASSE, 10, 12));
        assertThat(mesSeances(etudiante)).isEmpty();
        appeler(scolarite, get(PLANNING + "/pdf?" + filtre()), null).andExpect(status().isConflict());
        publier().andExpect(status().isOk());
        publier().andExpect(status().isConflict());
        // Awa ne voit pas la séance de l'autre groupe de TD.
        assertThat(mesSeances(etudiante)).hasSize(1);
        assertThat(mesSeances(professeur)).hasSize(1);
        assertThat(notifications(compteAwa)).isEqualTo(1);
        assertThat(notifications(compteKeita)).isEqualTo(1);

        reporter(id).andExpect(status().isOk());
        assertThat(notifications(compteAwa)).isEqualTo(2);
        Map<String, Object> rattrapage = Map.of("salleId", grande, "date", PASSE.plusDays(1).toString(), "heureDebut", "08:00", "heureFin", "10:00", "confirme", false);
        JsonNode nouvelle = creer(scolarite, "/planning/seances/" + id + "/rattrapage", rattrapage);
        assertThat(nouvelle.get("rattrape").asText()).startsWith(PASSE.toString());
        assertThat(mesSeances(etudiante).at("/0/rattrapeeLe").asText()).startsWith(PASSE.plusDays(1).toString());
        appeler(scolarite, post(PLANNING + "/seances/" + id + "/rattrapage"), rattrapage).andExpect(status().isConflict());

        // L'enseignant déclare sa séance ; elle compte alors dans les heures faites.
        declarer(professeur, nouvelle.get("id").asText()).andExpect(status().isOk());
        declarer(professeur, seances().at("/1/id").asText()).andExpect(status().isNotFound());
        declarer(etudiante, nouvelle.get("id").asText()).andExpect(status().isForbidden());
        JsonNode volumes = lire(scolarite, get(PLANNING + "/semestre?annee=" + annee + "&formation=" + formation + "&semestre=1")).get("volumes");
        JsonNode volumeCm = volume(volumes, cm);
        assertThat(volumeCm.get("prevues").asDouble()).isEqualTo(20);
        assertThat(volumeCm.get("planifiees").asDouble()).isEqualTo(2);
        assertThat(volumeCm.get("faites").asDouble()).isEqualTo(2);
        assertThat(volume(volumes, td2).get("aDeclarer").asDouble()).isEqualTo(2);
        modifier(nouvelle.get("id").asText(), seance(cm, keita, grande, LUNDI, 8, 10), false).andExpect(status().isConflict());
    }

    @Test
    void lesDocumentsSOuvrent() throws Exception {
        placer(seance(cm, keita, grande, LUNDI, 8, 10));
        publier().andExpect(status().isOk());
        byte[] pdf = appeler(responsable, get(PLANNING + "/pdf?" + filtre()), null).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        try (PDDocument document = PDDocument.load(pdf)) {
            assertThat(new PDFTextStripper().getText(document)).contains("Licence LINFO, semestre 1", "Algorithmique", "08:00 - 10:00", "Amphi");
        }
        String ics = new String(appeler(jetonDe("awa.planning"), get(API + "/mon-planning/calendrier?du=" + PASSE + "&au=" + LUNDI.plusWeeks(1)), null)
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(ics).startsWith("BEGIN:VCALENDAR\r\n").contains("DTSTART:" + LUNDI.toString().replace("-", "") + "T080000\r\n").endsWith("END:VCALENDAR\r\n");
        assertThat(ics.lines()).allMatch(l -> l.getBytes(StandardCharsets.UTF_8).length <= 75);
    }

    @Test
    void uneUeOptionnelleNonChoisieNEstPasDansLEmploiDuTemps() throws Exception {
        UUID option = ec(maquette, "UE2", "Robotique", "OPT");
        appeler(responsable, post(PLANNING + "/affectations"), Map.of("enseignantId", keita, "ecId", option, "groupeIds", List.of(cm)))
                .andExpect(status().isNoContent());
        Map<String, Object> dto = seance(cm, keita, grande, LUNDI, 8, 10);
        dto.put("ecId", option);
        placer(dto);
        publier().andExpect(status().isOk());
        assertThat(mesSeances(jetonDe("awa.planning"))).isEmpty();
        jdbc.update("INSERT INTO univ_inscription_ue (etablissement_id, inscription_id, ue_id) SELECT ?, i.id, e.ue_id FROM univ_inscription i, univ_ec e WHERE e.id = ?",
                UNIVERSITE, option);
        assertThat(mesSeances(jetonDe("awa.planning"))).hasSize(1);
    }

    @Test
    void uneAffectationEstUniqueEtProtegee() throws Exception {
        affecter(diarra, td1).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM univ_affectation WHERE groupe_id = ?", Integer.class, td1)).isEqualTo(1);
        placer(seance(td1, diarra, petite, LUNDI, 8, 10));
        UUID affectation = jdbc.queryForObject("SELECT id FROM univ_affectation WHERE groupe_id = ?", UUID.class, td1);
        appeler(scolarite, delete(PLANNING + "/affectations/" + affectation), null).andExpect(status().isConflict());
        appeler(jetonDe("keita.planning"), get(PLANNING + "/seances?" + filtre()), null).andExpect(status().isForbidden());
        appeler(jetonDe("admin.lyceeb"), get(PLANNING + "/seances?" + filtre()), null).andExpect(status().isNotFound());
    }
}
