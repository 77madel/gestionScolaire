package com.gestionscolaire.photo;

import com.gestionscolaire.exception.PhotoRefuseeException;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.image.ConvolveOp;
import java.awt.image.Kernel;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** CRT-09. visage.jpg : portrait officiel d'Eileen Collins (NASA, domaine public). */
class ControlePhotoTest {

    private final ControlePhoto controle = new ControlePhoto(new DetecteurVisage());

    static byte[] fichier(String nom) throws IOException {
        try (var flux = ControlePhotoTest.class.getResourceAsStream("/photo/" + nom)) {
            return flux.readAllBytes();
        }
    }

    private static BufferedImage image(String nom) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(fichier(nom)));
    }

    private static byte[] jpeg(BufferedImage image) throws IOException {
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", sortie);
        return sortie.toByteArray();
    }

    @Test
    void unBonPortraitEstRecadreSurLeVisage() throws IOException {
        BufferedImage carte = ImageIO.read(new ByteArrayInputStream(controle.preparer(fichier("visage.jpg"))));
        assertThat(carte.getWidth() / (double) carte.getHeight()).isBetween(.78, .82);
        assertThat(carte.getHeight()).isLessThan(300);
        var visage = new DetecteurVisage().chercher(ControlePhoto.gris(carte), 40).get(0);
        assertThat(visage.x() + visage.cote() / 2.0).isBetween(carte.getWidth() * .4, carte.getWidth() * .6);
        assertThat(visage.cote() / (double) carte.getHeight()).isBetween(.38, .52);
    }

    @Test
    void unePhotoCoucheeEstRemiseDroite() throws IOException {
        BufferedImage droite = image("visage.jpg"), couchee = new BufferedImage(droite.getHeight(), droite.getWidth(), BufferedImage.TYPE_INT_RGB);
        Graphics2D dessin = couchee.createGraphics();
        dessin.rotate(Math.PI / 2);
        dessin.drawImage(droite, 0, -droite.getHeight(), null);
        dessin.dispose();
        BufferedImage carte = ImageIO.read(new ByteArrayInputStream(controle.preparer(jpeg(couchee))));
        assertThat(new DetecteurVisage().chercher(ControlePhoto.gris(carte), 40)).isNotEmpty();
    }

    @Test
    void lesMauvaisesPhotosSontRefuseesAvecLaRaison() throws IOException {
        refus(fichier("objet.jpg"), "Aucun visage");
        refus(new byte[]{1, 2, 3}, "ne peut pas être contrôlée");

        BufferedImage nette = image("visage.jpg");
        float[] poids = new float[225];
        Arrays.fill(poids, 1 / 225f);
        refus(jpeg(new ConvolveOp(new Kernel(15, 15, poids), ConvolveOp.EDGE_NO_OP, null).filter(nette, null)), "floue");

        BufferedImage deux = new BufferedImage(nette.getWidth() * 2, nette.getHeight(), BufferedImage.TYPE_INT_RGB), loin = new BufferedImage(200, 200, BufferedImage.TYPE_INT_RGB);
        deux.getGraphics().drawImage(nette, 0, 0, null);
        deux.getGraphics().drawImage(nette, nette.getWidth(), 0, null);
        refus(jpeg(deux), "plusieurs visages");
        loin.getGraphics().drawImage(nette.getScaledInstance(200, 200, java.awt.Image.SCALE_AREA_AVERAGING), 0, 0, null);
        refus(jpeg(loin), "trop petit");
    }

    private void refus(byte[] photo, String raison) {
        assertThatThrownBy(() -> controle.preparer(photo)).isInstanceOf(PhotoRefuseeException.class).hasMessageContaining(raison);
    }
}
