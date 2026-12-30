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
import java.time.LocalTime;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Semaine en grille, sur une page en largeur, prête à afficher (EDT-07). */
public final class EmploiDuTempsPdfGenerator {

    private static final PDRectangle PAGE = new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth());
    private static final float MARGE = 30, HEURES = 70, TETE = 20;

    public enum PointDeVue { CLASSE, ENSEIGNANT, SALLE }

    private record Heure(LocalTime debut, LocalTime fin) {
    }

    private EmploiDuTempsPdfGenerator() {
    }

    public static byte[] generer(String ecole, String titre, String sousTitre, List<CreneauEdt> cours, PointDeVue vue) {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage(PAGE);
            document.addPage(page);
            try (PDPageContentStream flux = new PDPageContentStream(document, page)) {
                float large = PAGE.getWidth() - 2 * MARGE, y = PAGE.getHeight() - MARGE - 12;
                EcriturePdf.ecrire(flux, ecole, MARGE, y, PDType1Font.HELVETICA, 10, large);
                EcriturePdf.ecrire(flux, titre, MARGE, y - 20, PDType1Font.HELVETICA_BOLD, 16, large);
                EcriturePdf.ecrire(flux, sousTitre, MARGE, y - 35, PDType1Font.HELVETICA, 9, large);
                grille(flux, cours, vue, y - 48, large);
            }
            ByteArrayOutputStream sortie = new ByteArrayOutputStream();
            document.save(sortie);
            return sortie.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Emploi du temps impossible à écrire", e);
        }
    }

    private static void grille(PDPageContentStream flux, List<CreneauEdt> cours, PointDeVue vue, float haut, float large) throws IOException {
        List<JourSemaine> jours = Stream.of(JourSemaine.values()).filter(j -> j != JourSemaine.SAMEDI || cours.stream().anyMatch(c -> c.getJourSemaine() == j)).toList();
        List<Heure> heures = cours.stream().map(c -> new Heure(c.getHeureDebut(), c.getHeureFin())).distinct()
                .sorted(java.util.Comparator.comparing(Heure::debut).thenComparing(Heure::fin)).toList();
        float colonne = (large - HEURES) / jours.size(), ligne = heures.isEmpty() ? 40 : Math.min(52, (haut - MARGE - TETE) / heures.size());
        flux.setStrokingColor(0.7f, 0.72f, 0.76f);
        cadre(flux, MARGE, haut - TETE, HEURES, TETE, true);
        for (int j = 0; j < jours.size(); j++) {
            cadre(flux, MARGE + HEURES + j * colonne, haut - TETE, colonne, TETE, true);
            String jour = jours.get(j).name();
            EcriturePdf.ecrire(flux, jour.charAt(0) + jour.substring(1).toLowerCase(), MARGE + HEURES + j * colonne + 5, haut - TETE + 6, PDType1Font.HELVETICA_BOLD, 10, colonne - 10);
        }
        if (heures.isEmpty()) {
            EcriturePdf.ecrire(flux, "Aucun cours.", MARGE, haut - TETE - 20, PDType1Font.HELVETICA, 10, large);
        }
        for (int h = 0; h < heures.size(); h++) {
            Heure heure = heures.get(h);
            float bas = haut - TETE - (h + 1) * ligne;
            cadre(flux, MARGE, bas, HEURES, ligne, true);
            EcriturePdf.ecrire(flux, heure.debut() + " - " + heure.fin(), MARGE + 4, bas + ligne / 2 - 3, PDType1Font.HELVETICA_BOLD, 9, HEURES - 8);
            for (int j = 0; j < jours.size(); j++) {
                float x = MARGE + HEURES + j * colonne;
                cadre(flux, x, bas, colonne, ligne, false);
                JourSemaine jour = jours.get(j);
                List<CreneauEdt> ici = cours.stream().filter(c -> c.getJourSemaine() == jour && c.getHeureDebut().equals(heure.debut()) && c.getHeureFin().equals(heure.fin())).toList();
                if (!ici.isEmpty()) {
                    // Des classes réunies tiennent dans une seule case.
                    CreneauEdt c = ici.get(0);
                    String classes = ici.stream().map(k -> k.getClasse().getNom()).distinct().sorted().collect(Collectors.joining(" + "));
                    String enseignant = c.getEnseignant().getPrenom() + " " + c.getEnseignant().getNom();
                    float pas = Math.min(12, (ligne - 6) / 3);
                    EcriturePdf.ecrire(flux, c.getMatiere().getLibelle(), x + 5, bas + ligne - pas, PDType1Font.HELVETICA_BOLD, Math.min(9.5f, pas), colonne - 10);
                    EcriturePdf.ecrire(flux, vue == PointDeVue.CLASSE ? enseignant : classes, x + 5, bas + ligne - 2 * pas, PDType1Font.HELVETICA, Math.min(8.5f, pas), colonne - 10);
                    EcriturePdf.ecrire(flux, vue == PointDeVue.SALLE ? enseignant : "Salle " + c.getSalle().getNom(), x + 5, bas + ligne - 3 * pas, PDType1Font.HELVETICA, Math.min(8.5f, pas), colonne - 10);
                }
            }
        }
    }

    private static void cadre(PDPageContentStream flux, float x, float y, float largeur, float hauteur, boolean fond) throws IOException {
        if (fond) {
            flux.setNonStrokingColor(0.94f, 0.95f, 0.97f);
            flux.addRect(x, y, largeur, hauteur);
            flux.fill();
            flux.setNonStrokingColor(0f, 0f, 0f);
        }
        flux.addRect(x, y, largeur, hauteur);
        flux.stroke();
    }
}
