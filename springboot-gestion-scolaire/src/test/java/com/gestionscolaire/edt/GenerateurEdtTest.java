package com.gestionscolaire.edt;

import com.gestionscolaire.edt.GenerateurEdt.Fixe;
import com.gestionscolaire.edt.GenerateurEdt.Place;
import com.gestionscolaire.edt.GenerateurEdt.Seance;
import com.gestionscolaire.model.PlageHoraire;
import com.gestionscolaire.model.enums.JourSemaine;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class GenerateurEdtTest {

    /** 28 heures : six par jour, quatre le vendredi. */
    private static final List<PlageHoraire> SEMAINE = Stream.of(JourSemaine.LUNDI, JourSemaine.MARDI, JourSemaine.MERCREDI, JourSemaine.JEUDI, JourSemaine.VENDREDI)
            .flatMap(j -> IntStream.of(8, 9, 10, 11, 15, 16).filter(h -> j != JourSemaine.VENDREDI || h < 12).mapToObj(h -> heure(j, h))).toList();

    @Test
    void uneEcoleDeVingtClassesPresquePleineSePlaceSansConflit() {
        // 20 classes de 26 heures sur 28, neuf matières, une salle par classe et un seul laboratoire.
        int[] heures = {5, 5, 4, 3, 3, 2, 2, 1, 1};
        List<UUID> matieres = ids(heures.length), salles = ids(20);
        UUID labo = UUID.randomUUID();
        List<Seance> seances = new ArrayList<>();
        for (int m = 0; m < heures.length; m++) {
            int parEnseignant = Math.max(1, 20 / heures[m]);
            List<UUID> enseignants = ids(20 / parEnseignant + 1);
            for (int c = 0; c < 20; c++) {
                UUID classe = new UUID(7, c);
                for (int h = 0; h < heures[m]; h++) {
                    seances.add(new Seance(List.of(classe), matieres.get(m), enseignants.get(c / parEnseignant), SEMAINE, m == 7 ? List.of(labo) : List.of(salles.get(c))));
                }
            }
        }
        Place[] places = new GenerateurEdt(seances, List.of(), 6000).placer();
        assertThat(places).hasSize(520).doesNotContainNull();
        verifier(seances, places);
    }

    @Test
    void unCoursGenantSeDeplacePourLaisserSaPlace() {
        UUID classe = UUID.randomUUID(), vacataire = UUID.randomUUID(), salle = UUID.randomUUID();
        List<PlageHoraire> lundi = SEMAINE.subList(0, 2);
        // Le vacataire ne vient qu'à 8 h ; l'autre cours et un cours fixe ne laissent qu'une solution.
        List<Seance> seances = List.of(new Seance(List.of(classe), UUID.randomUUID(), UUID.randomUUID(), lundi, List.of(salle)),
                new Seance(List.of(classe), UUID.randomUUID(), vacataire, lundi.subList(0, 1), List.of(salle)));
        Place[] places = new GenerateurEdt(seances, List.of(), 1000).placer();
        assertThat(places[1].heure()).isEqualTo(lundi.get(0));
        assertThat(places[0].heure()).isEqualTo(lundi.get(1));
    }

    @Test
    void unCoursFixeNeBougePasEtCeQuiNeTientPasResteVide() {
        UUID classe = UUID.randomUUID(), salle = UUID.randomUUID();
        PlageHoraire seule = SEMAINE.get(0);
        Place[] places = new GenerateurEdt(List.of(new Seance(List.of(classe), UUID.randomUUID(), UUID.randomUUID(), List.of(seule), List.of(salle))),
                List.of(new Fixe(List.of(classe), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), seule)), 1000).placer();
        assertThat(places).containsExactly((Place) null);
    }

    @Test
    void desHeuresQuiSeChevauchentSansEtreEgalesSontUnConflit() {
        UUID enseignant = UUID.randomUUID();
        PlageHoraire a = heure(JourSemaine.LUNDI, 8), b = new PlageHoraire(JourSemaine.LUNDI, LocalTime.of(8, 30), LocalTime.of(9, 30));
        Place[] places = new GenerateurEdt(List.of(new Seance(ids(1), UUID.randomUUID(), enseignant, List.of(a), ids(1)), new Seance(ids(1), UUID.randomUUID(), enseignant, List.of(b), ids(1))),
                List.of(), 1000).placer();
        assertThat(Stream.of(places).filter(Objects::nonNull)).hasSize(1);
    }

    private static void verifier(List<Seance> seances, Place[] places) {
        for (int i = 0; i < places.length; i++) {
            for (int j = i + 1; j < places.length; j++) {
                if (places[i].heure().chevauche(places[j].heure())) {
                    assertThat(seances.get(i).classes()).doesNotContainAnyElementsOf(seances.get(j).classes());
                    assertThat(seances.get(i).enseignant()).isNotEqualTo(seances.get(j).enseignant());
                    assertThat(places[i].salle()).isNotEqualTo(places[j].salle());
                }
            }
        }
    }

    private static PlageHoraire heure(JourSemaine jour, int h) {
        return new PlageHoraire(jour, LocalTime.of(h, 0), LocalTime.of(h + 1, 0));
    }

    private static List<UUID> ids(int n) {
        return Stream.generate(UUID::randomUUID).limit(n).toList();
    }
}
