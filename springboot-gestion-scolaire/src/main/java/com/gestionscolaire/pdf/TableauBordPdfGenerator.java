package com.gestionscolaire.pdf;

import com.gestionscolaire.dto.EffectifClasseDto;
import com.gestionscolaire.dto.EffectifNiveauDto;
import com.gestionscolaire.dto.TableauBordDto;
import com.gestionscolaire.model.Etablissement;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

/** Génère le PDF du tableau de bord de direction (effectifs, taux d'absentéisme, taux de réussite) - cf. STA-03. */
public final class TableauBordPdfGenerator {

    private static final float MARGE = 40f;
    private static final float LARGEUR_PAGE = PDRectangle.A4.getWidth();
    private static final float HAUTEUR_PAGE = PDRectangle.A4.getHeight();

    private TableauBordPdfGenerator() {
    }

    public static byte[] generer(TableauBordDto donnees, Etablissement etablissement, String anneeLibelle) {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);

            try (PDPageContentStream cs = new PDPageContentStream(document, page)) {
                float y = HAUTEUR_PAGE - MARGE;
                float largeurTableau = LARGEUR_PAGE - 2 * MARGE;

                texte(cs, etablissement != null ? etablissement.getNom() : "Établissement scolaire",
                        MARGE, y, PDType1Font.HELVETICA_BOLD, 14);
                y -= 22;
                texte(cs, "TABLEAU DE BORD DE DIRECTION", MARGE, y, PDType1Font.HELVETICA_BOLD, 12);
                y -= 20;
                texte(cs, "Année scolaire " + anneeLibelle, MARGE, y, PDType1Font.HELVETICA, 10);
                y -= 30;

                // Indicateurs clés
                texte(cs, "Effectif total : " + donnees.effectifTotal(), MARGE, y, PDType1Font.HELVETICA_BOLD, 10);
                y -= 16;
                texte(cs, "Taux d'absentéisme : " + donnees.tauxAbsenteisme() + " %  ("
                        + donnees.totalAbsencesNonJustifiees() + " absence(s)/retard(s) non justifié(s))",
                        MARGE, y, PDType1Font.HELVETICA_BOLD, 10);
                y -= 16;
                texte(cs, "Taux de réussite : " + donnees.tauxReussite() + " %  ("
                        + donnees.totalDecisionsValidees() + " décision(s) de fin d'année validée(s))",
                        MARGE, y, PDType1Font.HELVETICA_BOLD, 10);
                y -= 30;

                // Effectifs par niveau
                texte(cs, "EFFECTIFS PAR NIVEAU", MARGE, y, PDType1Font.HELVETICA_BOLD, 11);
                y -= 18;
                cs.setLineWidth(0.7f);
                ligneHorizontale(cs, y + 4, largeurTableau);
                texte(cs, "Niveau", MARGE, y - 8, PDType1Font.HELVETICA_BOLD, 9);
                texte(cs, "Effectif", MARGE + 300, y - 8, PDType1Font.HELVETICA_BOLD, 9);
                y -= 14;
                ligneHorizontale(cs, y, largeurTableau);
                y -= 14;
                for (EffectifNiveauDto niveau : donnees.effectifsParNiveau()) {
                    texte(cs, niveau.niveauLibelle(), MARGE, y, PDType1Font.HELVETICA, 9);
                    texte(cs, String.valueOf(niveau.effectif()), MARGE + 300, y, PDType1Font.HELVETICA, 9);
                    y -= 14;
                    if (y < MARGE + 60) break;
                }
                y -= 20;

                // Effectifs par classe
                texte(cs, "EFFECTIFS PAR CLASSE", MARGE, y, PDType1Font.HELVETICA_BOLD, 11);
                y -= 18;
                float xClasse = MARGE;
                float xNiveau = MARGE + 150;
                float xEffectif = MARGE + 320;
                float xCapacite = MARGE + 400;
                ligneHorizontale(cs, y + 4, largeurTableau);
                texte(cs, "Classe", xClasse, y - 8, PDType1Font.HELVETICA_BOLD, 9);
                texte(cs, "Niveau", xNiveau, y - 8, PDType1Font.HELVETICA_BOLD, 9);
                texte(cs, "Effectif", xEffectif, y - 8, PDType1Font.HELVETICA_BOLD, 9);
                texte(cs, "Capacité max.", xCapacite, y - 8, PDType1Font.HELVETICA_BOLD, 9);
                y -= 14;
                ligneHorizontale(cs, y, largeurTableau);
                y -= 14;
                for (EffectifClasseDto classe : donnees.effectifsParClasse()) {
                    texte(cs, classe.classeNom(), xClasse, y, PDType1Font.HELVETICA, 9);
                    texte(cs, classe.niveauLibelle(), xNiveau, y, PDType1Font.HELVETICA, 9);
                    texte(cs, String.valueOf(classe.effectif()), xEffectif, y, PDType1Font.HELVETICA, 9);
                    texte(cs, classe.effectifMax() != null ? String.valueOf(classe.effectifMax()) : "-", xCapacite, y, PDType1Font.HELVETICA, 9);
                    y -= 14;
                    if (y < MARGE + 40) break; // garde-fou simple : pas de gestion multi-page dans cette version
                }
            }

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            document.save(baos);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Erreur lors de la génération du PDF du tableau de bord", e);
        }
    }

    private static void ligneHorizontale(PDPageContentStream cs, float y, float largeur) throws IOException {
        cs.moveTo(MARGE, y);
        cs.lineTo(MARGE + largeur, y);
        cs.stroke();
    }

    private static void texte(PDPageContentStream cs, String contenu, float x, float y, PDType1Font police, float taille) throws IOException {
        cs.beginText();
        cs.setFont(police, taille);
        cs.newLineAtOffset(x, y);
        cs.showText(contenu != null ? contenu : "");
        cs.endText();
    }
}
