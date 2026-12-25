package com.gestionscolaire.universite.service;

import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.universite.web.ScolariteDto.InscriptionDto;
import com.gestionscolaire.universite.web.ScolariteDto.VersementDto;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/** Certificat d'inscription et reçu de versement (EF-INS-09), établis à partir des données enregistrées. */
final class DocumentInscriptionPdf {

    private static final float MARGE = 50f;
    private static final float LARGEUR = PDRectangle.A4.getWidth();
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private DocumentInscriptionPdf() {
    }

    static byte[] certificat(Etablissement etablissement, InscriptionDto i) {
        Map<String, String> lignes = new LinkedHashMap<>();
        lignes.put("Étudiant(e)", i.prenom() + " " + i.nom());
        lignes.put("Matricule", i.matricule());
        lignes.put("Date de naissance", i.dateNaissance().format(DATE));
        lignes.put("Formation", i.formationIntitule());
        lignes.put("Niveau", "Année " + i.niveau());
        lignes.put("Année académique", i.annee());
        lignes.put("Inscription validée le", i.valideeLe().format(DATE));
        return page(etablissement, "CERTIFICAT D'INSCRIPTION",
                "L'université certifie que la personne ci-dessous est régulièrement inscrite.", lignes);
    }

    static byte[] recu(Etablissement etablissement, InscriptionDto i, VersementDto v) {
        Map<String, String> lignes = new LinkedHashMap<>();
        lignes.put("Reçu n°", v.numero());
        lignes.put("Date", v.date().format(DATE));
        lignes.put("Étudiant(e)", i.prenom() + " " + i.nom());
        lignes.put("Matricule", i.matricule());
        lignes.put("Formation", i.formationIntitule() + ", année " + i.niveau());
        lignes.put("Année académique", i.annee());
        lignes.put("Montant versé", montant(v.montant()));
        lignes.put("Moyen de paiement", switch (v.mode()) {
            case ESPECES -> "Espèces";
            case MOBILE_MONEY -> "Mobile money";
            case VIREMENT -> "Virement";
            case CHEQUE -> "Chèque";
        } + (v.reference() == null ? "" : ", référence " + v.reference()));
        lignes.put("Frais de l'année", montant(i.montant()));
        lignes.put("Reste à payer", montant(i.montant() - i.verse()));
        return page(etablissement, "REÇU DE VERSEMENT", "Situation au " + LocalDate.now().format(DATE) + ".", lignes);
    }

    private static byte[] page(Etablissement etablissement, String titre, String introduction, Map<String, String> lignes) {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(document, page)) {
                float y = PDRectangle.A4.getHeight() - 60;
                texte(cs, etablissement.getNom(), MARGE, y, PDType1Font.HELVETICA_BOLD, 14);
                if (etablissement.getAdresse() != null) {
                    y -= 16;
                    texte(cs, etablissement.getAdresse(), MARGE, y, PDType1Font.HELVETICA, 10);
                }
                y -= 60;
                float largeurTitre = PDType1Font.HELVETICA_BOLD.getStringWidth(titre) / 1000 * 18;
                texte(cs, titre, (LARGEUR - largeurTitre) / 2, y, PDType1Font.HELVETICA_BOLD, 18);
                y -= 45;
                texte(cs, introduction, MARGE, y, PDType1Font.HELVETICA, 11);
                y -= 35;
                for (Map.Entry<String, String> ligne : lignes.entrySet()) {
                    texte(cs, ligne.getKey(), MARGE, y, PDType1Font.HELVETICA_BOLD, 11);
                    y = paragraphe(cs, ligne.getValue(), MARGE + 160, y) - 22;
                }
                y -= 30;
                texte(cs, "Fait le " + LocalDate.now().format(DATE), MARGE, y, PDType1Font.HELVETICA, 11);
                texte(cs, "Signature et cachet", LARGEUR - MARGE - 130, y, PDType1Font.HELVETICA, 11);
            }
            document.save(sortie);
            return sortie.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Erreur lors de la génération du document", e);
        }
    }

    /** Écrit une valeur en revenant à la ligne ; renvoie la hauteur de la dernière ligne écrite. */
    private static float paragraphe(PDPageContentStream cs, String contenu, float x, float y) throws IOException {
        StringBuilder ligne = new StringBuilder();
        for (String mot : imprimable(contenu).split(" ")) {
            String essai = ligne.isEmpty() ? mot : ligne + " " + mot;
            if (!ligne.isEmpty() && PDType1Font.HELVETICA.getStringWidth(essai) / 1000 * 11 > LARGEUR - MARGE - x) {
                texte(cs, ligne.toString(), x, y, PDType1Font.HELVETICA, 11);
                y -= 15;
                ligne = new StringBuilder(mot);
            } else {
                ligne = new StringBuilder(essai);
            }
        }
        texte(cs, ligne.toString(), x, y, PDType1Font.HELVETICA, 11);
        return y;
    }

    private static String montant(long valeur) {
        return String.format("%,d", valeur).replaceAll("[^0-9]", " ") + " FCFA";
    }

    /** Remplace ce que la police du PDF ne sait pas dessiner, au lieu de faire échouer le document. */
    private static String imprimable(String contenu) {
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

    private static void texte(PDPageContentStream cs, String contenu, float x, float y, PDType1Font police, float taille) throws IOException {
        cs.beginText();
        cs.setFont(police, taille);
        cs.newLineAtOffset(x, y);
        cs.showText(imprimable(contenu));
        cs.endText();
    }
}
