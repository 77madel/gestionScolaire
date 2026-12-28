package com.gestionscolaire.universite.service;

import com.gestionscolaire.universite.model.Campagne;
import com.gestionscolaire.universite.model.Candidature;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** Classement des candidats selon les critères de la campagne (EF-ADM-06). */
class ClassementCandidatsTest {

    private final Campagne campagne = Campagne.builder().debut(LocalDate.of(2026, 9, 1)).build();

    private static Candidature candidat(String moyenne, String mention, String serie, Integer annee) {
        return Candidature.builder().diplomeMoyenne(moyenne == null ? null : new BigDecimal(moyenne)).diplomeMention(mention)
                .diplomeSerie(serie).diplomeAnnee(annee).build();
    }

    @Test
    void laMoyenneSeuleParDefaut() {
        ClassementCandidats.Resultat r = ClassementCandidats.calculer(campagne, candidat("14.5", "Bien", "TSE", 2026));
        assertThat(r.points()).isEqualByComparingTo("72.5");
        assertThat(r.detail()).containsExactly("Moyenne (14,50/20) : 72,50 sur 100");
    }

    @Test
    void chaqueCritereComptePourSaPart() {
        campagne.setPoidsMoyenne(40);
        campagne.setPoidsMention(20);
        campagne.setPoidsSerie(30);
        campagne.setPoidsAnciennete(10);
        campagne.setSeriesPreferees("Sciences Exactes ; TSE");
        ClassementCandidats.Resultat r = ClassementCandidats.calculer(campagne, candidat("10", "Très  BIEN", "sciences exactes", 2024));
        assertThat(r.points()).isEqualByComparingTo("76");
        assertThat(r.detail()).containsExactly("Moyenne (10,00/20) : 20,00 sur 40", "Mention (Très  BIEN) : 20,00 sur 20",
                "Série (sciences exactes) : 30,00 sur 30", "Année du diplôme (2024) : 6,00 sur 10");
    }

    @Test
    void uneDonneeAbsenteNeRapporteRien() {
        campagne.setPoidsMoyenne(50);
        campagne.setPoidsAnciennete(50);
        ClassementCandidats.Resultat r = ClassementCandidats.calculer(campagne, candidat(null, null, null, null));
        assertThat(r.points()).isEqualByComparingTo("0");
        assertThat(r.detail().get(0)).contains("non donnée");
        assertThat(ClassementCandidats.calculer(campagne, candidat(null, null, null, 1990)).points()).isEqualByComparingTo("0");
    }
}
