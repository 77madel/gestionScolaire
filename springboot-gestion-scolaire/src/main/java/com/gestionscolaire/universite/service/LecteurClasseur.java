package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Lecture de la première feuille d'un classeur .xlsx dont la première ligne porte les titres de colonnes. */
final class LecteurClasseur {

    static final int LIGNES_MAX = 500;
    private static final long TAILLE_MAX = 5 * 1024 * 1024; // 5 Mo
    private static final DateTimeFormatter DATE_FR =
            DateTimeFormatter.ofPattern("d/M/uuuu").withResolverStyle(ResolverStyle.STRICT);

    private LecteurClasseur() {
    }

    /** numero : numéro de la ligne dans Excel, pour que l'agent la retrouve. */
    record Ligne(int numero, Map<String, String> valeurs) {

        /** Texte de la colonne, null si elle est vide ou absente. */
        String texte(String colonne) {
            return valeurs.get(cle(colonne));
        }

        String obligatoire(String colonne) {
            String valeur = texte(colonne);
            if (valeur == null) {
                throw new RegleGestionException("« " + colonne + " » est vide.");
            }
            return valeur;
        }

        LocalDate date(String colonne) {
            String valeur = texte(colonne);
            if (valeur == null) {
                return null;
            }
            try {
                return valeur.contains("/") ? LocalDate.parse(valeur, DATE_FR) : LocalDate.parse(valeur);
            } catch (DateTimeException e) {
                throw new RegleGestionException("« " + colonne + " » : « " + valeur + " » n'est pas une date valable (jj/mm/aaaa).");
            }
        }

        Integer entier(String colonne) {
            BigDecimal nombre = nombre(colonne);
            try {
                return nombre == null ? null : nombre.intValueExact();
            } catch (ArithmeticException e) {
                throw new RegleGestionException("« " + colonne + " » doit être un nombre entier.");
            }
        }

        BigDecimal nombre(String colonne) {
            String valeur = texte(colonne);
            try {
                return valeur == null ? null : new BigDecimal(valeur.replaceAll("[\\s\u202f]", "").replace(',', '.'));
            } catch (NumberFormatException e) {
                throw new RegleGestionException("« " + colonne + " » : « " + valeur + " » n'est pas un nombre.");
            }
        }
    }

    static List<Ligne> lire(MultipartFile fichier, List<String> colonnesExigees) {
        if (fichier == null || fichier.isEmpty()) {
            throw new RegleGestionException("Aucun fichier reçu.");
        }
        if (fichier.getSize() > TAILLE_MAX) {
            throw new RegleGestionException("Le classeur dépasse 5 Mo.");
        }
        try (InputStream flux = fichier.getInputStream(); XSSFWorkbook classeur = new XSSFWorkbook(flux)) {
            return lire(classeur.getSheetAt(0), colonnesExigees);
        } catch (RegleGestionException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            // POI signale un fichier illisible par des exceptions très diverses selon l'endroit abîmé.
            throw new RegleGestionException("Ce fichier n'est pas un classeur Excel lisible : enregistrez-le au format .xlsx.");
        }
    }

    private static List<Ligne> lire(Sheet feuille, List<String> colonnesExigees) {
        Row entetes = feuille.getRow(0);
        Map<Integer, String> colonnes = new HashMap<>();
        if (entetes != null) {
            for (Cell cellule : entetes) {
                String titre = texte(cellule);
                if (titre != null && colonnes.containsValue(cle(titre))) {
                    throw new RegleGestionException("La colonne « " + titre + " » est présente deux fois.");
                }
                if (titre != null) {
                    colonnes.put(cellule.getColumnIndex(), cle(titre));
                }
            }
        }
        List<String> absentes = colonnesExigees.stream().filter(c -> !colonnes.containsValue(cle(c))).toList();
        if (!absentes.isEmpty()) {
            throw new RegleGestionException("Colonnes absentes de la première ligne : " + String.join(", ", absentes)
                    + ". Partez du modèle à télécharger.");
        }
        List<Ligne> lignes = new ArrayList<>();
        for (Row rangee : feuille) {
            if (rangee.getRowNum() == 0) {
                continue;
            }
            Map<String, String> valeurs = new HashMap<>();
            for (Cell cellule : rangee) {
                String valeur = texte(cellule);
                if (valeur != null && colonnes.containsKey(cellule.getColumnIndex())) {
                    valeurs.put(colonnes.get(cellule.getColumnIndex()), valeur);
                }
            }
            if (valeurs.isEmpty()) {
                continue;
            }
            if (lignes.size() == LIGNES_MAX) {
                throw new RegleGestionException("Un classeur contient au plus " + LIGNES_MAX + " lignes : partagez-le en plusieurs fichiers.");
            }
            lignes.add(new Ligne(rangee.getRowNum() + 1, valeurs));
        }
        if (lignes.isEmpty()) {
            throw new RegleGestionException("Le classeur ne contient aucune ligne sous les titres.");
        }
        return lignes;
    }

    /** Valeur affichable : une date au format ISO, un nombre sans décimale inutile (téléphone, année). */
    private static String texte(Cell cellule) {
        CellType type = cellule.getCellType() == CellType.FORMULA ? cellule.getCachedFormulaResultType() : cellule.getCellType();
        String valeur = switch (type) {
            case NUMERIC -> DateUtil.isCellDateFormatted(cellule) ? cellule.getLocalDateTimeCellValue().toLocalDate().toString()
                    : new BigDecimal(String.valueOf(cellule.getNumericCellValue())).stripTrailingZeros().toPlainString();
            case STRING -> cellule.getStringCellValue();
            case BOOLEAN, BLANK -> new DataFormatter().formatCellValue(cellule);
            default -> throw new RegleGestionException("La cellule " + cellule.getAddress() + " contient une erreur de formule.");
        };
        valeur = valeur.replace('\u00a0', ' ').trim();
        return valeur.isEmpty() ? null : valeur;
    }

    /** « Prénom * » et « PRENOM » désignent la même colonne. */
    static String cle(String titre) {
        return Normalizer.normalize(titre, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]", "");
    }
}
