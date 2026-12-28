package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.Arrays;

/** Garde l'encre d'une signature scannée : le papier devient transparent, et les marges sont coupées. */
final class DetourageSignature {

    /** Largeur utile à l'impression : environ 8 cm à 300 points par pouce. */
    private static final int COTE_MAX = 1000;
    /** La feuille entière, avant de couper les marges. */
    private static final int FEUILLE_MAX = 3000;
    /** Au-dessus de cette part de la clarté du papier, c'est du papier ; en dessous de l'autre, de l'encre pleine. */
    private static final float PAPIER = 0.82f;
    private static final float ENCRE = 0.5f;
    private static final int PAPIER_MIN = 110;
    private static final int VISIBLE = 100;

    private DetourageSignature() {
    }

    static BufferedImage detourer(BufferedImage source) {
        BufferedImage image = reduire(source, FEUILLE_MAX);
        int l = image.getWidth();
        int h = image.getHeight();
        int[] pixels = image.getRGB(0, 0, l, h, null, 0, l);
        // Un fond déjà transparent est gardé tel quel.
        long transparents = Arrays.stream(pixels).filter(p -> p >>> 24 < 30).count();
        if (transparents < pixels.length / 5) {
            effacerPapier(pixels);
        }
        return reduire(recadrer(pixels, l, h), COTE_MAX);
    }

    private static BufferedImage reduire(BufferedImage source, int coteMax) {
        float echelle = Math.min(1, (float) coteMax / Math.max(source.getWidth(), source.getHeight()));
        BufferedImage image = new BufferedImage(Math.max(1, Math.round(source.getWidth() * echelle)), Math.max(1, Math.round(source.getHeight() * echelle)), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(source, 0, 0, image.getWidth(), image.getHeight(), null);
        g.dispose();
        return image;
    }

    private static void effacerPapier(int[] pixels) {
        int[] papier = {mediane(pixels, 16), mediane(pixels, 8), mediane(pixels, 0)};
        if (Arrays.stream(papier).min().orElse(0) < PAPIER_MIN) {
            throw new RegleGestionException("Le fond est trop sombre : signez sur une feuille blanche, puis scannez ou photographiez en pleine lumière.");
        }
        for (int i = 0; i < pixels.length; i++) {
            int p = pixels[i];
            // La couleur la plus absorbée compte : une encre bleue ou un cachet rouge restent visibles.
            float clarte = Math.min(Math.min((float) (p >> 16 & 255) / papier[0], (float) (p >> 8 & 255) / papier[1]), (float) (p & 255) / papier[2]);
            float opacite = Math.max(0, Math.min(1, (PAPIER - clarte) / (PAPIER - ENCRE)));
            pixels[i] = Math.round(opacite * (p >>> 24)) << 24 | p & 0xFFFFFF;
        }
    }

    /** Couleur du papier : la signature n'occupe qu'une petite part de la feuille. */
    private static int mediane(int[] pixels, int decalage) {
        int[] comptes = new int[256];
        for (int p : pixels) {
            comptes[p >> decalage & 255]++;
        }
        int total = 0;
        int valeur = -1;
        while (total <= pixels.length / 2) {
            total += comptes[++valeur];
        }
        return valeur;
    }

    private static BufferedImage recadrer(int[] pixels, int l, int h) {
        int[] colonnes = new int[l];
        int[] lignes = new int[h];
        int encre = 0;
        for (int i = 0; i < pixels.length; i++) {
            if (pixels[i] >>> 24 > VISIBLE) {
                colonnes[i % l]++;
                lignes[i / l]++;
                encre++;
            }
        }
        // Un grain de poussière isolé ne compte pas.
        int gauche = premier(colonnes);
        int haut = premier(lignes);
        if (encre < 50 || gauche < 0 || haut < 0) {
            throw new RegleGestionException("Aucune signature n'est visible dans ce fichier.");
        }
        if (encre > pixels.length / 2) {
            throw new RegleGestionException("La signature ne se distingue pas du fond : signez sur une feuille blanche.");
        }
        int largeur = dernier(colonnes) - gauche + 1;
        int hauteur = dernier(lignes) - haut + 1;
        BufferedImage resultat = new BufferedImage(largeur, hauteur, BufferedImage.TYPE_INT_ARGB);
        resultat.setRGB(0, 0, largeur, hauteur, pixels, haut * l + gauche, l);
        return resultat;
    }

    private static int premier(int[] comptes) {
        for (int i = 0; i < comptes.length; i++) {
            if (comptes[i] > 1) {
                return i;
            }
        }
        return -1;
    }

    private static int dernier(int[] comptes) {
        int i = comptes.length - 1;
        while (comptes[i] <= 1) {
            i--;
        }
        return i;
    }
}
