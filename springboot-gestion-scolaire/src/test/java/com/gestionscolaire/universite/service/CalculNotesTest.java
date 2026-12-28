package com.gestionscolaire.universite.service;

import com.gestionscolaire.universite.model.AbsenceJustifiee;
import com.gestionscolaire.universite.model.Arrondi;
import com.gestionscolaire.universite.model.EtatNote;
import com.gestionscolaire.universite.model.NoteRetenue;
import com.gestionscolaire.universite.model.RattrapageRemplace;
import com.gestionscolaire.universite.model.ReglesEvaluation;
import com.gestionscolaire.universite.model.TypeEvaluation;
import com.gestionscolaire.universite.service.CalculNotes.Epreuve;
import com.gestionscolaire.universite.service.CalculNotes.EtatEc;
import com.gestionscolaire.universite.service.CalculNotes.EtatUe;
import com.gestionscolaire.universite.service.CalculNotes.NotesEc;
import com.gestionscolaire.universite.service.CalculNotes.NotesUe;
import com.gestionscolaire.universite.service.CalculNotes.ResultatSemestre;
import com.gestionscolaire.universite.service.CalculNotes.ResultatUe;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Règles de calcul RG-EVA-01 à 09, sur l'exemple 6.2.1 du cahier des charges. */
class CalculNotesTest {

    private static final NotesEc EC31 = ec("EC31", 2, note("10"), note("7.5"), null);
    private static final NotesEc EC32 = ec("EC32", 2, note("11"), note("9"), null);

    private static final List<NotesUe> EXEMPLE = List.of(
            ue(6, ec("EC11", 2, note("12"), note("9"), null), ec("EC12", 1, note("8"), note("11"), null)),
            ue(6, ec("EC21", 1, note("14"), note("12.5"), null), ec("EC22", 1, note("7"), note("8"), null)),
            ue(8, EC31, EC32),
            ue(10, ec("EC41", 3, note("13"), note("14"), null), ec("EC42", 2, note("9"), note("10"), null)));

    @Test
    void exempleDuCahierDesCharges() {
        ReglesEvaluation regles = new ReglesEvaluation();
        ResultatSemestre r = CalculNotes.semestre(EXEMPLE, regles, 1);

        assertThat(r.ues()).extracting(ue -> Arrondi.CENTIEME.appliquer(ue.moyenne()).toString()).containsExactly("10.07", "10.35", "9.15", "12.00");
        assertThat(r.ues()).extracting(ResultatUe::etat).containsExactly(EtatUe.VALIDEE, EtatUe.VALIDEE, EtatUe.NON_VALIDEE, EtatUe.VALIDEE);
        assertThat(r.ues().get(0).ecs()).extracting(ec -> CalculNotes.auCentieme(ec.moyenne()).toString()).containsExactly("10.20", "9.80");
        assertThat(r.creditsAcquis()).isEqualTo(22);
        assertThat(r.credits()).isEqualTo(30);
        assertThat(Arrondi.CENTIEME.appliquer(r.moyenne())).isEqualByComparingTo("10.52");
        assertThat(CalculNotes.aRepasser(r.ues().get(2), regles)).containsExactly(EC31.id(), EC32.id());
        assertThat(CalculNotes.aRepasser(r.ues().get(0), regles)).isEmpty();
    }

    @Test
    void laCompensationEntreUeEstUnChoix() {
        ReglesEvaluation regles = ReglesEvaluation.builder().compensationEntreUe(true).build();
        ResultatSemestre r = CalculNotes.semestre(EXEMPLE, regles, 1);
        assertThat(r.creditsAcquis()).isEqualTo(30);
        assertThat(r.ues().get(2).etat()).isEqualTo(EtatUe.COMPENSEE);

        regles.setMoyenneUeMinimum(new BigDecimal("9.5"));
        assertThat(CalculNotes.semestre(EXEMPLE, regles, 1).creditsAcquis()).isEqualTo(22);
        // Une note éliminatoire empêche de valider l'UE, seule ou par compensation : EC 2.2 et EC 3.1 sont en dessous.
        regles.setMoyenneUeMinimum(null);
        regles.setNoteEliminatoire(new BigDecimal("8.6"));
        assertThat(CalculNotes.semestre(EXEMPLE, regles, 1).creditsAcquis()).isEqualTo(16);
    }

    @Test
    void sansCompensationDansLUeChaqueEcDoitEtreReussi() {
        ResultatSemestre r = CalculNotes.semestre(EXEMPLE, ReglesEvaluation.builder().compensationDansUe(false).build(), 1);
        assertThat(r.creditsAcquis()).isZero();
        assertThat(r.ues().get(0).moyenne()).isNotNull();
    }

    @Test
    void lArrondiSAppliqueUneSeuleFoisSurLaMoyenneFinale() {
        // 9,994 et 10,004 ne deviennent pas 9,99 et 10,00 avant d'être réunis.
        assertThat(Arrondi.CENTIEME.appliquer(new BigDecimal("9.995"))).isEqualByComparingTo("10.00");
        assertThat(Arrondi.QUART.appliquer(new BigDecimal("9.88"))).isEqualByComparingTo("10.00");
        assertThat(Arrondi.DEMI.appliquer(new BigDecimal("9.74"))).isEqualByComparingTo("9.50");
        List<NotesUe> juste = List.of(ue(30, ec("EC", 1, note("9.7"), note("9.8"), null)));
        assertThat(CalculNotes.semestre(juste, new ReglesEvaluation(), 1).creditsAcquis()).isZero();
        assertThat(CalculNotes.semestre(juste, ReglesEvaluation.builder().arrondi(Arrondi.DEMI).build(), 1).creditsAcquis()).isEqualTo(30);
    }

    @Test
    void uneCaseVideNEstJamaisUnZero() {
        assertThat(premiereUe(ec("EC", 1, note("20"), epreuve(null, null), null), new ReglesEvaluation()).etat()).isEqualTo(EtatUe.INCOMPLETE);
        // Une absence non justifiée et une copie non remise valent zéro (RG-EVA-09).
        for (EtatNote etat : List.of(EtatNote.ABSENT, EtatNote.NON_REMISE)) {
            assertThat(premiereUe(ec("EC", 1, note("20"), epreuve(etat, null), null), new ReglesEvaluation()).moyenne()).isEqualByComparingTo("8");
        }
    }

    @Test
    void absenceJustifieeSelonLeReglement() {
        NotesEc controleManque = ec("EC", 1, epreuve(EtatNote.ABSENT_JUSTIFIE, null), note("12"), null);
        ResultatUe aRemplacer = premiereUe(controleManque, new ReglesEvaluation());
        assertThat(aRemplacer.ecs().get(0).etat()).isEqualTo(EtatEc.A_REMPLACER);
        assertThat(aRemplacer.etat()).isEqualTo(EtatUe.NON_VALIDEE);
        assertThat(CalculNotes.aRepasser(aRemplacer, new ReglesEvaluation())).containsExactly(controleManque.id());

        ReglesEvaluation neutralisee = ReglesEvaluation.builder().absenceJustifiee(AbsenceJustifiee.NEUTRALISEE).build();
        assertThat(premiereUe(controleManque, neutralisee).moyenne()).isEqualByComparingTo("12");
        // Un examen ne se neutralise pas, ni le seul contrôle d'un EC sans examen.
        assertThat(premiereUe(ec("EC", 1, note("12"), epreuve(EtatNote.ABSENT_JUSTIFIE, null), null), neutralisee).moyenne()).isNull();
        NotesEc sansExamen = new NotesEc(UUID.randomUUID(), "TP", "TP", BigDecimal.ONE, 100,
                List.of(new Epreuve(TypeEvaluation.TP, 100, BigDecimal.TEN, EtatNote.ABSENT_JUSTIFIE, null)), null);
        assertThat(premiereUe(sansExamen, neutralisee).moyenne()).isNull();
    }

    @Test
    void lesPoidsEtLeBaremeSontRespectes() {
        NotesEc ec = new NotesEc(UUID.randomUUID(), "EC", "EC", BigDecimal.ONE, 40, List.of(
                new Epreuve(TypeEvaluation.DEVOIR, 25, BigDecimal.TEN, EtatNote.NOTE, new BigDecimal("5")),
                new Epreuve(TypeEvaluation.TP, 75, BigDecimal.valueOf(40), EtatNote.NOTE, new BigDecimal("30")),
                new Epreuve(TypeEvaluation.EXAMEN, 100, BigDecimal.valueOf(20), EtatNote.NOTE, new BigDecimal("10"))), null);
        // Contrôle continu : 10 x 25 % + 15 x 75 % = 13,75 ; EC : 13,75 x 40 % + 10 x 60 % = 11,5.
        assertThat(premiereUe(ec, new ReglesEvaluation()).moyenne()).isEqualByComparingTo("11.5");
        // Des poids qui ne font pas 100 % ne donnent pas de moyenne.
        NotesEc incomplet = new NotesEc(ec.id(), "EC", "EC", BigDecimal.ONE, 40, ec.epreuves().subList(1, 3), null);
        assertThat(premiereUe(incomplet, new ReglesEvaluation()).etat()).isEqualTo(EtatUe.INCOMPLETE);
    }

    @Test
    void rattrapageSelonLeReglement() {
        ReglesEvaluation regles = new ReglesEvaluation();
        // EC 3.1 : contrôle continu 10, examen 7,5. Au rattrapage : 12, puis 5.
        assertThat(apresRattrapage("12", regles)).isEqualByComparingTo("11.2");
        assertThat(apresRattrapage("5", regles)).isEqualByComparingTo("8.5");
        regles.setNoteRetenue(NoteRetenue.DERNIERE);
        assertThat(apresRattrapage("5", regles)).isEqualByComparingTo("7");
        regles.setRattrapageRemplace(RattrapageRemplace.MOYENNE_EC);
        assertThat(apresRattrapage("12", regles)).isEqualByComparingTo("12");
    }

    @Test
    void lesEcReussisSontGardesOuRepasses() {
        NotesEc reussi = ec("A", 1, note("12"), note("12"), note("2"));
        NotesEc echoue = ec("B", 1, note("4"), note("4"), note("11"));
        ReglesEvaluation regles = ReglesEvaluation.builder().noteRetenue(NoteRetenue.DERNIERE).build();
        List<NotesUe> ues = List.of(ue(30, reussi, echoue));
        assertThat(CalculNotes.aRepasser(CalculNotes.semestre(ues, regles, 1).ues().get(0), regles)).containsExactly(echoue.id());
        // Gardé, l'EC réussi ignore même une note de rattrapage : (12 + 8,2) / 2.
        assertThat(CalculNotes.semestre(ues, regles, 2).ues().get(0).moyenne()).isEqualByComparingTo("10.1");
        assertThat(CalculNotes.semestre(ues, regles, 2).creditsAcquis()).isEqualTo(30);
        regles.setEcConserves(false);
        assertThat(CalculNotes.aRepasser(CalculNotes.semestre(ues, regles, 1).ues().get(0), regles)).containsExactly(reussi.id(), echoue.id());
    }

    @Test
    void lesPointsDeJuryValidentUneUe() {
        ReglesEvaluation regles = ReglesEvaluation.builder().noteRetenue(NoteRetenue.DERNIERE).build();
        NotesEc ec = ec("EC", 1, note("9.5"), note("9.5"), note("2"));
        NotesUe avecPoints = new NotesUe(UUID.randomUUID(), "UE", "UE", 6, List.of(ec), new BigDecimal("0.5"), BigDecimal.ZERO);
        assertThat(CalculNotes.semestre(List.of(avecPoints), regles, 1).creditsAcquis()).isEqualTo(6);
        // Acquise à la première session, l'UE le reste au rattrapage.
        ResultatUe apres = CalculNotes.semestre(List.of(avecPoints), regles, 2).ues().get(0);
        assertThat(apres.etat()).isEqualTo(EtatUe.VALIDEE);
        assertThat(apres.moyenne()).isEqualByComparingTo("10");
        // Une note éliminatoire bloque malgré les points, et la moyenne ne dépasse jamais 20.
        regles.setNoteEliminatoire(new BigDecimal("9.6"));
        assertThat(CalculNotes.semestre(List.of(avecPoints), regles, 1).creditsAcquis()).isZero();
        NotesUe trop = new NotesUe(UUID.randomUUID(), "UE", "UE", 6, List.of(ec("EC", 1, note("19"), note("19"), null)), new BigDecimal("5"), BigDecimal.ZERO);
        assertThat(CalculNotes.semestre(List.of(trop), new ReglesEvaluation(), 1).ues().get(0).moyenne()).isEqualByComparingTo("20");
    }

    @Test
    void uneUeReconnueDonneSesCreditsEtSaNoteSIlYEnAUne() {
        ReglesEvaluation regles = new ReglesEvaluation();
        NotesUe suivie = ue(12, ec("EC", 1, note("11"), note("11"), null));
        NotesUe sansNote = reconnue(18, null);
        CalculNotes.ResultatSemestre r = CalculNotes.semestre(List.of(suivie, sansNote), regles, 1);
        assertThat(r.creditsAcquis()).isEqualTo(30);
        assertThat(r.moyenne()).isEqualByComparingTo("11");
        assertThat(CalculNotes.semestre(List.of(suivie, reconnue(12, "13")), regles, 2).moyenne()).isEqualByComparingTo("12");
        assertThat(CalculNotes.semestre(List.of(sansNote), regles, 1).moyenne()).isNull();
        assertThat(CalculNotes.aRepasser(r.ues().get(1), regles)).isEmpty();
    }

    private static NotesUe reconnue(int credits, String moyenne) {
        return new NotesUe(UUID.randomUUID(), "UE", "UE", credits, List.of(), BigDecimal.ZERO, BigDecimal.ZERO, new CalculNotes.Reconnaissance(moyenne == null ? null : new BigDecimal(moyenne)));
    }

    private static BigDecimal apresRattrapage(String note, ReglesEvaluation regles) {
        NotesEc ec = ec("EC31", 2, note("10"), note("7.5"), note(note));
        return CalculNotes.semestre(List.of(ue(8, ec)), regles, 2).ues().get(0).moyenne();
    }

    private static ResultatUe premiereUe(NotesEc ec, ReglesEvaluation regles) {
        return CalculNotes.semestre(List.of(ue(30, ec)), regles, 1).ues().get(0);
    }

    private static NotesUe ue(int credits, NotesEc... ecs) {
        return new NotesUe(UUID.randomUUID(), "UE", "UE", credits, List.of(ecs));
    }

    /** Un devoir et un examen, à 40 % et 60 %. */
    private static NotesEc ec(String code, int coefficient, Epreuve controle, Epreuve examen, Epreuve rattrapage) {
        return new NotesEc(UUID.randomUUID(), code, code, BigDecimal.valueOf(coefficient), 40, List.of(
                new Epreuve(TypeEvaluation.DEVOIR, 100, controle.bareme(), controle.etat(), controle.valeur()), examen), rattrapage);
    }

    private static Epreuve note(String valeur) {
        return epreuve(EtatNote.NOTE, new BigDecimal(valeur));
    }

    private static Epreuve epreuve(EtatNote etat, BigDecimal valeur) {
        return new Epreuve(TypeEvaluation.EXAMEN, 100, BigDecimal.valueOf(20), etat, valeur);
    }
}
