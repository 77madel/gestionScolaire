package com.gestionscolaire.pdf;

import com.gestionscolaire.model.Bulletin;
import com.gestionscolaire.model.BulletinMatiere;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Etablissement;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Génère le PDF du bulletin scolaire (A4, tableau des matières + synthèse). */
public final class BulletinPdfGenerator {

    private static final float MARGE = 40f;
    private static final float LARGEUR_PAGE = PDRectangle.A4.getWidth();
    private static final float HAUTEUR_PAGE = PDRectangle.A4.getHeight();

    private BulletinPdfGenerator() {
    }

    public static byte[] generer(Bulletin bulletin, List<BulletinMatiere> lignes, Etablissement etablissement,
                                  boolean afficherRang, boolean afficherAssiduite) {
        return generer(bulletin, lignes, etablissement, afficherRang, afficherAssiduite, null, null);
    }

    /**
     * Génère le bulletin avec l'en-tête officiel de l'établissement (logo, nom, adresse/téléphone)
     * et son cachet en bas de page - cf. NOT-06. Le logo/cachet sont facultatifs (null = absents,
     * l'établissement n'en a pas encore chargé).
     */
    public static byte[] generer(Bulletin bulletin, List<BulletinMatiere> lignes, Etablissement etablissement,
                                  boolean afficherRang, boolean afficherAssiduite, byte[] logo, byte[] cachet) {
        Eleve eleve = bulletin.getEleve();

        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);

            try (PDPageContentStream cs = new PDPageContentStream(document, page)) {
                float y = HAUTEUR_PAGE - MARGE;
                float xEnTete = MARGE;

                if (logo != null) {
                    float taille = 42f;
                    PDImageXObject image = PDImageXObject.createFromByteArray(document, logo, "logo");
                    cs.drawImage(image, MARGE, y - taille + 10, taille, taille);
                    xEnTete = MARGE + taille + 12;
                }

                texte(cs, etablissement != null ? etablissement.getNom() : "Établissement scolaire",
                        xEnTete, y, PDType1Font.HELVETICA_BOLD, 14);
                y -= 15;
                String coordonnees = coordonneesEtablissement(etablissement);
                if (coordonnees != null) {
                    texte(cs, coordonnees, xEnTete, y, PDType1Font.HELVETICA, 8);
                    y -= 13;
                }
                y -= 9;
                texte(cs, "BULLETIN SCOLAIRE", MARGE, y, PDType1Font.HELVETICA_BOLD, 12);
                y -= 26;

                texte(cs, "Élève : " + eleve.getNom() + " " + eleve.getPrenom() + "  (matricule " + eleve.getMatricule() + ")",
                        MARGE, y, PDType1Font.HELVETICA, 10);
                y -= 15;
                texte(cs, "Classe : " + (bulletin.getClasse() != null ? bulletin.getClasse().getNom() : "-")
                        + "   Période : " + (bulletin.getPeriode() != null ? bulletin.getPeriode().getLibelle() : "-"),
                        MARGE, y, PDType1Font.HELVETICA, 10);
                y -= 25;

                // En-tête du tableau
                float xMatiere = MARGE;
                float xMoyenne = MARGE + 260;
                float xCoef = MARGE + 340;
                float xAppreciation = MARGE + 400;
                float largeurTableau = LARGEUR_PAGE - 2 * MARGE;

                cs.setLineWidth(0.7f);
                cs.moveTo(MARGE, y + 4);
                cs.lineTo(MARGE + largeurTableau, y + 4);
                cs.stroke();

                texte(cs, "Matière", xMatiere, y - 8, PDType1Font.HELVETICA_BOLD, 9);
                texte(cs, "Moyenne", xMoyenne, y - 8, PDType1Font.HELVETICA_BOLD, 9);
                texte(cs, "Coef.", xCoef, y - 8, PDType1Font.HELVETICA_BOLD, 9);
                texte(cs, "Appréciation", xAppreciation, y - 8, PDType1Font.HELVETICA_BOLD, 9);
                y -= 14;
                cs.moveTo(MARGE, y);
                cs.lineTo(MARGE + largeurTableau, y);
                cs.stroke();
                y -= 14;

                for (BulletinMatiere ligne : lignes) {
                    texte(cs, tronquer(ligne.getMatiere().getLibelle(), 35), xMatiere, y, PDType1Font.HELVETICA, 9);
                    texte(cs, ligne.getMoyenneMatiere() != null ? com.gestionscolaire.regles.Moyennes.affichee(ligne.getMoyenneMatiere()).toString() : "-", xMoyenne, y, PDType1Font.HELVETICA, 9);
                    texte(cs, ligne.getCoefficient() != null ? ligne.getCoefficient().toString() : "-", xCoef, y, PDType1Font.HELVETICA, 9);
                    texte(cs, tronquer(ligne.getAppreciationMatiere(), 30), xAppreciation, y, PDType1Font.HELVETICA, 8);
                    y -= 12;
                    if (ligne.getNotesDetail() != null && !ligne.getNotesDetail().isBlank()) {
                        texte(cs, tronquer("Notes : " + ligne.getNotesDetail(), 95), xMatiere + 8, y, PDType1Font.HELVETICA_OBLIQUE, 7);
                        y -= 12;
                    }
                    y -= 4;
                    if (y < MARGE + 100) break; // garde-fou simple : pas de gestion multi-page dans cette version
                }

                y -= 10;
                cs.moveTo(MARGE, y + 6);
                cs.lineTo(MARGE + largeurTableau, y + 6);
                cs.stroke();
                y -= 14;

                texte(cs, "Moyenne générale : " + valeurOuTiret(bulletin.getMoyenneGenerale()), MARGE, y, PDType1Font.HELVETICA_BOLD, 11);
                y -= 16;
                if (afficherRang) {
                    texte(cs, "Rang : " + (bulletin.getRang() != null ? bulletin.getRang() : "-"), MARGE, y, PDType1Font.HELVETICA, 10);
                    y -= 16;
                }
                if (afficherAssiduite) {
                    texte(cs, "Taux d'assiduité : " + valeurOuTiret(bulletin.getTauxAssiduite()) + " %", MARGE, y, PDType1Font.HELVETICA, 10);
                    y -= 16;
                }
                if (bulletin.getNoteConduite() != null) {
                    BigDecimal base = etablissement != null && etablissement.getBulletinConduiteNoteBase() != null
                            ? etablissement.getBulletinConduiteNoteBase() : new BigDecimal("18.00");
                    texte(cs, "Note de conduite : " + bulletin.getNoteConduite() + " / " + base, MARGE, y, PDType1Font.HELVETICA, 10);
                    y -= 16;
                }
                texte(cs, "Mention : " + (bulletin.getDecisionConseil() != null ? bulletin.getDecisionConseil() : "-"),
                        MARGE, y, PDType1Font.HELVETICA, 10);
                y -= 16;
                if (bulletin.getDecisionConseilFinale() != null) {
                    texte(cs, "Décision du conseil de classe : " + bulletin.getDecisionConseilFinale(),
                            MARGE, y, PDType1Font.HELVETICA_BOLD, 10);
                    y -= 16;
                }
                y -= 6;

                if (bulletin.getAppreciationGenerale() != null) {
                    texte(cs, "Appréciation générale :", MARGE, y, PDType1Font.HELVETICA_BOLD, 10);
                    y -= 14;
                    texte(cs, tronquer(bulletin.getAppreciationGenerale(), 100), MARGE, y, PDType1Font.HELVETICA, 9);
                    y -= 30;
                } else {
                    y -= 16;
                }

                texte(cs, "Fait le " + LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")),
                        MARGE, y, PDType1Font.HELVETICA, 9);
                if (cachet != null) {
                    float taille = 70f;
                    PDImageXObject image = PDImageXObject.createFromByteArray(document, cachet, "cachet");
                    cs.drawImage(image, LARGEUR_PAGE - MARGE - taille, y - taille + 20, taille, taille);
                    texte(cs, "Cachet de l'établissement", LARGEUR_PAGE - MARGE - taille, y - taille + 6, PDType1Font.HELVETICA_OBLIQUE, 7);
                }
            }

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            document.save(baos);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Erreur lors de la génération du PDF du bulletin", e);
        }
    }

    /**
     * Génère le bulletin par-dessus la maquette PDF chargée par l'établissement, en écrivant
     * chaque donnée aux coordonnées configurées (cf. MaquetteBulletinConfig). Un champ absent
     * de la configuration (null) n'est tout simplement pas écrit sur la page.
     */
    public static byte[] genererSurMaquette(Bulletin bulletin, List<BulletinMatiere> lignes, byte[] maquettePdf,
                                             MaquetteBulletinConfig config, boolean afficherRang, boolean afficherAssiduite) {
        Eleve eleve = bulletin.getEleve();

        try (PDDocument document = PDDocument.load(maquettePdf)) {
            PDPage page = document.getPage(0);

            if (config != null) {
                try (PDPageContentStream cs = new PDPageContentStream(document, page, PDPageContentStream.AppendMode.APPEND, true, true)) {
                if (config.eleveNomPrenom() != null) {
                    champ(cs, eleve.getNom() + " " + eleve.getPrenom(), config.eleveNomPrenom());
                }
                if (config.eleveMatricule() != null) {
                    champ(cs, eleve.getMatricule(), config.eleveMatricule());
                }
                if (config.classe() != null && bulletin.getClasse() != null) {
                    champ(cs, bulletin.getClasse().getNom(), config.classe());
                }
                if (config.periode() != null && bulletin.getPeriode() != null) {
                    champ(cs, bulletin.getPeriode().getLibelle(), config.periode());
                }
                if (config.tableMatieres() != null) {
                    MaquetteBulletinConfig.PositionTableau t = config.tableMatieres();
                    float y = t.yDepart();
                    for (BulletinMatiere ligne : lignes) {
                        texte(cs, tronquer(ligne.getMatiere().getLibelle(), 35), t.x(), y, PDType1Font.HELVETICA, 9);
                        texte(cs, ligne.getMoyenneMatiere() != null ? com.gestionscolaire.regles.Moyennes.affichee(ligne.getMoyenneMatiere()).toString() : "-", t.colMoyenneX(), y, PDType1Font.HELVETICA, 9);
                        texte(cs, ligne.getCoefficient() != null ? ligne.getCoefficient().toString() : "-", t.colCoefficientX(), y, PDType1Font.HELVETICA, 9);
                        texte(cs, tronquer(ligne.getAppreciationMatiere(), 30), t.colAppreciationX(), y, PDType1Font.HELVETICA, 8);
                        y -= t.hauteurLigne();
                    }
                }
                if (config.moyenneGenerale() != null) {
                    champ(cs, valeurOuTiret(bulletin.getMoyenneGenerale()), config.moyenneGenerale());
                }
                if (afficherRang && config.rang() != null) {
                    champ(cs, bulletin.getRang() != null ? bulletin.getRang().toString() : "-", config.rang());
                }
                if (afficherAssiduite && config.tauxAssiduite() != null) {
                    champ(cs, valeurOuTiret(bulletin.getTauxAssiduite()) + " %", config.tauxAssiduite());
                }
                if (config.noteConduite() != null && bulletin.getNoteConduite() != null) {
                    champ(cs, bulletin.getNoteConduite().toString(), config.noteConduite());
                }
                if (config.decisionConseil() != null) {
                    champ(cs, bulletin.getDecisionConseil() != null ? bulletin.getDecisionConseil() : "-", config.decisionConseil());
                }
                if (config.appreciationGenerale() != null && bulletin.getAppreciationGenerale() != null) {
                    champ(cs, tronquer(bulletin.getAppreciationGenerale(), 100), config.appreciationGenerale());
                }
                }
            }

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            document.save(baos);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Erreur lors de la génération du bulletin sur la maquette", e);
        }
    }

    private static void champ(PDPageContentStream cs, String contenu, MaquetteBulletinConfig.PositionChamp position) throws IOException {
        texte(cs, contenu, position.x(), position.y(), PDType1Font.HELVETICA, position.taille() > 0 ? position.taille() : 10);
    }

    private static void texte(PDPageContentStream cs, String contenu, float x, float y, PDType1Font police, float taille) throws IOException {
        cs.beginText();
        cs.setFont(police, taille);
        cs.newLineAtOffset(x, y);
        cs.showText(contenu != null ? contenu : "");
        cs.endText();
    }

    /** Adresse/téléphone de l'établissement sur une seule ligne, pour l'en-tête officiel - cf. NOT-06. */
    private static String coordonneesEtablissement(Etablissement etablissement) {
        if (etablissement == null) {
            return null;
        }
        String adresse = etablissement.getAdresse();
        String telephone = etablissement.getTelephone();
        if ((adresse == null || adresse.isBlank()) && (telephone == null || telephone.isBlank())) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        if (adresse != null && !adresse.isBlank()) {
            sb.append(adresse);
        }
        if (telephone != null && !telephone.isBlank()) {
            if (sb.length() > 0) sb.append("  —  ");
            sb.append("Tél. ").append(telephone);
        }
        return sb.toString();
    }

    private static String valeurOuTiret(Object valeur) {
        return valeur != null ? valeur.toString() : "-";
    }

    private static String tronquer(String texte, int max) {
        if (texte == null) return "";
        return texte.length() > max ? texte.substring(0, max - 1) + "…" : texte;
    }
}
