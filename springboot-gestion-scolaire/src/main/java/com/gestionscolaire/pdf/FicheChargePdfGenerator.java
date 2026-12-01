package com.gestionscolaire.pdf;

import com.gestionscolaire.model.AffectationEnseignant;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Enseignant;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Génère la fiche de charge horaire d'un enseignant (classes, matières, volumes horaires) - cf. CLS-08. */
public final class FicheChargePdfGenerator {

    private static final float MARGE = 40f;
    private static final float LARGEUR_PAGE = PDRectangle.A4.getWidth();
    private static final float HAUTEUR_PAGE = PDRectangle.A4.getHeight();

    private FicheChargePdfGenerator() {
    }

    public static byte[] generer(Enseignant enseignant, AnneeScolaire anneeScolaire, List<AffectationEnseignant> affectations) {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);

            try (PDPageContentStream cs = new PDPageContentStream(document, page)) {
                float y = HAUTEUR_PAGE - MARGE;

                texte(cs, "Fiche de charge horaire", MARGE, y, PDType1Font.HELVETICA_BOLD, 16);
                y -= 22;
                texte(cs, "Année scolaire : " + (anneeScolaire != null ? anneeScolaire.getLibelle() : "-"),
                        MARGE, y, PDType1Font.HELVETICA, 10);
                y -= 24;

                texte(cs, enseignant.getPrenom() + " " + enseignant.getNom(), MARGE, y, PDType1Font.HELVETICA_BOLD, 13);
                y -= 16;
                texte(cs, "Matricule : " + enseignant.getMatriculeEnseignant()
                        + (enseignant.getSpecialite() != null ? "   —   Spécialité : " + enseignant.getSpecialite() : ""),
                        MARGE, y, PDType1Font.HELVETICA, 10);
                y -= 25;

                float xClasse = MARGE;
                float xMatiere = MARGE + 180;
                float xVolume = MARGE + 380;
                float largeurTableau = LARGEUR_PAGE - 2 * MARGE;

                texte(cs, "Classe", xClasse, y, PDType1Font.HELVETICA_BOLD, 10);
                texte(cs, "Matière", xMatiere, y, PDType1Font.HELVETICA_BOLD, 10);
                texte(cs, "Vol. horaire/sem.", xVolume, y, PDType1Font.HELVETICA_BOLD, 10);
                y -= 8;
                cs.setLineWidth(0.7f);
                cs.moveTo(MARGE, y);
                cs.lineTo(MARGE + largeurTableau, y);
                cs.stroke();
                y -= 16;

                BigDecimal total = BigDecimal.ZERO;
                for (AffectationEnseignant affectation : affectations) {
                    texte(cs, affectation.getClasse().getNom(), xClasse, y, PDType1Font.HELVETICA, 10);
                    texte(cs, affectation.getMatiere().getLibelle(), xMatiere, y, PDType1Font.HELVETICA, 10);
                    texte(cs, affectation.getVolumeHoraire() + " h", xVolume, y, PDType1Font.HELVETICA, 10);
                    total = total.add(affectation.getVolumeHoraire());
                    y -= 18;
                    if (y < MARGE + 80) break; // garde-fou simple : pas de gestion multi-page dans cette version
                }

                if (affectations.isEmpty()) {
                    texte(cs, "Aucune affectation pour cet enseignant cette année.", xClasse, y, PDType1Font.HELVETICA_OBLIQUE, 10);
                    y -= 18;
                }

                y -= 6;
                cs.moveTo(MARGE, y + 10);
                cs.lineTo(MARGE + largeurTableau, y + 10);
                cs.stroke();

                texte(cs, "Charge horaire totale : " + total + " h / semaine"
                                + (enseignant.getVolumeHoraireMax() != null ? " (maximum autorisé : " + enseignant.getVolumeHoraireMax() + " h)" : ""),
                        MARGE, y - 10, PDType1Font.HELVETICA_BOLD, 11);

                texte(cs, "Document généré le " + java.time.LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")),
                        MARGE, MARGE, PDType1Font.HELVETICA_OBLIQUE, 8);
            }

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            document.save(baos);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Erreur lors de la génération de la fiche de charge", e);
        }
    }

    private static void texte(PDPageContentStream cs, String contenu, float x, float y, PDType1Font police, float taille) throws IOException {
        cs.beginText();
        cs.setFont(police, taille);
        cs.newLineAtOffset(x, y);
        cs.showText(contenu != null ? contenu : "");
        cs.endText();
    }
}
