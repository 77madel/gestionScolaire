package com.gestionscolaire.excel;

import com.gestionscolaire.model.Inscription;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

/** Génère la liste des élèves inscrits (export Excel, filtrable par classe/niveau/statut). */
public final class ListeElevesExcelGenerator {

    private static final String[] ENTETES = {"Matricule", "Nom", "Prénom", "Date de naissance", "Classe", "Niveau", "Statut", "Sexe", "Dossier", "Matricule officiel", "NINA", "Père", "Mère"};

    private ListeElevesExcelGenerator() {
    }

    public static byte[] generer(List<Inscription> inscriptions) {
        try (XSSFWorkbook classeur = new XSSFWorkbook(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Sheet feuille = classeur.createSheet("Élèves");

            CellStyle styleEntete = classeur.createCellStyle();
            Font policeEntete = classeur.createFont();
            policeEntete.setBold(true);
            styleEntete.setFont(policeEntete);

            Row ligneEntete = feuille.createRow(0);
            for (int i = 0; i < ENTETES.length; i++) {
                Cell cellule = ligneEntete.createCell(i);
                cellule.setCellValue(ENTETES[i]);
                cellule.setCellStyle(styleEntete);
            }

            int numeroLigne = 1;
            for (Inscription inscription : inscriptions) {
                Row ligne = feuille.createRow(numeroLigne++);
                ligne.createCell(0).setCellValue(inscription.getEleve().getMatricule());
                ligne.createCell(1).setCellValue(inscription.getEleve().getNom());
                ligne.createCell(2).setCellValue(inscription.getEleve().getPrenom());
                ligne.createCell(3).setCellValue(
                        inscription.getEleve().getDateNaissance() == null ? "" : inscription.getEleve().isNaissanceApproximative()
                                ? "vers " + inscription.getEleve().getDateNaissance().getYear() : inscription.getEleve().getDateNaissance().toString());
                ligne.createCell(4).setCellValue(inscription.getClasse().getNom());
                ligne.createCell(5).setCellValue(inscription.getClasse().getNiveau().getLibelle());
                ligne.createCell(6).setCellValue(libelleStatut(inscription.getEleve().getStatutScolarite()));
                ligne.createCell(7).setCellValue(String.valueOf(inscription.getEleve().getSexe()));
                ligne.createCell(8).setCellValue(inscription.getStatut().libelle());
                ligne.createCell(9).setCellValue(inscription.getEleve().getMatriculeOfficiel());
                ligne.createCell(10).setCellValue(inscription.getEleve().getNina());
                ligne.createCell(11).setCellValue(inscription.getEleve().getNomPere());
                ligne.createCell(12).setCellValue(inscription.getEleve().getNomMere());
            }

            for (int i = 0; i < ENTETES.length; i++) {
                feuille.autoSizeColumn(i);
            }

            classeur.write(baos);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Erreur lors de la génération de l'export Excel des élèves", e);
        }
    }

    private static String libelleStatut(Object statut) {
        if (statut == null) return "-";
        return switch (statut.toString()) {
            case "ACTIF" -> "Actif";
            case "EN_ATTENTE_DECISION" -> "En attente de décision";
            case "EN_ATTENTE_PASSAGE" -> "En attente de passage";
            case "REDOUBLANT" -> "Redoublant";
            case "SORTI" -> "Sorti";
            default -> statut.toString();
        };
    }
}
