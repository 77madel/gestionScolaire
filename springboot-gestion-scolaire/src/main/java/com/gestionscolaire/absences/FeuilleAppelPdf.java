package com.gestionscolaire.absences;

import com.gestionscolaire.dto.AbsencesDtos.*;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.pdf.PagePdf;
import com.gestionscolaire.model.enums.DemiJournee;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/** Feuilles de secours : l'appel se fait au stylo, puis la surveillance le recopie (ABS-12). */
final class FeuilleAppelPdf {

    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("EEEE dd/MM/yyyy", Locale.FRENCH), COURT = DateTimeFormatter.ofPattern("EEE dd", Locale.FRENCH);

    private FeuilleAppelPdf() {
    }

    static byte[] generer(AppelsDto semaine) {
        if (semaine.cours().isEmpty()) {
            throw new RegleGestionException("Cette classe n'a pas cours cette semaine.");
        }
        String classe = semaine.cours().get(0).classe();
        List<EleveAppelDto> eleves = semaine.classes().get(0).eleves();
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            // Par demi-journée, la semaine tient sur une feuille ; sinon une feuille par jour.
            boolean demi = semaine.cours().stream().allMatch(c -> c.creneauId() == null);
            Collection<List<CoursAppelDto>> feuilles = demi ? List.of(semaine.cours()) : semaine.cours().stream().collect(Collectors.groupingBy(CoursAppelDto::date, TreeMap::new, Collectors.toList())).values();
            for (List<CoursAppelDto> cours : feuilles) {
                LocalDate jour = cours.get(0).date();
                String titre = "Feuille d'appel, " + classe + ", " + (demi ? "semaine du " : "") + JOUR.format(jour);
                try (PagePdf page = new PagePdf(document, new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth()), titre)) {
                    page.texte(titre, PDType1Font.HELVETICA_BOLD, 13);
                    page.texte("A : absent. R et minutes : en retard. Laissez vide pour un élève présent.", PDType1Font.HELVETICA, 9);
                    page.espace(8);
                    float[] largeurs = new float[cours.size() + 2];
                    largeurs[0] = 24;
                    largeurs[1] = 190;
                    Arrays.fill(largeurs, 2, largeurs.length, (page.largeur() - 214) / cours.size());
                    page.rangee(largeurs, PDType1Font.HELVETICA_BOLD, 8, true, ligne("N°", "Élève", cours.stream().map(c -> demi ? COURT.format(c.date()) + (c.demiJournee() == DemiJournee.MATIN ? " matin" : " soir") : c.debut() + " " + c.matiere()).toList()));
                    int n = 0;
                    for (EleveAppelDto e : eleves) {
                        page.rangee(largeurs, PDType1Font.HELVETICA, 9, false, ligne(String.valueOf(++n), e.nom() + " " + e.prenom(), cours.stream().map(c -> "").toList()));
                    }
                    page.rangee(largeurs, PDType1Font.HELVETICA, 8, false, ligne("", "Signature", cours.stream().map(c -> "").toList()));
                }
            }
            document.save(sortie);
            return sortie.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Feuille d'appel impossible à écrire", e);
        }
    }

    private static List<String> ligne(String numero, String nom, List<String> reste) {
        List<String> valeurs = new ArrayList<>(List.of(numero, nom));
        valeurs.addAll(reste);
        return valeurs;
    }
}
