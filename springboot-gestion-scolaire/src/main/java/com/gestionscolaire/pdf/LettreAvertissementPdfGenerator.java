package com.gestionscolaire.pdf;

import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Etablissement;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Génère le PDF d'une lettre d'avertissement pour absences répétées, adressée aux parents/tuteurs - cf. ABS-08. */
public final class LettreAvertissementPdfGenerator {

    private static final float MARGE = 50f;
    private static final float LARGEUR_PAGE = PDRectangle.A4.getWidth();
    private static final float HAUTEUR_PAGE = PDRectangle.A4.getHeight();
    private static final float TAILLE_CORPS = 11f;

    private LettreAvertissementPdfGenerator() {
    }

    public static byte[] generer(Eleve eleve, Classe classe, LocalDate debut, LocalDate fin, String contenu,
                                  Etablissement etablissement) {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);

            try (PDPageContentStream cs = new PDPageContentStream(document, page)) {
                float y = HAUTEUR_PAGE - MARGE;
                float largeurUtile = LARGEUR_PAGE - 2 * MARGE;

                texte(cs, etablissement != null ? etablissement.getNom() : "Établissement scolaire",
                        MARGE, y, PDType1Font.HELVETICA_BOLD, 13);
                y -= 28;
                texte(cs, "Fait le " + LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")),
                        MARGE, y, PDType1Font.HELVETICA, 10);
                y -= 28;

                texte(cs, "À l'attention des parents/tuteurs de " + eleve.getPrenom() + " " + eleve.getNom()
                        + (classe != null ? " (" + classe.getNom() + ")" : ""), MARGE, y, PDType1Font.HELVETICA_BOLD, 11);
                y -= 16;
                texte(cs, "Objet : avertissement pour absences répétées (période du " + debut + " au " + fin + ")",
                        MARGE, y, PDType1Font.HELVETICA_OBLIQUE, 10);
                y -= 32;

                for (String paragraphe : contenu.split("\n")) {
                    for (String ligne : decouperEnLignes(paragraphe, PDType1Font.HELVETICA, TAILLE_CORPS, largeurUtile)) {
                        if (y < MARGE) break;
                        texte(cs, ligne, MARGE, y, PDType1Font.HELVETICA, TAILLE_CORPS);
                        y -= 16;
                    }
                    y -= 4;
                    if (y < MARGE) break; // garde-fou simple : pas de gestion multi-page dans cette version
                }
            }

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            document.save(baos);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Erreur lors de la génération du PDF de la lettre d'avertissement", e);
        }
    }

    /** Découpe un paragraphe en lignes ne dépassant pas la largeur utile de la page (mots entiers). */
    private static List<String> decouperEnLignes(String paragraphe, PDType1Font police, float taille, float largeurMax) throws IOException {
        List<String> lignes = new ArrayList<>();
        if (paragraphe.isBlank()) {
            lignes.add("");
            return lignes;
        }
        StringBuilder ligneActuelle = new StringBuilder();
        for (String mot : paragraphe.trim().split("\\s+")) {
            String essai = ligneActuelle.isEmpty() ? mot : ligneActuelle + " " + mot;
            if (police.getStringWidth(essai) / 1000f * taille > largeurMax && !ligneActuelle.isEmpty()) {
                lignes.add(ligneActuelle.toString());
                ligneActuelle = new StringBuilder(mot);
            } else {
                ligneActuelle = new StringBuilder(essai);
            }
        }
        if (!ligneActuelle.isEmpty()) {
            lignes.add(ligneActuelle.toString());
        }
        return lignes;
    }

    private static void texte(PDPageContentStream cs, String contenu, float x, float y, PDType1Font police, float taille) throws IOException {
        cs.beginText();
        cs.setFont(police, taille);
        cs.newLineAtOffset(x, y);
        cs.showText(contenu != null ? contenu : "");
        cs.endText();
    }
}
