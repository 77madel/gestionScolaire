package com.gestionscolaire.photo;

import com.gestionscolaire.exception.PhotoRefuseeException;
import com.gestionscolaire.photo.DetecteurVisage.Gris;
import com.gestionscolaire.photo.DetecteurVisage.Visage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.List;

/**
 * Photo d'élève (CRT-09) : un seul visage, de face, net et assez grand ; elle est ensuite recadrée comme une photo d'identité. L'ordinateur
 * peut se tromper : ses refus se disent en clair, et la personne qui envoie la photo a le dernier mot.
 */
@Component
@RequiredArgsConstructor
public class ControlePhoto {

    /** Grand côté de l'image de travail : assez pour une carte, et léger en mémoire. */
    private static final int TRAVAIL = 1200;
    /** Côté de l'image où le visage est cherché. */
    private static final int RECHERCHE = 360;
    private static final int VISAGE_MIN = 70;
    /** La photo telle qu'elle arrive a l'avantage sur les autres sens. */
    private static final double AVANTAGE = 1.5;
    /** Un visage au fond de l'image ne compte pas comme une deuxième personne. */
    private static final double MEME_TAILLE = .6;
    /** Finesse des détails du visage, comparée à son contraste : elle ne dépend ni de la lumière, ni de la couleur de la peau. */
    static final double NETTETE_MIN = .005;
    private static final int COTE_NETTETE = 160;
    /** Cadre d'identité, en côtés du visage. */
    private static final double HAUTEUR = 2.25, AU_DESSUS = .62, FORMAT = .8;
    private static final int HAUTEUR_FINALE = 600;

    private final DetecteurVisage detecteur;

    /** La photo recadrée, en JPEG. */
    public byte[] preparer(byte[] contenu) {
        Lue lue = lire(contenu);
        BufferedImage image = lue.image();
        // Un téléphone peut enregistrer la photo couchée : le bon sens est celui où le visage est le plus sûr.
        BufferedImage retenue = null;
        List<Visage> visages = List.of();
        for (int quarts = 0; quarts < 4; quarts++) {
            BufferedImage droite = tourner(image, quarts);
            List<Visage> vus = visages(gris(droite));
            if (!vus.isEmpty() && (visages.isEmpty() || vus.get(0).surete() > visages.get(0).surete() * AVANTAGE)) {
                retenue = droite;
                visages = vus;
            }
        }
        if (retenue != null) {
            return recadrer(retenue, retenir(retenue, visages, lue.reduction()));
        }
        throw new PhotoRefuseeException("Aucun visage n'est visible sur cette photo. Prenez l'élève de face, tête droite, avec de la lumière devant lui.");
    }

    /** reduction : un point de l'image de travail en valait autant sur la photo. */
    private record Lue(BufferedImage image, int reduction) {
    }

    private static Lue lire(byte[] contenu) {
        try (ImageInputStream flux = ImageIO.createImageInputStream(new ByteArrayInputStream(contenu))) {
            Iterator<ImageReader> lecteurs = ImageIO.getImageReaders(flux);
            if (lecteurs.hasNext()) {
                ImageReader lecteur = lecteurs.next();
                try {
                    lecteur.setInput(flux, true, true);
                    int reduction = Math.max(1, Math.max(lecteur.getWidth(0), lecteur.getHeight(0)) / TRAVAIL);
                    ImageReadParam lecture = lecteur.getDefaultReadParam();
                    lecture.setSourceSubsampling(reduction, reduction, 0, 0);
                    return new Lue(lecteur.read(0, lecture), reduction);
                } finally {
                    lecteur.dispose();
                }
            }
        } catch (IOException | RuntimeException e) {
            // Même réponse que pour un fichier que rien ne sait lire.
        }
        throw new PhotoRefuseeException("Cette photo ne peut pas être contrôlée : le fichier est abîmé, ou d'un genre inhabituel.");
    }

    private List<Visage> visages(Gris g) {
        double echelle = Math.max(1, Math.max(g.largeur(), g.hauteur()) / (double) RECHERCHE);
        Gris petite = DetecteurVisage.reduire(g, echelle);
        int min = Math.max(24, Math.min(petite.largeur(), petite.hauteur()) / 8);
        List<Visage> trouves = detecteur.chercher(petite, min);
        if (trouves.isEmpty()) {
            // Contre-jour, peau foncée sur un fond clair : les contrastes sont étalés avant un deuxième essai.
            trouves = detecteur.chercher(etaler(petite), min);
        }
        return trouves.stream().map(v -> new Visage((int) (v.x() * echelle), (int) (v.y() * echelle), (int) (v.cote() * echelle), v.surete())).toList();
    }

    private static Visage retenir(BufferedImage image, List<Visage> visages, int reduction) {
        Visage v = visages.get(0);
        if (visages.stream().skip(1).anyMatch(x -> x.cote() >= v.cote() * MEME_TAILLE && x.surete() * 3 >= v.surete())) {
            throw new PhotoRefuseeException("Il y a plusieurs visages sur cette photo. Il faut l'élève seul.");
        }
        if (v.cote() * reduction < VISAGE_MIN) {
            throw new PhotoRefuseeException("Le visage est trop petit sur cette photo. Approchez-vous de l'élève.");
        }
        if (nettete(gris(image), v) < NETTETE_MIN) {
            throw new PhotoRefuseeException("Cette photo est floue. Tenez l'appareil sans bouger, et recommencez.");
        }
        return v;
    }

    static double nettete(Gris g, Visage v) {
        int x0 = Math.max(0, v.x()), y0 = Math.max(0, v.y()), cote = Math.min(v.cote(), Math.min(g.largeur() - x0, g.hauteur() - y0));
        int[] points = new int[cote * cote];
        for (int y = 0; y < cote; y++) {
            System.arraycopy(g.points(), (y0 + y) * g.largeur() + x0, points, y * cote, cote);
        }
        Gris visage = DetecteurVisage.reduire(new Gris(cote, cote, points), Math.max(1, cote / (double) COTE_NETTETE));
        int n = visage.largeur();
        double somme = 0, carre = 0, enLargeur = 0, enHauteur = 0;
        int nombre = (n - 2) * (n - 2);
        for (int y = 1; y < n - 1; y++) {
            for (int x = 1; x < n - 1; x++) {
                int i = y * n + x;
                int[] p = visage.points();
                somme += p[i];
                carre += (double) p[i] * p[i];
                enLargeur += Math.pow(p[i - 1] + p[i + 1] - 2 * p[i], 2);
                enHauteur += Math.pow(p[i - n] + p[i + n] - 2 * p[i], 2);
            }
        }
        double contraste = carre / nombre - Math.pow(somme / nombre, 2);
        // Un appareil qui bouge n'efface les détails que dans un sens : le plus flou des deux compte.
        return contraste < 1 ? 0 : Math.min(enLargeur, enHauteur) / nombre / contraste;
    }

    private static byte[] recadrer(BufferedImage image, Visage v) {
        double h = Math.min(v.cote() * HAUTEUR, Math.min(image.getHeight(), image.getWidth() / FORMAT)), l = h * FORMAT;
        double x = borner(v.x() + v.cote() / 2.0 - l / 2, image.getWidth() - l), y = borner(v.y() - v.cote() * AU_DESSUS, image.getHeight() - h);
        int hauteur = (int) Math.min(HAUTEUR_FINALE, Math.round(h)), largeur = (int) Math.round(hauteur * FORMAT);
        BufferedImage cadre = new BufferedImage(largeur, hauteur, BufferedImage.TYPE_INT_RGB);
        Graphics2D dessin = cadre.createGraphics();
        dessin.setColor(Color.WHITE);
        dessin.fillRect(0, 0, largeur, hauteur);
        dessin.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        dessin.drawImage(image, 0, 0, largeur, hauteur, (int) x, (int) y, (int) (x + l), (int) (y + h), null);
        dessin.dispose();
        return jpeg(cadre);
    }

    private static byte[] jpeg(BufferedImage image) {
        ImageWriter ecrivain = ImageIO.getImageWritersByFormatName("jpeg").next();
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        try (var flux = ImageIO.createImageOutputStream(sortie)) {
            ImageWriteParam qualite = ecrivain.getDefaultWriteParam();
            qualite.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            qualite.setCompressionQuality(.9f);
            ecrivain.setOutput(flux);
            ecrivain.write(null, new IIOImage(image, null, null), qualite);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException("Photo impossible à recadrer", e);
        } finally {
            ecrivain.dispose();
        }
        return sortie.toByteArray();
    }

    /** Quarts de tour vers la droite ; toujours sur fond blanc, sans transparence. */
    private static BufferedImage tourner(BufferedImage image, int quarts) {
        int l = image.getWidth(), h = image.getHeight();
        BufferedImage droite = quarts % 2 == 0 ? new BufferedImage(l, h, BufferedImage.TYPE_INT_RGB) : new BufferedImage(h, l, BufferedImage.TYPE_INT_RGB);
        Graphics2D dessin = droite.createGraphics();
        dessin.setColor(Color.WHITE);
        dessin.fillRect(0, 0, droite.getWidth(), droite.getHeight());
        dessin.translate(droite.getWidth() / 2.0, droite.getHeight() / 2.0);
        dessin.rotate(quarts * Math.PI / 2);
        dessin.translate(-l / 2.0, -h / 2.0);
        dessin.drawImage(image, 0, 0, null);
        dessin.dispose();
        return droite;
    }

    static Gris gris(BufferedImage image) {
        int l = image.getWidth(), h = image.getHeight();
        int[] points = image.getRGB(0, 0, l, h, null, 0, l);
        for (int i = 0; i < points.length; i++) {
            int p = points[i];
            points[i] = (299 * (p >> 16 & 255) + 587 * (p >> 8 & 255) + 114 * (p & 255)) / 1000;
        }
        return new Gris(l, h, points);
    }

    private static Gris etaler(Gris g) {
        int[] nombre = new int[256], points = new int[g.points().length];
        for (int p : g.points()) {
            nombre[p]++;
        }
        for (int i = 1; i < 256; i++) {
            nombre[i] += nombre[i - 1];
        }
        for (int i = 0; i < points.length; i++) {
            points[i] = (int) (255L * nombre[g.points()[i]] / points.length);
        }
        return new Gris(g.largeur(), g.hauteur(), points);
    }

    private static double borner(double v, double max) {
        return Math.max(0, Math.min(v, Math.max(0, max)));
    }
}
