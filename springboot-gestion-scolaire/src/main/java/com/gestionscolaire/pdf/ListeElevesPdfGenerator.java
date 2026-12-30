package com.gestionscolaire.pdf;

import com.gestionscolaire.model.Inscription;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Génère la liste des élèves inscrits (export PDF, filtrable par classe/niveau/statut). */
public final class ListeElevesPdfGenerator {

    private static final float MARGE = 40f;
    private static final float LARGEUR_PAGE = PDRectangle.A4.getWidth();
    private static final float HAUTEUR_PAGE = PDRectangle.A4.getHeight();
    private static final float BAS_DE_PAGE = MARGE + 30f;

    private static final float X_MATRICULE = MARGE;
    private static final float X_NOM = MARGE + 90;
    private static final float X_PRENOM = MARGE + 180;
    private static final float X_SEXE = MARGE + 275;
    private static final float X_CLASSE = MARGE + 310;
    private static final float X_NIVEAU = MARGE + 390;
    private static final float X_STATUT = MARGE + 460;

    private ListeElevesPdfGenerator() {
    }

    public static byte[] generer(List<Inscription> inscriptions, String titre) {
        try (PDDocument document = new PDDocument()) {
            PDPage[] page = {new PDPage(PDRectangle.A4)};
            document.addPage(page[0]);
            PDPageContentStream[] cs = {new PDPageContentStream(document, page[0])};
            float[] y = {HAUTEUR_PAGE - MARGE};

            texte(cs[0], titre, MARGE, y[0], PDType1Font.HELVETICA_BOLD, 14);
            y[0] -= 18;
            texte(cs[0], "Généré le " + java.time.LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")),
                    MARGE, y[0], PDType1Font.HELVETICA, 9);
            y[0] -= 20;
            texte(cs[0], inscriptions.size() + " élève(s)", MARGE, y[0], PDType1Font.HELVETICA, 9);
            y[0] -= 20;

            y[0] = enteteTableau(cs[0], y[0]);

            for (Inscription inscription : inscriptions) {
                if (y[0] < BAS_DE_PAGE) {
                    cs[0].close();
                    page[0] = new PDPage(PDRectangle.A4);
                    document.addPage(page[0]);
                    cs[0] = new PDPageContentStream(document, page[0]);
                    y[0] = HAUTEUR_PAGE - MARGE;
                    y[0] = enteteTableau(cs[0], y[0]);
                }

                texte(cs[0], inscription.getEleve().getMatricule(), X_MATRICULE, y[0], PDType1Font.HELVETICA, 8);
                texte(cs[0], tronquer(inscription.getEleve().getNom(), 18), X_NOM, y[0], PDType1Font.HELVETICA, 8);
                texte(cs[0], tronquer(inscription.getEleve().getPrenom(), 18), X_PRENOM, y[0], PDType1Font.HELVETICA, 8);
                texte(cs[0], String.valueOf(inscription.getEleve().getSexe()), X_SEXE, y[0], PDType1Font.HELVETICA, 8);
                texte(cs[0], inscription.getClasse().getNom(), X_CLASSE, y[0], PDType1Font.HELVETICA, 8);
                texte(cs[0], inscription.getClasse().getNiveau().getLibelle(), X_NIVEAU, y[0], PDType1Font.HELVETICA, 8);
                texte(cs[0], libelleStatut(inscription.getEleve().getStatutScolarite()), X_STATUT, y[0], PDType1Font.HELVETICA, 8);
                y[0] -= 15;
            }

            cs[0].close();

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            document.save(baos);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Erreur lors de la génération de la liste des élèves", e);
        }
    }

    private static float enteteTableau(PDPageContentStream cs, float y) throws IOException {
        texte(cs, "Matricule", X_MATRICULE, y, PDType1Font.HELVETICA_BOLD, 9);
        texte(cs, "Nom", X_NOM, y, PDType1Font.HELVETICA_BOLD, 9);
        texte(cs, "Prénom", X_PRENOM, y, PDType1Font.HELVETICA_BOLD, 9);
        texte(cs, "Sexe", X_SEXE, y, PDType1Font.HELVETICA_BOLD, 9);
        texte(cs, "Classe", X_CLASSE, y, PDType1Font.HELVETICA_BOLD, 9);
        texte(cs, "Niveau", X_NIVEAU, y, PDType1Font.HELVETICA_BOLD, 9);
        texte(cs, "Statut", X_STATUT, y, PDType1Font.HELVETICA_BOLD, 9);
        y -= 10;
        cs.setLineWidth(0.7f);
        cs.moveTo(MARGE, y);
        cs.lineTo(LARGEUR_PAGE - MARGE, y);
        cs.stroke();
        return y - 12;
    }

    private static String libelleStatut(Object statut) {
        if (statut == null) return "-";
        return switch (statut.toString()) {
            case "ACTIF" -> "Actif";
            case "EN_ATTENTE_DECISION" -> "En attente de décision";
            case "EN_ATTENTE_PASSAGE" -> "En attente de passage";
            case "REDOUBLANT" -> "Redoublant";
            case "SORTI" -> "Sorti";
            default -> statut.toString();
        };
    }

    private static void texte(PDPageContentStream cs, String contenu, float x, float y, PDType1Font police, float taille) throws IOException {
        cs.beginText();
        cs.setFont(police, taille);
        cs.newLineAtOffset(x, y);
        cs.showText(TextePdf.imprimable(contenu));
        cs.endText();
    }

    private static String tronquer(String texte, int max) {
        if (texte == null) return "";
        return texte.length() > max ? texte.substring(0, max - 1) + "…" : texte;
    }
}
