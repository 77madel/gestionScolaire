package com.gestionscolaire.documents;

import com.gestionscolaire.pdf.PagePdf;
import com.gestionscolaire.pdf.QrCodeGenerator;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Certificat, attestation, relevé ou liste, sur la même page à en-tête. */
final class DocumentScolairePdf {

    private static final PDType1Font GRAS = PDType1Font.HELVETICA_BOLD, NORMAL = PDType1Font.HELVETICA;

    /** Images de l'école ; vides si elle n'en a pas. */
    record Images(byte[] logo, byte[] signature, byte[] cachet) {
    }

    private DocumentScolairePdf() {
    }

    /** mention : « DUPLICATA », « COPIE », une annulation, ou rien. adresse : page de vérification, vide pour un aperçu. */
    static byte[] generer(ContenuDocument c, String numero, String mention, String adresse, Images images) {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            try (PagePdf page = new PagePdf(document, PDRectangle.A4, c.ecole() + ", " + numero)) {
                if (adresse != null) {
                    page.image(PDImageXObject.createFromByteArray(document, QrCodeGenerator.genererPng(adresse, 240, 1), "qr"), PDRectangle.A4.getWidth() - PagePdf.MARGE - 80, -70, 80);
                }
                for (int i = 0; i < c.enTete().size(); i++) {
                    page.texte(c.enTete().get(i), i == 0 ? GRAS : NORMAL, i == 0 ? 10 : 9);
                }
                page.espace(8);
                PDImageXObject logo = image(document, images.logo(), "logo");
                if (logo != null) {
                    page.images(new float[]{90}, 45, Collections.singletonList(logo));
                    page.espace(16);
                }
                page.texte(c.ecole(), GRAS, 14);
                if (!c.adresse().isBlank()) {
                    page.texte(c.adresse(), NORMAL, 9);
                }
                page.espace(26);
                page.centre(c.titre(), GRAS, 17);
                page.centre("N° " + numero, NORMAL, 10.5f);
                if (mention != null) {
                    page.espace(4);
                    page.centre(mention, GRAS, 11);
                }
                page.espace(20);
                boolean tableau = !c.colonnes().isEmpty();
                for (String p : c.paragraphes()) {
                    if (p.isBlank()) {
                        page.espace(8);
                    } else {
                        page.paragraphe(p, tableau ? 10.5f : 12);
                        page.espace(tableau ? 0 : 3);
                    }
                }
                if (tableau) {
                    page.espace(10);
                    tableau(page, c);
                }
                page.espace(26);
                page.reserver(150);
                float[] cotes = {page.largeur() / 2, page.largeur() / 2};
                page.colonnes(cotes, NORMAL, 11, List.of("", c.lieuEtDate()));
                page.colonnes(cotes, GRAS, 11, List.of("", c.fonction()));
                page.espace(4);
                page.images(cotes, 70, Arrays.asList(image(document, images.cachet(), "cachet"), image(document, images.signature(), "signature")));
                page.espace(14);
                page.colonnes(cotes, NORMAL, 11, List.of("", c.signataire()));
                if (adresse != null) {
                    page.espace(10);
                    page.texte("Pour vérifier ce document, scannez le QR code en haut de la page.", NORMAL, 8.5f);
                }
            }
            document.save(sortie);
            return sortie.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Document impossible à écrire", e);
        }
    }

    private static void tableau(PagePdf page, ContenuDocument c) throws IOException {
        // La colonne la plus longue prend la place qui reste ; les autres suivent leur contenu.
        int n = c.colonnes().size();
        float[] largeurs = new float[n];
        for (int i = 0; i < n; i++) {
            int colonne = i;
            int longueur = Math.max(c.colonnes().get(i).length(), c.lignes().stream().mapToInt(l -> l.get(colonne).length()).max().orElse(0));
            largeurs[i] = Math.min(Math.max(longueur, 3), 40);
        }
        float somme = 0;
        for (float l : largeurs) {
            somme += l;
        }
        for (int i = 0; i < n; i++) {
            largeurs[i] = largeurs[i] / somme * page.largeur();
        }
        page.rangee(largeurs, GRAS, 9.5f, true, c.colonnes());
        for (List<String> ligne : c.lignes()) {
            if (page.reserver(PagePdf.LIGNE)) {
                page.rangee(largeurs, GRAS, 9.5f, true, c.colonnes());
            }
            page.rangee(largeurs, ligne.get(0).startsWith("Moyenne") || ligne.get(0).startsWith("Rang") ? GRAS : NORMAL, 9.5f, false, new ArrayList<>(ligne));
        }
    }

    private static PDImageXObject image(PDDocument document, byte[] octets, String nom) throws IOException {
        return octets == null || octets.length == 0 ? null : PDImageXObject.createFromByteArray(document, octets, nom);
    }
}
