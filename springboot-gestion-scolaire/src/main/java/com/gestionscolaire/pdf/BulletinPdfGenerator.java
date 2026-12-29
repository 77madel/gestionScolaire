package com.gestionscolaire.pdf;

import com.gestionscolaire.model.Bulletin;
import com.gestionscolaire.model.BulletinMatiere;
import com.gestionscolaire.model.Eleve;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

/** Écrit un bulletin sur la page que l'école a déposée. */
public final class BulletinPdfGenerator {

    /**
     * Génère le bulletin par-dessus la maquette PDF chargée par l'établissement, en écrivant
     * chaque donnée aux coordonnées configurées (cf. MaquetteBulletinConfig). Un champ absent
     * de la configuration (null) n'est tout simplement pas écrit sur la page.
     */
    public static byte[] genererSurMaquette(Bulletin bulletin, List<BulletinMatiere> lignes, byte[] maquettePdf,
                                             MaquetteBulletinConfig config, boolean afficherRang, boolean afficherAssiduite, String mention) {
        Eleve eleve = bulletin.getEleve();

        try (PDDocument document = PDDocument.load(maquettePdf)) {
            PDPage page = document.getPage(0);

            if (mention != null) {
                try (PDPageContentStream cs = new PDPageContentStream(document, page, PDPageContentStream.AppendMode.APPEND, true, true)) {
                    texte(cs, mention, 36, page.getMediaBox().getHeight() - 16, PDType1Font.HELVETICA_BOLD, 9);
                }
            }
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
        cs.showText(TextePdf.imprimable(contenu != null ? contenu : ""));
        cs.endText();
    }

    private static String valeurOuTiret(Object valeur) {
        return valeur != null ? valeur.toString() : "-";
    }

    private static String tronquer(String texte, int max) {
        if (texte == null) return "";
        return texte.length() > max ? texte.substring(0, max - 1) + "…" : texte;
    }
}
