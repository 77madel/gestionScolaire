package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.fichier.SignatureFichier;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Set;

/** Lecture prudente d'une page de PDF ou d'une image que l'université importe. */
final class FichierImporte {

    private static final Set<String> TYPES = Set.of("application/pdf", "image/jpeg", "image/png");
    private static final long TAILLE_MAX = 5 * 1024 * 1024;
    private static final long PIXELS_MAX = 40_000_000;
    /** De la moitié d'une A5 à une A3. */
    private static final float COTE_MIN = 100 * FondsDocument.POINT;
    private static final float COTE_MAX = 425 * FondsDocument.POINT;

    record Contenu(byte[] octets, boolean pdf, String nom) {
    }

    interface Lecture<T> {
        T lire(Contenu contenu) throws IOException;
    }

    private FichierImporte() {
    }

    /** nom : ce qui est importé, avec son article, pour les messages. */
    static <T> T lire(MultipartFile fichier, String nom, Lecture<T> lecture) {
        if (fichier.isEmpty()) {
            throw new RegleGestionException("Aucun fichier reçu.");
        }
        if (fichier.getSize() > TAILLE_MAX) {
            throw new RegleGestionException(nom + " dépasse 5 Mo.");
        }
        String type = fichier.getContentType() == null ? "" : fichier.getContentType().toLowerCase();
        if (!TYPES.contains(type)) {
            throw new RegleGestionException(nom + " doit être un PDF, un JPEG ou un PNG. Depuis Word, enregistrez le document en PDF.");
        }
        SignatureFichier.verifier(fichier, type);
        try {
            return lecture.lire(new Contenu(fichier.getBytes(), type.equals("application/pdf"), nom));
        } catch (RegleGestionException e) {
            throw e;
        } catch (InvalidPasswordException e) {
            throw new RegleGestionException("Ce PDF est protégé par un mot de passe.");
        } catch (IOException | RuntimeException e) {
            throw new RegleGestionException("Ce fichier est abîmé ou illisible.");
        }
    }

    /** Ouvre un PDF d'une seule page, à fermer ensuite. */
    static PDDocument page(Contenu contenu) throws IOException {
        PDDocument source = PDDocument.load(contenu.octets());
        if (source.getNumberOfPages() != 1) {
            int pages = source.getNumberOfPages();
            source.close();
            throw new RegleGestionException(contenu.nom() + " doit tenir sur une seule page. Ce PDF en a " + pages + ".");
        }
        return source;
    }

    static void verifierFormat(PDRectangle format) {
        if (Math.min(format.getWidth(), format.getHeight()) < COTE_MIN || Math.max(format.getWidth(), format.getHeight()) > COTE_MAX) {
            throw new RegleGestionException("La feuille mesure " + Math.round(format.getWidth() / FondsDocument.POINT) + " × " + Math.round(format.getHeight() / FondsDocument.POINT)
                    + " mm. DoniSo accepte de 100 mm de côté jusqu'au format A3.");
        }
    }

    /** Refuse une image démesurée avant de la décompresser. */
    static void verifierPixels(byte[] octets) throws IOException {
        try (ImageInputStream flux = ImageIO.createImageInputStream(new ByteArrayInputStream(octets))) {
            Iterator<ImageReader> lecteurs = ImageIO.getImageReaders(flux);
            ImageReader lecteur = lecteurs.next();
            lecteur.setInput(flux);
            long pixels = (long) lecteur.getWidth(0) * lecteur.getHeight(0);
            lecteur.dispose();
            if (pixels > PIXELS_MAX) {
                throw new RegleGestionException("Cette image est trop grande : 40 millions de pixels au plus.");
            }
        }
    }

    /** Le contenu en pixels, qu'il vienne d'un PDF ou d'une image. */
    static BufferedImage image(Contenu contenu) throws IOException {
        if (!contenu.pdf()) {
            verifierPixels(contenu.octets());
            return ImageIO.read(new ByteArrayInputStream(contenu.octets()));
        }
        try (PDDocument source = page(contenu)) {
            PDRectangle cadre = source.getPage(0).getCropBox();
            if (Math.max(cadre.getWidth(), cadre.getHeight()) > COTE_MAX) {
                verifierFormat(cadre);
            }
            return new PDFRenderer(source).renderImageWithDPI(0, 300);
        }
    }
}
