package com.gestionscolaire.pdf;

import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.service.LigneRecapitulatifAssiduite;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.List;

/** Génère le PDF de l'état récapitulatif d'assiduité (une classe ou un élève, sur une période) - cf. ABS-07. */
public final class RecapitulatifAssiduitePdfGenerator {

    private static final float MARGE = 40f;
    private static final float LARGEUR_PAGE = PDRectangle.A4.getWidth();
    private static final float HAUTEUR_PAGE = PDRectangle.A4.getHeight();

    private RecapitulatifAssiduitePdfGenerator() {
    }

    public static byte[] generer(String titre, LocalDate debut, LocalDate fin,
                                  List<LigneRecapitulatifAssiduite> lignes, Etablissement etablissement) {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);

            try (PDPageContentStream cs = new PDPageContentStream(document, page)) {
                float y = HAUTEUR_PAGE - MARGE;

                texte(cs, etablissement != null ? etablissement.getNom() : "Établissement scolaire",
                        MARGE, y, PDType1Font.HELVETICA_BOLD, 14);
                y -= 22;
                texte(cs, "ÉTAT RÉCAPITULATIF D'ASSIDUITÉ", MARGE, y, PDType1Font.HELVETICA_BOLD, 12);
                y -= 20;
                texte(cs, titre + "   —   Période : du " + debut + " au " + fin, MARGE, y, PDType1Font.HELVETICA, 10);
                y -= 25;

                float xNom = MARGE;
                float xAbsJ = MARGE + 190;
                float xAbsNJ = MARGE + 245;
                float xRetJ = MARGE + 305;
                float xRetNJ = MARGE + 360;
                float xTaux = MARGE + 420;
                float xAlerte = MARGE + 470;
                float largeurTableau = LARGEUR_PAGE - 2 * MARGE;

                cs.setLineWidth(0.7f);
                ligneHorizontale(cs, y + 4, largeurTableau);

                texte(cs, "Élève", xNom, y - 8, PDType1Font.HELVETICA_BOLD, 8);
                texte(cs, "Abs. J.", xAbsJ, y - 8, PDType1Font.HELVETICA_BOLD, 8);
                texte(cs, "Abs. NJ", xAbsNJ, y - 8, PDType1Font.HELVETICA_BOLD, 8);
                texte(cs, "Ret. J.", xRetJ, y - 8, PDType1Font.HELVETICA_BOLD, 8);
                texte(cs, "Ret. NJ", xRetNJ, y - 8, PDType1Font.HELVETICA_BOLD, 8);
                texte(cs, "Taux", xTaux, y - 8, PDType1Font.HELVETICA_BOLD, 8);
                texte(cs, "Alerte", xAlerte, y - 8, PDType1Font.HELVETICA_BOLD, 8);
                y -= 14;
                ligneHorizontale(cs, y, largeurTableau);
                y -= 14;

                for (LigneRecapitulatifAssiduite ligne : lignes) {
                    texte(cs, tronquer(ligne.nom() + " " + ligne.prenom(), 28), xNom, y, PDType1Font.HELVETICA, 8);
                    texte(cs, String.valueOf(ligne.absencesJustifiees()), xAbsJ, y, PDType1Font.HELVETICA, 8);
                    texte(cs, String.valueOf(ligne.absencesNonJustifiees()), xAbsNJ, y, PDType1Font.HELVETICA, 8);
                    texte(cs, String.valueOf(ligne.retardsJustifies()), xRetJ, y, PDType1Font.HELVETICA, 8);
                    texte(cs, String.valueOf(ligne.retardsNonJustifies()), xRetNJ, y, PDType1Font.HELVETICA, 8);
                    texte(cs, ligne.tauxAssiduite() + " %", xTaux, y, PDType1Font.HELVETICA, 8);
                    texte(cs, (ligne.alerteAbsences() || ligne.alerteRetards()) ? "OUI" : "-", xAlerte, y, PDType1Font.HELVETICA, 8);
                    y -= 15;
                    if (y < MARGE + 40) break; // garde-fou simple : pas de gestion multi-page dans cette version
                }
            }

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            document.save(baos);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Erreur lors de la génération du PDF de l'état d'assiduité", e);
        }
    }

    private static void ligneHorizontale(PDPageContentStream cs, float y, float largeur) throws IOException {
        cs.moveTo(MARGE, y);
        cs.lineTo(MARGE + largeur, y);
        cs.stroke();
    }

    private static void texte(PDPageContentStream cs, String contenu, float x, float y, PDType1Font police, float taille) throws IOException {
        cs.beginText();
        cs.setFont(police, taille);
        cs.newLineAtOffset(x, y);
        cs.showText(contenu != null ? contenu : "");
        cs.endText();
    }

    private static String tronquer(String texte, int max) {
        if (texte == null) return "";
        return texte.length() > max ? texte.substring(0, max - 1) + "…" : texte;
    }
}
