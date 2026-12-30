package com.gestionscolaire.bulletins;

import com.gestionscolaire.bulletins.ContenuBulletin.Ligne;
import com.gestionscolaire.pdf.PagePdf;
import com.gestionscolaire.pdf.QrCodeGenerator;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Le bulletin officiel, sur une page A4 (NOT-06, NOT-07). */
final class BulletinPdf {

    private static final PDType1Font GRAS = PDType1Font.HELVETICA_BOLD, NORMAL = PDType1Font.HELVETICA;
    private static final float QR = 62, INTERLIGNE = 9.5f;

    /** Images de l'école ; vides si elle n'en a pas. */
    record Images(byte[] logo, byte[] signature, byte[] cachet) {
    }

    private BulletinPdf() {
    }

    /** mention : « DUPLICATA », « COPIE », « PROJET » ou rien. adresse : page de vérification, vide avant la publication. */
    static void ecrire(PDDocument document, ContenuBulletin c, String mention, String adresse, Images images) throws IOException {
        try (PagePdf page = new PagePdf(document, PDRectangle.A4, c.ecole() + ", bulletin de " + c.eleve())) {
            if (adresse != null) {
                page.image(PDImageXObject.createFromByteArray(document, QrCodeGenerator.genererPng(adresse, 240, 1), "qr"), PDRectangle.A4.getWidth() - PagePdf.MARGE - QR, 10 - QR, QR);
            }
            for (int i = 0; i < c.enTete().size(); i++) {
                page.texte(c.enTete().get(i), i == 0 ? GRAS : NORMAL, i == 0 ? 9.5f : 8.5f);
            }
            page.espace(4);
            PDImageXObject logo = image(document, images.logo(), "logo");
            if (logo != null) {
                page.images(new float[]{80}, 36, java.util.Collections.singletonList(logo));
                page.espace(13);
            }
            page.texte(c.ecole(), GRAS, 13);
            if (!c.adresse().isBlank()) {
                page.texte(c.adresse(), NORMAL, 8.5f);
            }
            page.espace(12);
            page.centre("BULLETIN DE NOTES", GRAS, 15);
            page.centre(c.periode() + ", année scolaire " + c.annee() + (c.version() > 1 ? " (bulletin corrigé, version " + c.version() + ")" : ""), NORMAL, 10);
            if (mention != null) {
                page.centre(mention, GRAS, 10);
            }
            page.espace(8);
            float moitie = page.largeur() / 2;
            float[] deux = {moitie, moitie};
            page.colonnes(deux, GRAS, 10.5f, List.of("Élève : " + c.eleve(), "Classe : " + c.classe()));
            page.colonnes(deux, NORMAL, 9.5f, List.of("Matricule : " + c.matricule(), "Né(e) " + c.naissance()));
            page.espace(6);
            tableau(page, c);
            page.espace(12);
            resultats(page, c);
            if (c.appreciation() != null) {
                page.espace(4);
                page.texte("Appréciation du conseil de classe", GRAS, 10);
                page.paragraphe(c.appreciation(), 9.5f);
            }
            if (c.decision() != null) {
                page.espace(4);
                page.texte("Décision du conseil : " + c.decision(), GRAS, 10);
            }
            signatures(page, c, document, images);
            if (adresse != null) {
                page.texte("Pour vérifier ce bulletin, scannez le QR code en haut de la page.", NORMAL, 7.5f);
            }
        }
    }

    private static void tableau(PagePdf page, ContenuBulletin c) throws IOException {
        float[] largeurs = c.rangs() ? new float[]{125, 44, 44, 44, 34, 48, 36, 148} : new float[]{140, 46, 46, 46, 36, 52, 157};
        List<String> titres = colonnes(c, "Matière", "Classe", "Compo.", "Moy.", "Coef.", "Total", "Rang", "Appréciation");
        page.rangee(largeurs, GRAS, 9, true, titres);
        for (Ligne l : c.lignes()) {
            float place = largeurs[largeurs.length - 1] - 6;
            List<String> appreciation = l.appreciation() == null ? List.of() : PagePdf.couper(l.appreciation(), NORMAL, 8.5f, place);
            List<List<String>> cases = new ArrayList<>(colonnes(c, "", l.classe(), l.composition(), l.moyenne(), l.coefficient(), l.total(), l.rang(), "").stream().map(List::of).toList());
            cases.set(0, l.enseignant() == null ? List.of(l.matiere()) : List.of(l.matiere(), l.enseignant()));
            cases.set(cases.size() - 1, appreciation);
            if (page.reserver(Math.max(2, appreciation.size()) * INTERLIGNE + 5)) {
                page.rangee(largeurs, GRAS, 9, true, titres);
            }
            page.rangeeHaute(largeurs, NORMAL, 8.5f, cases, INTERLIGNE);
        }
        page.reserver(PagePdf.LIGNE);
        page.rangee(largeurs, GRAS, 9, true, colonnes(c, "Total", "", "", "", c.totalCoefficients(), c.totalPoints(), "", ""));
    }

    private static List<String> colonnes(ContenuBulletin c, String... valeurs) {
        List<String> liste = new ArrayList<>(Arrays.asList(valeurs));
        if (!c.rangs()) {
            liste.remove(6);
        }
        return liste;
    }

    private static void resultats(PagePdf page, ContenuBulletin c) throws IOException {
        page.reserver(80);
        float tiers = page.largeur() / 3;
        float[] trois = {tiers, tiers, tiers};
        page.colonnes(trois, GRAS, 11.5f, List.of("Moyenne : " + c.moyenne() + " / " + c.bareme(), c.rang() == null ? "" : "Rang : " + c.rang(), c.mention() == null ? "" : c.mention()));
        page.colonnes(trois, NORMAL, 9.5f, List.of("Moyenne de la classe : " + c.moyenneClasse(), "La plus forte : " + c.moyenneMax(), "La plus faible : " + c.moyenneMin()));
        page.colonnes(trois, NORMAL, 9.5f, List.of("Heures d'absence : " + c.heuresAbsence(), "Retards : " + c.retards(), c.assiduite() == null ? "" : "Assiduité : " + c.assiduite()));
        if (c.moyenneAnnuelle() != null) {
            page.texte("Moyenne annuelle : " + c.moyenneAnnuelle() + " / " + c.bareme(), GRAS, 11);
        }
    }

    private static void signatures(PagePdf page, ContenuBulletin c, PDDocument document, Images images) throws IOException {
        page.espace(8);
        page.reserver(120);
        float tiers = page.largeur() / 3;
        float[] trois = {tiers, tiers, tiers};
        page.colonnes(trois, NORMAL, 9.5f, List.of("", "", c.lieuEtDate()));
        page.colonnes(trois, GRAS, 9.5f, List.of("Le parent ou tuteur", "Le professeur principal", c.fonction()));
        page.images(trois, 52, Arrays.asList(null, image(document, images.cachet(), "cachet"), image(document, images.signature(), "signature")));
        page.espace(12);
        page.colonnes(trois, NORMAL, 9.5f, List.of("", c.professeurPrincipal(), c.signataire()));
    }

    private static PDImageXObject image(PDDocument document, byte[] octets, String nom) throws IOException {
        return octets == null || octets.length == 0 ? null : PDImageXObject.createFromByteArray(document, octets, nom);
    }
}
