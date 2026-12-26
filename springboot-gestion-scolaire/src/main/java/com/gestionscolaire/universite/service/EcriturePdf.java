package com.gestionscolaire.universite.service;

import com.gestionscolaire.pdf.TextePdf;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

import java.io.IOException;

/** Écriture et dessin dans une place limitée. */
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

    /** Dessine une image entière dans un cadre, sans la déformer. Sans image, rien n'est dessiné. */
    static void dessiner(PDPageContentStream flux, PDImageXObject image, float x, float y, float largeur, float hauteur, boolean centree) throws IOException {
        if (image == null) {
            return;
        }
        float echelle = Math.min(largeur / image.getWidth(), hauteur / image.getHeight());
        float l = image.getWidth() * echelle;
        float h = image.getHeight() * echelle;
        flux.drawImage(image, centree ? x + (largeur - l) / 2 : x, centree ? y + (hauteur - h) / 2 : y, l, h);
    }

    private static float largeur(PDType1Font police, String texte, float taille) throws IOException {
        return police.getStringWidth(texte) / 1000 * taille;
    }
}
