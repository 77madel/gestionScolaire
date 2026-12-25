package com.gestionscolaire.universite.service;

import com.gestionscolaire.pdf.TextePdf;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

import java.io.IOException;

/** Écriture dans une colonne de tableau. */
final class EcriturePdf {

    private EcriturePdf() {
    }

    /** Un texte trop long est réduit, puis coupé, pour rester dans sa colonne. */
    static void ecrire(PDPageContentStream flux, String contenu, float x, float y, PDType1Font police, float taille, float place) throws IOException {
        String texte = TextePdf.imprimable(contenu);
        float corps = taille;
        while (corps > taille - 2 && largeur(police, texte, corps) > place) {
            corps -= 0.5f;
        }
        if (largeur(police, texte, corps) > place) {
            while (!texte.isEmpty() && largeur(police, texte + "...", corps) > place) {
                texte = texte.substring(0, texte.length() - 1);
            }
            texte += "...";
        }
        flux.beginText();
        flux.setFont(police, corps);
        flux.newLineAtOffset(x, y);
        flux.showText(texte);
        flux.endText();
    }

    private static float largeur(PDType1Font police, String texte, float taille) throws IOException {
        return police.getStringWidth(texte) / 1000 * taille;
    }
}
