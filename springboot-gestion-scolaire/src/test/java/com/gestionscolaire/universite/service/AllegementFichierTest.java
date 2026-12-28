package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.graphics.image.JPEGFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Compression des documents de cours et des travaux (EF-CRS-06). */
class AllegementFichierTest {

    @Test
    void unePhotoDeTelephoneEstReduiteEtResteDroite() throws IOException {
        // Orientation 6 : l'image rangée est couchée, son haut est à gauche.
        byte[] photo = avecOrientation(jpeg(image(3000, 2000)), 6);
        assertThat(AllegementFichier.orientation(photo)).isEqualTo(6);
        byte[] reduite = AllegementFichier.alleger("image/jpeg", photo);
        assertThat(reduite.length).isLessThan(photo.length / 2);
        BufferedImage vue = ImageIO.read(new ByteArrayInputStream(reduite));
        assertThat(vue.getWidth()).isEqualTo(1333);
        assertThat(vue.getHeight()).isEqualTo(2000);
        // Le bord gauche, rouge, est maintenant en haut.
        assertThat(new Color(vue.getRGB(666, 20)).getRed()).isGreaterThan(200);
        assertThat(new Color(vue.getRGB(666, 20)).getBlue()).isLessThan(80);
    }

    @Test
    void unScanEnPdfGardeSesPagesEtPerdDuPoids() throws IOException {
        ByteArrayOutputStream pdf = new ByteArrayOutputStream();
        try (PDDocument document = new PDDocument()) {
            PDImageXObject scan = JPEGFactory.createFromImage(document, image(3000, 2000), 0.98f);
            for (int i = 0; i < 2; i++) {
                PDPage page = new PDPage();
                document.addPage(page);
                try (PDPageContentStream flux = new PDPageContentStream(document, page)) {
                    flux.drawImage(scan, 0, 0, page.getMediaBox().getWidth(), page.getMediaBox().getHeight());
                }
            }
            document.save(pdf);
        }
        byte[] reduit = AllegementFichier.alleger("application/pdf", pdf.toByteArray());
        assertThat(reduit.length).isLessThan(pdf.size() / 2);
        try (PDDocument relu = PDDocument.load(reduit)) {
            assertThat(relu.getNumberOfPages()).isEqualTo(2);
            BufferedImage page = new PDFRenderer(relu).renderImage(1);
            assertThat(new Color(page.getRGB(3, page.getHeight() / 2)).getRed()).isGreaterThan(200);
        }
    }

    @Test
    void unDocumentIllisibleOuDejaLegerEstGardeTelQuel() {
        byte[] abime = "%PDF-1.4 abîmé".getBytes();
        assertThat(AllegementFichier.alleger("application/pdf", abime)).isSameAs(abime);
        byte[] office = {'P', 'K', 3, 4};
        assertThat(AllegementFichier.alleger("application/zip", office)).isSameAs(office);
        assertThatThrownBy(() -> AllegementFichier.alleger("image/jpeg", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0})).isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("illisible");
    }

    /** Une bande rouge à gauche, puis du grain comme sur une vraie photo. */
    private static BufferedImage image(int largeur, int hauteur) {
        BufferedImage image = new BufferedImage(largeur, hauteur, BufferedImage.TYPE_INT_RGB);
        Random hasard = new Random(1);
        for (int y = 0; y < hauteur; y++) {
            for (int x = 0; x < largeur; x++) {
                image.setRGB(x, y, 0x808080 + hasard.nextInt(40) * 0x010101);
            }
        }
        Graphics2D g = image.createGraphics();
        g.setColor(Color.RED);
        g.fillRect(0, 0, 200, hauteur);
        g.dispose();
        return image;
    }

    private static byte[] jpeg(BufferedImage image) throws IOException {
        try (PDDocument document = new PDDocument()) {
            return JPEGFactory.createFromImage(document, image, 0.98f).getCOSObject().createRawInputStream().readAllBytes();
        }
    }

    private static byte[] avecOrientation(byte[] jpeg, int orientation) throws IOException {
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        sortie.write(jpeg, 0, 2);
        sortie.write(new byte[]{(byte) 0xFF, (byte) 0xE1, 0, 34, 'E', 'x', 'i', 'f', 0, 0, 'M', 'M', 0, 42, 0, 0, 0, 8, 0, 1, 0x01, 0x12, 0, 3, 0, 0, 0, 1, 0, (byte) orientation, 0, 0, 0, 0, 0, 0});
        sortie.write(jpeg, 2, jpeg.length - 2);
        return sortie.toByteArray();
    }
}
