package com.gestionscolaire.pdf;

import com.gestionscolaire.model.CreneauEdt;
import com.gestionscolaire.model.enums.JourSemaine;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;

/**
 * Génère l'emploi du temps hebdomadaire (classe, enseignant ou salle) en PDF pour affichage
 * et impression - cf. EDT-07. Un jour par section, triée Lundi -> Samedi, chaque créneau du
 * jour affiché sur une ligne (heure, matière, et l'information complémentaire pertinente selon
 * le point de vue - enseignant/classe - plus la salle).
 */
public final class EmploiDuTempsPdfGenerator {

    private static final float MARGE = 40f;
    private static final float LARGEUR_PAGE = PDRectangle.A4.getWidth();
    private static final float HAUTEUR_PAGE = PDRectangle.A4.getHeight();

    private static final JourSemaine[] JOURS_ORDONNES = {
            JourSemaine.LUNDI, JourSemaine.MARDI, JourSemaine.MERCREDI,
            JourSemaine.JEUDI, JourSemaine.VENDREDI, JourSemaine.SAMEDI
    };

    public enum PointDeVue { CLASSE, ENSEIGNANT, SALLE }

    private EmploiDuTempsPdfGenerator() {
    }

    public static byte[] generer(String titre, String sousTitre, List<CreneauEdt> creneaux, PointDeVue vue) {
        try (PDDocument document = new PDDocument()) {
            Etat etat = nouvellePage(document);

            texte(etat.cs, titre, MARGE, etat.y, PDType1Font.HELVETICA_BOLD, 16);
            etat.y -= 20;
            texte(etat.cs, sousTitre, MARGE, etat.y, PDType1Font.HELVETICA, 10);
            etat.y -= 24;

            for (JourSemaine jour : JOURS_ORDONNES) {
                List<CreneauEdt> duJour = creneaux.stream()
                        .filter(c -> c.getJourSemaine() == jour)
                        .sorted(Comparator.comparing(CreneauEdt::getHeureDebut))
                        .toList();

                garantirEspace(document, etat, 32);
                texte(etat.cs, libelleJour(jour), MARGE, etat.y, PDType1Font.HELVETICA_BOLD, 12);
                etat.y -= 8;
                etat.cs.setLineWidth(0.6f);
                etat.cs.moveTo(MARGE, etat.y);
                etat.cs.lineTo(LARGEUR_PAGE - MARGE, etat.y);
                etat.cs.stroke();
                etat.y -= 16;

                if (duJour.isEmpty()) {
                    texte(etat.cs, "Aucun cours.", MARGE, etat.y, PDType1Font.HELVETICA_OBLIQUE, 9);
                    etat.y -= 18;
                } else {
                    for (CreneauEdt c : duJour) {
                        garantirEspace(document, etat, 18);
                        String horaire = c.getHeureDebut().toString().substring(0, 5) + " - " + c.getHeureFin().toString().substring(0, 5);
                        String complement = switch (vue) {
                            case CLASSE -> c.getEnseignant().getPrenom() + " " + c.getEnseignant().getNom();
                            case ENSEIGNANT -> c.getClasse().getNom();
                            case SALLE -> c.getClasse().getNom() + " — " + c.getEnseignant().getPrenom() + " " + c.getEnseignant().getNom();
                        };
                        String ligne = horaire + "   " + c.getMatiere().getLibelle() + "   —   " + complement
                                + (vue != PointDeVue.SALLE ? "   (Salle " + c.getSalle().getNom() + ")" : "");
                        texte(etat.cs, ligne, MARGE + 10, etat.y, PDType1Font.HELVETICA, 10);
                        etat.y -= 16;
                    }
                }
                etat.y -= 8;
            }

            garantirEspace(document, etat, 12);
            texte(etat.cs, "Document généré le " + java.time.LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")),
                    MARGE, MARGE, PDType1Font.HELVETICA_OBLIQUE, 8);

            etat.cs.close();

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            document.save(baos);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Erreur lors de la génération de l'emploi du temps", e);
        }
    }

    private static final class Etat {
        PDPageContentStream cs;
        float y;
    }

    private static Etat nouvellePage(PDDocument document) throws IOException {
        PDPage page = new PDPage(PDRectangle.A4);
        document.addPage(page);
        Etat etat = new Etat();
        etat.cs = new PDPageContentStream(document, page);
        etat.y = HAUTEUR_PAGE - MARGE;
        return etat;
    }

    private static void garantirEspace(PDDocument document, Etat etat, float hauteurNecessaire) throws IOException {
        if (etat.y - hauteurNecessaire < MARGE) {
            etat.cs.close();
            Etat nouvel = nouvellePage(document);
            etat.cs = nouvel.cs;
            etat.y = nouvel.y;
        }
    }

    private static String libelleJour(JourSemaine jour) {
        return switch (jour) {
            case LUNDI -> "Lundi";
            case MARDI -> "Mardi";
            case MERCREDI -> "Mercredi";
            case JEUDI -> "Jeudi";
            case VENDREDI -> "Vendredi";
            case SAMEDI -> "Samedi";
        };
    }

    private static void texte(PDPageContentStream cs, String contenu, float x, float y, PDType1Font police, float taille) throws IOException {
        cs.beginText();
        cs.setFont(police, taille);
        cs.newLineAtOffset(x, y);
        cs.showText(contenu != null ? contenu : "");
        cs.endText();
    }
}
