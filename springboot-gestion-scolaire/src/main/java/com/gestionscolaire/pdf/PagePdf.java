package com.gestionscolaire.pdf;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

import java.io.IOException;
import java.util.List;

/** Écrit de haut en bas, et change de page quand la place manque. */
public final class PagePdf implements AutoCloseable {

    public static final float MARGE = 36;
    public static final float LIGNE = 17;
    private static final PDType1Font NORMAL = PDType1Font.HELVETICA;

    private final PDDocument document;
    private final PDRectangle format;
    private final String pied;
    private PDPageContentStream flux;
    private float y;
    private int numero;

    public PagePdf(PDDocument document, PDRectangle format, String pied) throws IOException {
        this.document = document;
        this.format = format;
        this.pied = pied;
        suivante();
    }

    public float largeur() {
        return format.getWidth() - 2 * MARGE;
    }

    public void suivante() throws IOException {
        if (flux != null) {
            flux.close();
        }
        PDPage page = new PDPage(format);
        document.addPage(page);
        flux = new PDPageContentStream(document, page);
        y = format.getHeight() - 45;
        EcriturePdf.ecrire(flux, pied + ", page " + ++numero, MARGE, 22, NORMAL, 8, largeur());
    }

    public boolean reserver(float hauteur) throws IOException {
        if (y - hauteur >= 40) {
            return false;
        }
        suivante();
        return true;
    }

    public void texte(String texte, PDType1Font police, float taille) throws IOException {
        reserver(taille + 5);
        EcriturePdf.ecrire(flux, texte, MARGE, y, police, taille, largeur());
        y -= taille + 5;
    }

    public void centre(String texte, PDType1Font police, float taille) throws IOException {
        reserver(taille + 5);
        float place = police.getStringWidth(TextePdf.imprimable(texte)) / 1000 * taille;
        EcriturePdf.ecrire(flux, texte, MARGE + Math.max(0, (largeur() - place) / 2), y, police, taille, largeur());
        y -= taille + 5;
    }

    /** Coupe un long texte entre les mots. */
    public void paragraphe(String texte, float taille) throws IOException {
        StringBuilder ligne = new StringBuilder();
        for (String mot : texte.split("\\s+")) {
            if (!ligne.isEmpty() && (ligne.length() + mot.length()) * taille * 0.5f > largeur()) {
                texte(ligne.toString(), NORMAL, taille);
                ligne.setLength(0);
            }
            ligne.append(ligne.isEmpty() ? "" : " ").append(mot);
        }
        texte(ligne.toString(), NORMAL, taille);
    }

    public void rangee(float[] largeurs, PDType1Font police, float taille, boolean fond, List<String> valeurs) throws IOException {
        float x = MARGE;
        for (int i = 0; i < largeurs.length; i++) {
            if (fond) {
                flux.setNonStrokingColor(0.94f, 0.95f, 0.97f);
                flux.addRect(x, y - 5, largeurs[i], LIGNE);
                flux.fill();
                flux.setNonStrokingColor(0f, 0f, 0f);
            }
            flux.setStrokingColor(0.7f, 0.72f, 0.76f);
            flux.addRect(x, y - 5, largeurs[i], LIGNE);
            flux.stroke();
            EcriturePdf.ecrire(flux, valeurs.get(i), x + 3, y, police, taille, largeurs[i] - 6);
            x += largeurs[i];
        }
        y -= LIGNE;
    }

    /** Comme rangee, avec plusieurs lignes par case. */
    public void rangeeHaute(float[] largeurs, PDType1Font police, float taille, List<List<String>> cases, float interligne) throws IOException {
        float hauteur = Math.max(LIGNE, cases.stream().mapToInt(List::size).max().orElse(1) * interligne + 5);
        float x = MARGE, haut = y - 5 + LIGNE;
        flux.setStrokingColor(0.7f, 0.72f, 0.76f);
        for (int i = 0; i < largeurs.length; i++) {
            flux.addRect(x, haut - hauteur, largeurs[i], hauteur);
            flux.stroke();
            float ligne = haut - 1 - interligne;
            for (int l = 0; l < cases.get(i).size(); l++) {
                EcriturePdf.ecrire(flux, cases.get(i).get(l), x + 3, ligne, police, taille, largeurs[i] - 6);
                ligne -= interligne;
            }
            x += largeurs[i];
        }
        y -= hauteur;
    }

    /** Coupe un texte entre les mots pour qu'il tienne dans cette largeur. */
    public static List<String> couper(String texte, PDType1Font police, float taille, float largeur) throws IOException {
        List<String> lignes = new java.util.ArrayList<>();
        String ligne = "";
        for (String mot : texte.strip().split("\\s+")) {
            String essai = ligne.isEmpty() ? mot : ligne + " " + mot;
            if (!ligne.isEmpty() && police.getStringWidth(TextePdf.imprimable(essai)) / 1000 * taille > largeur) {
                lignes.add(ligne);
                ligne = mot;
            } else {
                ligne = essai;
            }
        }
        lignes.add(ligne);
        return lignes;
    }

    /** Des textes côte à côte, sans cadre. */
    public void colonnes(float[] largeurs, PDType1Font police, float taille, List<String> valeurs) throws IOException {
        float x = MARGE;
        for (int i = 0; i < largeurs.length; i++) {
            EcriturePdf.ecrire(flux, valeurs.get(i), x, y, police, taille, largeurs[i] - 6);
            x += largeurs[i];
        }
        y -= LIGNE;
    }

    /** Image carrée ; dy : décalage de son bas par rapport à la ligne courante. */
    public void image(PDImageXObject image, float x, float dy, float cote) throws IOException {
        flux.drawImage(image, x, y + dy, cote, cote);
    }

    /** Des images côte à côte, chacune réduite pour tenir dans sa colonne. Une image absente laisse sa place vide. */
    public void images(float[] largeurs, float hauteur, List<PDImageXObject> images) throws IOException {
        float x = MARGE;
        y -= hauteur;
        for (int i = 0; i < largeurs.length; i++) {
            EcriturePdf.dessiner(flux, images.get(i), x, y, largeurs[i] - 20, hauteur, false);
            x += largeurs[i];
        }
    }

    public void espace(float hauteur) {
        y -= hauteur;
    }

    @Override
    public void close() throws IOException {
        flux.close();
    }
}
