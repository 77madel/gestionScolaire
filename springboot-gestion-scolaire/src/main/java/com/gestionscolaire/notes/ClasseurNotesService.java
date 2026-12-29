package com.gestionscolaire.notes;

import com.gestionscolaire.dto.SansInternetDtos.CelluleDto;
import com.gestionscolaire.dto.SansInternetDtos.NotesLuesDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.fichier.SignatureFichier;
import com.gestionscolaire.frais.Francs;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.StatutNote;
import com.gestionscolaire.pdf.PagePdf;
import com.gestionscolaire.regles.Orthographe;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.ClasseurSimple;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.poi.openxml4j.exceptions.OpenXML4JRuntimeException;
import org.apache.poi.ooxml.POIXMLException;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/** Notes préparées dans un classeur, et fiches vierges à remplir à la main (NOT-14). Lire un classeur n'enregistre rien. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ClasseurNotesService {

    private static final int TAILLE_MAX = 1024 * 1024, LIGNES_MAX = 500, ERREURS_MAX = 20;
    private static final Map<String, StatutNote> CODES = Map.of("AJ", StatutNote.ABSENT_JUSTIFIE, "ANJ", StatutNote.ABSENT_NON_JUSTIFIE, "NN", StatutNote.NON_NOTE);

    private final EvaluationRepository evaluationRepository;
    private final NoteRepository noteRepository;
    private final ClasseRepository classeRepository;
    private final InscriptionRepository inscriptionRepository;
    private final EtablissementRepository etablissementRepository;
    private final SecurityService securite;

    public byte[] modele(UUID evaluationId) {
        Evaluation e = evaluation(evaluationId);
        Map<UUID, Note> notes = noteRepository.findByEvaluationId(evaluationId).stream().collect(Collectors.toMap(n -> n.getEleve().getId(), n -> n));
        List<List<Object>> lignes = eleves(e.getClasse().getId()).stream().map(x -> List.<Object>of(x.getMatricule(), x.getNom(), x.getPrenom(), ecrite(notes.get(x.getId())))).toList();
        return ClasseurSimple.generer("Notes", List.of("Matricule", "Nom", "Prénom", "Note sur " + e.getBareme().stripTrailingZeros().toPlainString() + " (ou AJ, ANJ, NN)"), lignes);
    }

    private static Object ecrite(Note n) {
        return n == null ? "" : n.getValeur() != null ? n.getValeur() : CODES.entrySet().stream().filter(c -> c.getValue() == n.getStatut()).map(Map.Entry::getKey).findFirst().orElse("");
    }

    /** Une case vide est ignorée : elle n'efface rien et n'est jamais un zéro. */
    public NotesLuesDto lire(UUID evaluationId, MultipartFile fichier) {
        Evaluation e = evaluation(evaluationId);
        if (fichier == null || fichier.isEmpty()) {
            throw new RegleGestionException("Aucun fichier reçu.");
        }
        if (fichier.getSize() > TAILLE_MAX) {
            throw new RegleGestionException("Le fichier dépasse 1 Mo.");
        }
        SignatureFichier.verifier(fichier, "application/zip");
        Map<String, Eleve> parMatricule = eleves(e.getClasse().getId()).stream().collect(Collectors.toMap(x -> x.getMatricule().toUpperCase(), x -> x));
        Map<UUID, CelluleDto> notes = new HashMap<>();
        List<String> erreurs = new ArrayList<>();
        try (XSSFWorkbook classeur = new XSSFWorkbook(fichier.getInputStream())) {
            Sheet feuille = classeur.getSheetAt(0);
            Row titres = feuille.getRow(feuille.getFirstRowNum() < 0 ? 0 : feuille.getFirstRowNum());
            int matricule = colonne(titres, "matricule"), note = colonne(titres, "note");
            if (matricule < 0 || note < 0) {
                throw new RegleGestionException("Le classeur doit avoir une colonne « Matricule » et une colonne « Note ». Partez du modèle à télécharger.");
            }
            if (feuille.getLastRowNum() > LIGNES_MAX) {
                throw new RegleGestionException("Le classeur a plus de " + LIGNES_MAX + " lignes. Ce n'est sans doute pas le bon fichier.");
            }
            DataFormatter lecteur = new DataFormatter(Locale.ROOT);
            for (int i = titres.getRowNum() + 1; i <= feuille.getLastRowNum(); i++) {
                Row ligne = feuille.getRow(i);
                String qui = ligne == null ? "" : lecteur.formatCellValue(ligne.getCell(matricule)).trim().toUpperCase();
                String valeur = ligne == null ? "" : texte(ligne.getCell(note), lecteur);
                if (valeur.isEmpty()) {
                    continue;
                }
                Eleve eleve = parMatricule.get(qui);
                String erreur = eleve == null ? "matricule « " + qui + " » inconnu dans cette classe" : notes.containsKey(eleve.getId()) ? "matricule « " + qui + " » déjà lu plus haut" : null;
                if (erreur == null) {
                    try {
                        notes.put(eleve.getId(), cellule(valeur, e.getBareme()));
                    } catch (RegleGestionException x) {
                        erreur = x.getMessage();
                    }
                }
                if (erreur != null && erreurs.size() < ERREURS_MAX) {
                    erreurs.add("Ligne " + (i + 1) + " : " + erreur + ".");
                }
            }
        } catch (IOException | POIXMLException | OpenXML4JRuntimeException | IllegalArgumentException x) {
            throw new RegleGestionException("Ce fichier n'est pas un classeur Excel lisible (.xlsx).");
        }
        if (notes.isEmpty() && erreurs.isEmpty()) {
            throw new RegleGestionException("Aucune note dans ce classeur.");
        }
        return new NotesLuesDto(notes, erreurs);
    }

    /** Un nombre garde sa valeur exacte, même si le classeur l'affiche arrondi. */
    private static String texte(Cell c, DataFormatter lecteur) {
        if (c != null && (c.getCellType() == CellType.NUMERIC || c.getCellType() == CellType.FORMULA && c.getCachedFormulaResultType() == CellType.NUMERIC)) {
            return BigDecimal.valueOf(c.getNumericCellValue()).stripTrailingZeros().toPlainString();
        }
        return c == null ? "" : c.getCellType() == CellType.FORMULA && c.getCachedFormulaResultType() == CellType.STRING ? c.getStringCellValue().trim() : lecteur.formatCellValue(c).trim();
    }

    private static CelluleDto cellule(String valeur, BigDecimal bareme) {
        StatutNote code = CODES.get(valeur.toUpperCase());
        if (code != null) {
            return new CelluleDto(code, null);
        }
        BigDecimal n;
        try {
            n = new BigDecimal(valeur.replace(',', '.').replaceAll("\\s", ""));
        } catch (NumberFormatException x) {
            throw new RegleGestionException("« " + valeur + " » n'est ni une note, ni AJ, ANJ ou NN");
        }
        if (n.signum() < 0 || n.compareTo(bareme) > 0) {
            throw new RegleGestionException("la note " + valeur + " n'est pas entre 0 et " + bareme.stripTrailingZeros().toPlainString());
        }
        if (n.stripTrailingZeros().scale() > 2) {
            throw new RegleGestionException("la note " + valeur + " a plus de deux chiffres après la virgule");
        }
        return new CelluleDto(StatutNote.NOTE, n);
    }

    private static int colonne(Row titres, String debut) {
        if (titres != null) {
            for (Cell c : titres) {
                if (c.getCellType() == CellType.STRING && Orthographe.sansAccents(c.getStringCellValue()).toLowerCase().trim().startsWith(debut)) {
                    return c.getColumnIndex();
                }
            }
        }
        return -1;
    }

    /** Fiche à imprimer : les noms de la classe et des cases vides. */
    public byte[] ficheVierge(UUID classeId) {
        Classe classe = classeRepository.findById(classeId).orElseThrow(() -> new ResourceNotFoundException("Classe", classeId));
        securite.verifierMemeEtablissement(classe.getEtablissementId());
        List<Eleve> eleves = eleves(classeId);
        if (eleves.isEmpty()) {
            throw new RegleGestionException("Cette classe n'a pas encore d'élève.");
        }
        String ecole = etablissementRepository.findById(TenantContext.get()).map(Etablissement::getNom).orElse("");
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            try (PagePdf page = new PagePdf(document, PDRectangle.A4, ecole + ", édité le " + Francs.DATE.format(LocalDate.now()))) {
                page.texte(ecole + ", " + classe.getAnneeScolaire().getLibelle(), PDType1Font.HELVETICA_BOLD, 11);
                page.espace(6);
                page.texte("FICHE DE NOTES, " + classe.getNom(), PDType1Font.HELVETICA_BOLD, 15);
                page.espace(8);
                float moitie = page.largeur() / 2;
                page.colonnes(new float[]{moitie, moitie}, PDType1Font.HELVETICA, 10.5f, List.of("Matière : ..........................................", "Enseignant : ......................................"));
                page.colonnes(new float[]{moitie, moitie}, PDType1Font.HELVETICA, 10.5f, List.of("Période : ..........................................", "Notes sur : ........................................"));
                page.texte("Écrivez en haut de chaque colonne l'évaluation et sa date. Absent justifié : AJ. Absent non justifié : ANJ. Non noté : NN.", PDType1Font.HELVETICA, 8.5f);
                page.espace(8);
                float[] largeurs = {24, 78, 171, 50, 50, 50, 50, 50};
                List<String> titres = List.of("N°", "Matricule", "Nom et prénom", "", "", "", "", "");
                page.rangee(largeurs, PDType1Font.HELVETICA_BOLD, 9.5f, true, titres);
                int n = 0;
                for (Eleve e : eleves) {
                    if (page.reserver(PagePdf.LIGNE)) {
                        page.rangee(largeurs, PDType1Font.HELVETICA_BOLD, 9.5f, true, titres);
                    }
                    page.rangee(largeurs, PDType1Font.HELVETICA, 9.5f, false, List.of(String.valueOf(++n), e.getMatricule(), e.getNom() + " " + e.getPrenom(), "", "", "", "", ""));
                }
            }
            document.save(sortie);
            return sortie.toByteArray();
        } catch (IOException x) {
            throw new UncheckedIOException("Fiche impossible à écrire", x);
        }
    }

    private List<Eleve> eleves(UUID classeId) {
        return inscriptionRepository.pourLesNotes(Set.of(classeId)).stream().map(Inscription::getEleve).toList();
    }

    private Evaluation evaluation(UUID id) {
        Evaluation e = evaluationRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Évaluation", id));
        securite.verifierMemeEtablissement(e.getEtablissementId());
        securite.verifierEnseignantAffecte(e.getEnseignant().getId(), e.getClasse().getId(), e.getMatiere().getId());
        return e;
    }
}
