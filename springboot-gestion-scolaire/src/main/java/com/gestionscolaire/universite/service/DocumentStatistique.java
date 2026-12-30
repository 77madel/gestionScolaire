package com.gestionscolaire.universite.service;

import com.gestionscolaire.pdf.PagePdf;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.universite.model.FormatStatistique;
import com.gestionscolaire.universite.web.StatistiqueDtos.ChiffreDto;
import com.gestionscolaire.universite.web.StatistiqueDtos.ColonneDto;
import com.gestionscolaire.universite.web.StatistiqueDtos.LigneDto;
import com.gestionscolaire.universite.web.StatistiqueDtos.StatistiqueDto;
import com.gestionscolaire.universite.web.StatistiqueDtos.TableauDto;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.WorkbookUtil;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.IntStream;

/** Les tableaux affichés à l'écran, en PDF ou en classeur (EF-PIL-07). */
final class DocumentStatistique {

    private static final PDType1Font GRAS = PDType1Font.HELVETICA_BOLD;
    private static final PDType1Font NORMAL = PDType1Font.HELVETICA;
    /** Une colonne de texte prend la place de trois colonnes de chiffres. */
    private static final float PART_TEXTE = 3;

    private DocumentStatistique() {
    }

    static PlanningService.Document produire(Etablissement etablissement, StatistiqueDto s, String nom, boolean classeur) {
        String fichier = nom + "-" + s.annee();
        try {
            return classeur ? new PlanningService.Document(fichier + ".xlsx", classeur(s)) : new PlanningService.Document(fichier + ".pdf", pdf(etablissement, s));
        } catch (IOException e) {
            throw new UncheckedIOException("Erreur lors de la génération des statistiques", e);
        }
    }

    // --- PDF ---

    private static byte[] pdf(Etablissement etablissement, StatistiqueDto s) throws IOException {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            PDRectangle paysage = new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth());
            try (PagePdf page = new PagePdf(document, paysage, s.titre() + ", " + s.annee())) {
                if (s.entete() != null) {
                    for (String ligne : s.entete().split("\\R")) {
                        page.texte(ligne, NORMAL, 10);
                    }
                    page.espace(4);
                }
                page.texte(etablissement.getNom(), GRAS, 13);
                page.espace(4);
                page.texte(s.titre() + ", année académique " + s.annee(), GRAS, 15);
                page.texte("Édité le " + LocalDate.now().format(ControlePlanning.DATE), NORMAL, 9);
                page.espace(8);
                for (ChiffreDto c : s.chiffres()) {
                    page.reserver(30);
                    page.texte(c.titre() + " : " + texte(c.valeur(), c.format()) + (c.precedent() == null ? "" : " (année précédente : " + texte(c.precedent(), c.format()) + ")"), GRAS, 10);
                    page.paragraphe(c.definition(), 8);
                    page.espace(4);
                }
                for (TableauDto t : s.tableaux()) {
                    tableau(page, t);
                }
            }
            document.save(sortie);
            return sortie.toByteArray();
        }
    }

    private static void tableau(PagePdf page, TableauDto t) throws IOException {
        page.reserver(90);
        page.espace(12);
        page.texte(t.titre(), GRAS, 12);
        if (t.note() != null) {
            page.paragraphe(t.note(), 8);
        }
        page.espace(4);
        float parts = (float) t.colonnes().stream().mapToDouble(c -> c.format() == FormatStatistique.TEXTE ? PART_TEXTE : 1).sum();
        float[] largeurs = new float[t.colonnes().size()];
        for (int i = 0; i < largeurs.length; i++) {
            largeurs[i] = page.largeur() * (t.colonnes().get(i).format() == FormatStatistique.TEXTE ? PART_TEXTE : 1) / parts;
        }
        List<String> titres = t.colonnes().stream().map(ColonneDto::titre).toList();
        page.rangee(largeurs, GRAS, 8, true, titres);
        for (int i = 0; i < t.lignes().size(); i++) {
            LigneDto l = t.lignes().get(i);
            // Le total ne part pas seul sur la page suivante.
            boolean derniere = t.total() != null && i == t.lignes().size() - 1;
            if (page.reserver(derniere ? 2 * PagePdf.LIGNE : PagePdf.LIGNE)) {
                page.rangee(largeurs, GRAS, 8, true, titres);
            }
            page.rangee(largeurs, NORMAL, 9, false, textes(t, l.valeurs()));
        }
        if (t.total() != null) {
            page.reserver(PagePdf.LIGNE);
            page.rangee(largeurs, GRAS, 9, false, textes(t, t.total()));
        }
    }

    private static List<String> textes(TableauDto t, List<Object> valeurs) {
        return IntStream.range(0, valeurs.size()).mapToObj(i -> texte(valeurs.get(i), t.colonnes().get(i).format())).toList();
    }

    private static String texte(Object valeur, FormatStatistique format) {
        if (valeur == null) {
            return "-";
        }
        if (!(valeur instanceof Number n)) {
            return valeur.toString();
        }
        return switch (format) {
            case MONTANT -> VueFinance.montant(n.longValue());
            case TAUX -> nombre(n) + " %";
            case HEURES -> nombre(n) + " h";
            case ECART -> (n.doubleValue() > 0 ? "+" : "") + nombre(n);
            case NOMBRE, TEXTE -> nombre(n);
        };
    }

    private static String nombre(Number n) {
        NumberFormat format = NumberFormat.getInstance(Locale.FRENCH);
        format.setMaximumFractionDigits(2);
        return format.format(n).replaceAll("[\\u00a0\\u202f]", " ");
    }

    // --- Classeur ---

    private static byte[] classeur(StatistiqueDto s) throws IOException {
        try (XSSFWorkbook classeur = new XSSFWorkbook(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            Font gras = classeur.createFont();
            gras.setBold(true);
            CellStyle titre = classeur.createCellStyle();
            titre.setFont(gras);
            Map<FormatStatistique, CellStyle> styles = new EnumMap<>(FormatStatistique.class);
            for (FormatStatistique f : FormatStatistique.values()) {
                CellStyle style = classeur.createCellStyle();
                style.setDataFormat(classeur.createDataFormat().getFormat(switch (f) {
                    case TEXTE -> "@";
                    case NOMBRE, MONTANT -> "#,##0";
                    case ECART -> "+#,##0;-#,##0;0";
                    case TAUX -> "0.0\" %\"";
                    case HEURES -> "#,##0.0#";
                }));
                styles.put(f, style);
            }
            if (!s.chiffres().isEmpty()) {
                Sheet feuille = classeur.createSheet("Chiffres");
                rang(feuille, List.of(s.titre() + ", " + s.annee()), titre);
                rang(feuille, List.of("Chiffre", "Valeur", "Année précédente", "Définition"), titre);
                for (ChiffreDto c : s.chiffres()) {
                    Row ligne = feuille.createRow(feuille.getLastRowNum() + 1);
                    ligne.createCell(0).setCellValue(c.titre());
                    ecrire(ligne.createCell(1), c.valeur(), styles.get(c.format()));
                    ecrire(ligne.createCell(2), c.precedent(), styles.get(c.format()));
                    ligne.createCell(3).setCellValue(c.definition());
                }
                IntStream.range(0, 3).forEach(feuille::autoSizeColumn);
            }
            for (TableauDto t : s.tableaux()) {
                Sheet feuille = classeur.createSheet(WorkbookUtil.createSafeSheetName((classeur.getNumberOfSheets() + 1) + " " + t.titre()));
                if (s.entete() != null) {
                    for (String ligne : s.entete().split("\\R")) {
                        rang(feuille, List.of(ligne), null);
                    }
                }
                rang(feuille, List.of(s.titre() + ", " + s.annee()), titre);
                rang(feuille, List.of(t.titre() + (t.note() == null ? "" : ". " + t.note())), null);
                rang(feuille, t.colonnes().stream().map(ColonneDto::titre).toList(), titre);
                for (LigneDto l : t.lignes()) {
                    valeurs(feuille, t, l.valeurs(), styles);
                }
                if (t.total() != null) {
                    valeurs(feuille, t, t.total(), styles).getCell(0).setCellStyle(titre);
                }
                feuille.setColumnWidth(0, 40 * 256);
                IntStream.range(1, t.colonnes().size()).forEach(i -> feuille.setColumnWidth(i, 18 * 256));
            }
            classeur.write(sortie);
            return sortie.toByteArray();
        }
    }

    private static Row valeurs(Sheet feuille, TableauDto t, List<Object> valeurs, Map<FormatStatistique, CellStyle> styles) {
        Row ligne = feuille.createRow(feuille.getLastRowNum() + 1);
        for (int i = 0; i < valeurs.size(); i++) {
            ecrire(ligne.createCell(i), valeurs.get(i), styles.get(t.colonnes().get(i).format()));
        }
        return ligne;
    }

    private static void ecrire(Cell cellule, Object valeur, CellStyle style) {
        cellule.setCellStyle(style);
        if (valeur instanceof Number n) {
            cellule.setCellValue(n.doubleValue());
        } else if (valeur != null) {
            cellule.setCellValue(valeur.toString());
        }
    }

    private static void rang(Sheet feuille, List<String> textes, CellStyle style) {
        Row ligne = feuille.createRow(feuille.getLastRowNum() + 1);
        for (int i = 0; i < textes.size(); i++) {
            Cell cellule = ligne.createCell(i);
            cellule.setCellValue(textes.get(i));
            if (style != null) {
                cellule.setCellStyle(style);
            }
        }
    }
}
