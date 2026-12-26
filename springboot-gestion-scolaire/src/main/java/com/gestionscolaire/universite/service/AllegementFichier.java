package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.cos.COSBase;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.graphics.PDXObject;
import org.apache.pdfbox.pdmodel.graphics.form.PDFormXObject;
import org.apache.pdfbox.pdmodel.graphics.image.JPEGFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * Réduit les photos et les scans, qui font presque tout le poids d'un document (EF-CRS-06). Un fichier Office est déjà
 * compressé. Le document reçu est gardé tel quel s'il ne se lit pas, s'il est signé, ou si le gain est faible.
 */
@Slf4j
final class AllegementFichier {

    /** Assez pour imprimer une page A4 nette : environ 170 points par pouce. */
    private static final int COTE_MAX = 2000;
    private static final long PIXELS_MAX = 40_000_000;
    private static final float QUALITE = 0.75f;
    /** Une image déjà légère n'est pas dégradée pour rien. */
    private static final int IMAGE_LEGERE = 100_000;
    /** Un gros document ne fait pas attendre plus longtemps. */
    private static final long DUREE_MAX = 15_000;

    private AllegementFichier() {
    }

    static byte[] alleger(String type, byte[] octets) {
        if (type.startsWith("image/")) {
            verifierLisible(octets);
        }
        try {
            byte[] reduit = switch (type) {
                case "image/jpeg" -> photo(octets);
                case "image/png" -> capture(octets);
                case "application/pdf" -> pdf(octets);
                default -> octets;
            };
            return reduit.length < octets.length * 0.9 ? reduit : octets;
        } catch (IOException | RuntimeException e) {
            log.warn("Document gardé sans compression : {}", e.toString());
            return octets;
        }
    }

    private static void verifierLisible(byte[] octets) {
        try {
            FichierImporte.verifierPixels(octets);
        } catch (IOException | NoSuchElementException e) {
            throw new RegleGestionException("Cette image est illisible : enregistrez-la à nouveau, puis réessayez.");
        }
    }

    private static byte[] photo(byte[] octets) throws IOException {
        BufferedImage image = lire(octets);
        return jpeg(redresser(reduire(image, BufferedImage.TYPE_INT_RGB), orientation(octets)));
    }

    private static byte[] capture(byte[] octets) throws IOException {
        BufferedImage image = lire(octets);
        if (Math.max(image.getWidth(), image.getHeight()) <= COTE_MAX) {
            return octets;
        }
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(reduire(image, image.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB), "png", png);
        return png.toByteArray();
    }

    private static BufferedImage lire(byte[] octets) throws IOException {
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(octets));
        if (image == null) {
            throw new IOException("Image illisible");
        }
        return image;
    }

    private static BufferedImage reduire(BufferedImage source, int type) {
        double echelle = Math.min(1, (double) COTE_MAX / Math.max(source.getWidth(), source.getHeight()));
        int largeur = Math.max(1, (int) Math.round(source.getWidth() * echelle));
        int hauteur = Math.max(1, (int) Math.round(source.getHeight() * echelle));
        BufferedImage image = new BufferedImage(largeur, hauteur, type);
        Graphics2D g = image.createGraphics();
        if (type == BufferedImage.TYPE_INT_RGB) {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, largeur, hauteur);
        }
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(source, 0, 0, largeur, hauteur, null);
        g.dispose();
        return image;
    }

    private static byte[] jpeg(BufferedImage image) throws IOException {
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        ImageWriter graveur = ImageIO.getImageWritersByFormatName("jpeg").next();
        try (ImageOutputStream flux = ImageIO.createImageOutputStream(sortie)) {
            ImageWriteParam reglage = graveur.getDefaultWriteParam();
            reglage.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            reglage.setCompressionQuality(QUALITE);
            graveur.setOutput(flux);
            graveur.write(null, new IIOImage(image, null, null), reglage);
        } finally {
            graveur.dispose();
        }
        return sortie.toByteArray();
    }

    // --- Sens d'une photo de téléphone ---

    /** Le téléphone range la photo couchée et note comment la tourner ; cette note se perd en la réduisant. */
    private static BufferedImage redresser(BufferedImage image, int orientation) {
        int l = image.getWidth();
        int h = image.getHeight();
        AffineTransform sens = switch (orientation) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, l, 0);
            case 3 -> new AffineTransform(-1, 0, 0, -1, l, h);
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, h);
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);
            case 6 -> new AffineTransform(0, 1, -1, 0, h, 0);
            case 7 -> new AffineTransform(0, -1, -1, 0, h, l);
            case 8 -> new AffineTransform(0, -1, 1, 0, 0, l);
            default -> null;
        };
        if (sens == null) {
            return image;
        }
        BufferedImage droite = new BufferedImage(orientation > 4 ? h : l, orientation > 4 ? l : h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = droite.createGraphics();
        g.drawImage(image, sens, null);
        g.dispose();
        return droite;
    }

    /** Orientation EXIF d'un JPEG, de 1 à 8 ; 1 si elle manque. */
    static int orientation(byte[] o) {
        int i = 2;
        while (i + 4 < o.length && (o[i] & 0xFF) == 0xFF && (o[i + 1] & 0xFF) != 0xDA) {
            int taille = mot(o, i + 2, false);
            if ((o[i + 1] & 0xFF) == 0xE1 && i + 18 < o.length && o[i + 4] == 'E' && o[i + 5] == 'x' && o[i + 6] == 'i' && o[i + 7] == 'f') {
                int tiff = i + 10;
                boolean petit = o[tiff] == 'I';
                int table = tiff + (mot(o, tiff + (petit ? 6 : 4), petit) << 16 | mot(o, tiff + (petit ? 4 : 6), petit));
                int entrees = table < tiff || table + 2 > o.length ? 0 : mot(o, table, petit);
                for (int n = 0; n < entrees && table + 14 + 12 * n <= o.length; n++) {
                    int entree = table + 2 + 12 * n;
                    if (mot(o, entree, petit) == 0x0112) {
                        return mot(o, entree + 8, petit);
                    }
                }
                return 1;
            }
            i += 2 + taille;
        }
        return 1;
    }

    private static int mot(byte[] o, int i, boolean petitBout) {
        int a = o[i] & 0xFF;
        int b = o[i + 1] & 0xFF;
        return petitBout ? b << 8 | a : a << 8 | b;
    }

    // --- PDF ---

    private static byte[] pdf(byte[] octets) throws IOException {
        try (PDDocument document = PDDocument.load(octets)) {
            // Une signature électronique ne survit pas à un nouvel enregistrement.
            if (document.isEncrypted() || !document.getSignatureDictionaries().isEmpty()) {
                return octets;
            }
            Map<COSBase, PDXObject> vus = new HashMap<>();
            long fin = System.currentTimeMillis() + DUREE_MAX;
            for (PDPage page : document.getPages()) {
                alleger(document, page.getResources(), vus, fin);
            }
            ByteArrayOutputStream sortie = new ByteArrayOutputStream();
            document.save(sortie);
            return sortie.toByteArray();
        }
    }

    private static void alleger(PDDocument document, PDResources ressources, Map<COSBase, PDXObject> vus, long fin) throws IOException {
        if (ressources == null) {
            return;
        }
        for (COSName nom : ressources.getXObjectNames()) {
            if (System.currentTimeMillis() > fin) {
                return;
            }
            PDXObject objet = ressources.getXObject(nom);
            if (objet == null) {
                continue;
            }
            COSBase cle = objet.getCOSObject();
            if (!vus.containsKey(cle)) {
                vus.put(cle, objet);
                if (objet instanceof PDFormXObject dessin) {
                    alleger(document, dessin.getResources(), vus, fin);
                } else if (objet instanceof PDImageXObject image) {
                    vus.put(cle, reduite(document, image));
                }
            }
            if (vus.get(cle) != objet) {
                ressources.put(nom, vus.get(cle));
            }
        }
    }

    /** Les images transparentes, en noir et blanc pur ou qui ne se lisent pas restent comme elles sont. */
    private static PDXObject reduite(PDDocument document, PDImageXObject image) {
        int poids = image.getCOSObject().getInt(COSName.LENGTH);
        if (poids < IMAGE_LEGERE || image.isStencil() || image.getBitsPerComponent() != 8 || image.getCOSObject().containsKey(COSName.SMASK)
                || image.getCOSObject().containsKey(COSName.MASK) || (long) image.getWidth() * image.getHeight() > PIXELS_MAX) {
            return image;
        }
        try {
            PDImageXObject reduite = JPEGFactory.createFromImage(document, reduire(image.getImage(), BufferedImage.TYPE_INT_RGB), QUALITE);
            return reduite.getCOSObject().getInt(COSName.LENGTH) < poids * 0.9 ? reduite : image;
        } catch (IOException | RuntimeException e) {
            return image;
        }
    }
}
