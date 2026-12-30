package com.gestionscolaire.universite.service;

import com.gestionscolaire.pdf.EcriturePdf;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.universite.web.PlanningDtos.GroupeSeanceDto;
import com.gestionscolaire.universite.web.PlanningDtos.SeanceDto;
import com.gestionscolaire.universite.web.PresenceDtos.LigneAppelDto;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

/** Feuille d'émargement de secours : la liste de la séance, à signer puis à ressaisir (EF-PRE-08). */
final class DocumentEmargement {

    private static final float LARGEUR = PDRectangle.A4.getWidth();
    private static final float HAUTEUR = PDRectangle.A4.getHeight();
    private static final float MARGE = 40;
    private static final float LIGNE = 24;
    /** Bord gauche des colonnes : numéro, matricule, nom, retard, signature. */
    private static final float[] COLONNES = {MARGE, 68, 165, 370, 430, LARGEUR - MARGE};
    private static final String[] TITRES = {"N°", "Matricule", "Nom et prénom", "Retard", "Signature"};
    /** Lignes vides, pour un étudiant absent de la liste. */
    private static final int LIGNES_LIBRES = 3;

    private DocumentEmargement() {
    }

    static PlanningService.Document pdf(Etablissement etablissement, SeanceDto seance, List<LigneAppelDto> etudiants) {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            int total = etudiants.size() + LIGNES_LIBRES;
            int rang = 0;
            for (int numeroPage = 1; rang < total; numeroPage++) {
                PDPage page = new PDPage(PDRectangle.A4);
                document.addPage(page);
                try (PDPageContentStream flux = new PDPageContentStream(document, page)) {
                    float y = entete(flux, etablissement, seance, numeroPage);
                    y = rangee(flux, y, TITRES, PDType1Font.HELVETICA_BOLD);
                    for (; rang < total && y > 90; rang++) {
                        LigneAppelDto e = rang < etudiants.size() ? etudiants.get(rang) : null;
                        y = rangee(flux, y, e == null ? new String[]{"", "", "", "", ""}
                                : new String[]{String.valueOf(rang + 1), e.matricule(), e.nom() + " " + e.prenom(), "", ""}, PDType1Font.HELVETICA);
                    }
                    if (rang == total) {
                        EcriturePdf.ecrire(flux, "Présents : ........    Absents : ........    Signature de l'enseignant :", MARGE, 55, PDType1Font.HELVETICA, 10, LARGEUR - 2 * MARGE);
                    }
                }
            }
            document.save(sortie);
            return new PlanningService.Document("emargement-" + seance.debut().toLocalDate() + "-" + seance.ecCode() + ".pdf", sortie.toByteArray());
        } catch (IOException e) {
            throw new UncheckedIOException("Erreur lors de la génération de la feuille d'émargement", e);
        }
    }

    private static float entete(PDPageContentStream flux, Etablissement etablissement, SeanceDto s, int page) throws IOException {
        float place = LARGEUR - 2 * MARGE;
        EcriturePdf.ecrire(flux, etablissement.getNom(), MARGE, HAUTEUR - 45, PDType1Font.HELVETICA_BOLD, 13, place - 60);
        EcriturePdf.ecrire(flux, "Page " + page, LARGEUR - MARGE - 40, HAUTEUR - 45, PDType1Font.HELVETICA, 9, 40);
        EcriturePdf.ecrire(flux, "Feuille d'émargement : " + s.ecIntitule(), MARGE, HAUTEUR - 66, PDType1Font.HELVETICA_BOLD, 12, place);
        EcriturePdf.ecrire(flux, "Le " + s.debut().format(ControlePlanning.DATE) + " de " + s.debut().format(ControlePlanning.HEURE) + " à " + s.fin().format(ControlePlanning.HEURE)
                + ", " + s.salle() + ". " + ReferentielPlanning.nommer(s.type(), s.groupes().stream().map(GroupeSeanceDto::code).toList())
                + ", " + s.enseignant() + ".", MARGE, HAUTEUR - 83, PDType1Font.HELVETICA, 10, place);
        return HAUTEUR - 112;
    }

    /** Écrit une ligne du tableau avec ses traits, et rend la hauteur de la suivante. */
    private static float rangee(PDPageContentStream flux, float y, String[] valeurs, PDType1Font police) throws IOException {
        flux.setStrokingColor(0.7f, 0.72f, 0.76f);
        for (int i = 0; i < valeurs.length; i++) {
            flux.addRect(COLONNES[i], y - 8, COLONNES[i + 1] - COLONNES[i], LIGNE);
        }
        flux.stroke();
        for (int i = 0; i < valeurs.length; i++) {
            EcriturePdf.ecrire(flux, valeurs[i], COLONNES[i] + 4, y, police, 10, COLONNES[i + 1] - COLONNES[i] - 8);
        }
        return y - LIGNE;
    }
}
