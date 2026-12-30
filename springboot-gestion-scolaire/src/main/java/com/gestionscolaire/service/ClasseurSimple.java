package com.gestionscolaire.service;

import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

/** Classeur Excel : dans chaque feuille, une ligne d'en-têtes, puis du texte ou des nombres. */
public final class ClasseurSimple {

    private ClasseurSimple() {
    }

    /** nom : 31 caractères au plus, sans / ni ?. */
    public record Feuille(String nom, List<String> entetes, List<? extends List<?>> lignes) {
    }

    public static byte[] generer(String feuille, List<String> entetes, List<? extends List<?>> lignes) {
        return generer(List.of(new Feuille(feuille, entetes, lignes)));
    }

    public static byte[] generer(List<Feuille> feuilles) {
        try (XSSFWorkbook classeur = new XSSFWorkbook(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            Font gras = classeur.createFont();
            gras.setBold(true);
            CellStyle style = classeur.createCellStyle();
            style.setFont(gras);
            for (Feuille feuille : feuilles) {
                Sheet sheet = classeur.createSheet(feuille.nom());
                ecrire(sheet.createRow(0), feuille.entetes());
                sheet.getRow(0).forEach(cellule -> cellule.setCellStyle(style));
                for (int i = 0; i < feuille.lignes().size(); i++) {
                    ecrire(sheet.createRow(i + 1), feuille.lignes().get(i));
                }
                for (int i = 0; i < feuille.entetes().size(); i++) {
                    sheet.autoSizeColumn(i);
                }
            }
            classeur.write(sortie);
            return sortie.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Erreur lors de la génération du classeur", e);
        }
    }

    private static void ecrire(Row ligne, List<?> valeurs) {
        for (int i = 0; i < valeurs.size(); i++) {
            if (valeurs.get(i) instanceof Number nombre) {
                ligne.createCell(i).setCellValue(nombre.doubleValue());
            } else {
                ligne.createCell(i).setCellValue((String) valeurs.get(i));
            }
        }
    }
}
