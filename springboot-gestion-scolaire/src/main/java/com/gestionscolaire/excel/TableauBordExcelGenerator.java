package com.gestionscolaire.excel;

import com.gestionscolaire.dto.EffectifClasseDto;
import com.gestionscolaire.dto.EffectifNiveauDto;
import com.gestionscolaire.dto.TableauBordDto;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

/** Génère l'export Excel du tableau de bord de direction (résumé, effectifs par niveau/classe) - cf. STA-03. */
public final class TableauBordExcelGenerator {

    private TableauBordExcelGenerator() {
    }

    public static byte[] generer(TableauBordDto donnees, String anneeLibelle) {
        try (XSSFWorkbook classeur = new XSSFWorkbook(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            CellStyle styleEntete = styleEntete(classeur);

            genererFeuilleResume(classeur, styleEntete, donnees, anneeLibelle);
            genererFeuilleNiveaux(classeur, styleEntete, donnees);
            genererFeuilleClasses(classeur, styleEntete, donnees);

            classeur.write(baos);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Erreur lors de la génération de l'export Excel du tableau de bord", e);
        }
    }

    private static void genererFeuilleResume(XSSFWorkbook classeur, CellStyle styleEntete, TableauBordDto donnees, String anneeLibelle) {
        Sheet feuille = classeur.createSheet("Résumé");
        int i = 0;
        ligneCle(feuille, i++, "Année scolaire", anneeLibelle, styleEntete);
        ligneCle(feuille, i++, "Effectif total", String.valueOf(donnees.effectifTotal()), styleEntete);
        ligneCle(feuille, i++, "Taux d'absentéisme (%)", String.valueOf(donnees.tauxAbsenteisme()), styleEntete);
        ligneCle(feuille, i++, "Absences/retards non justifiés", String.valueOf(donnees.totalAbsencesNonJustifiees()), styleEntete);
        ligneCle(feuille, i++, "Taux de réussite (%)", String.valueOf(donnees.tauxReussite()), styleEntete);
        ligneCle(feuille, i, "Décisions de fin d'année validées", String.valueOf(donnees.totalDecisionsValidees()), styleEntete);

        for (int c = 0; c < 2; c++) {
            feuille.autoSizeColumn(c);
        }
    }

    private static void ligneCle(Sheet feuille, int index, String cle, String valeur, CellStyle styleCle) {
        Row ligne = feuille.createRow(index);
        Cell celluleCle = ligne.createCell(0);
        celluleCle.setCellValue(cle);
        celluleCle.setCellStyle(styleCle);
        ligne.createCell(1).setCellValue(valeur);
    }

    private static void genererFeuilleNiveaux(XSSFWorkbook classeur, CellStyle styleEntete, TableauBordDto donnees) {
        Sheet feuille = classeur.createSheet("Effectifs par niveau");
        String[] entetes = {"Niveau", "Effectif"};
        Row ligneEntete = feuille.createRow(0);
        for (int c = 0; c < entetes.length; c++) {
            Cell cellule = ligneEntete.createCell(c);
            cellule.setCellValue(entetes[c]);
            cellule.setCellStyle(styleEntete);
        }

        int numeroLigne = 1;
        for (EffectifNiveauDto niveau : donnees.effectifsParNiveau()) {
            Row ligne = feuille.createRow(numeroLigne++);
            ligne.createCell(0).setCellValue(niveau.niveauLibelle());
            ligne.createCell(1).setCellValue(niveau.effectif());
        }
        for (int c = 0; c < entetes.length; c++) {
            feuille.autoSizeColumn(c);
        }
    }

    private static void genererFeuilleClasses(XSSFWorkbook classeur, CellStyle styleEntete, TableauBordDto donnees) {
        Sheet feuille = classeur.createSheet("Effectifs par classe");
        String[] entetes = {"Classe", "Niveau", "Effectif", "Capacité max."};
        Row ligneEntete = feuille.createRow(0);
        for (int c = 0; c < entetes.length; c++) {
            Cell cellule = ligneEntete.createCell(c);
            cellule.setCellValue(entetes[c]);
            cellule.setCellStyle(styleEntete);
        }

        int numeroLigne = 1;
        for (EffectifClasseDto classe : donnees.effectifsParClasse()) {
            Row ligne = feuille.createRow(numeroLigne++);
            ligne.createCell(0).setCellValue(classe.classeNom());
            ligne.createCell(1).setCellValue(classe.niveauLibelle());
            ligne.createCell(2).setCellValue(classe.effectif());
            ligne.createCell(3).setCellValue(classe.effectifMax() != null ? classe.effectifMax() : 0);
        }
        for (int c = 0; c < entetes.length; c++) {
            feuille.autoSizeColumn(c);
        }
    }

    private static CellStyle styleEntete(XSSFWorkbook classeur) {
        CellStyle style = classeur.createCellStyle();
        Font police = classeur.createFont();
        police.setBold(true);
        style.setFont(police);
        return style;
    }
}
