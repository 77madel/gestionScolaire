package com.gestionscolaire.pdf;

import org.apache.pdfbox.pdmodel.font.PDType1Font;

import java.io.IOException;

/** Texte écrit avec les polices standard des PDF, qui ne connaissent que l'alphabet latin courant. */
public final class TextePdf {

    private TextePdf() {
    }

    /** Remplace ce que la police du PDF ne sait pas dessiner, au lieu de faire échouer le document. */
    public static String imprimable(String contenu) {
        if (contenu == null) {
            return "";
        }
        StringBuilder resultat = new StringBuilder();
        contenu.codePoints().forEach(cp -> {
            String c = Character.isWhitespace(cp) || Character.isSpaceChar(cp) ? " " : Character.toString(cp);
            try {
                PDType1Font.HELVETICA.encode(c);
                resultat.append(c);
            } catch (IOException | IllegalArgumentException e) {
                resultat.append('?');
            }
        });
        return resultat.toString();
    }
}
