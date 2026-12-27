package com.gestionscolaire.universite.service;

import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.ReglageFinance;
import com.gestionscolaire.universite.model.TypeOperation;
import com.gestionscolaire.universite.model.Versement;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.VersementRepository;
import com.gestionscolaire.universite.web.FinanceDtos.EncaissementsDto;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Écritures d'encaissement pour le logiciel comptable, en partie double (EF-FIN-12). */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ExportComptableService {

    private static final List<String> COLONNES = List.of("Journal", "Date", "Pièce", "Compte", "Libellé", "Débit", "Crédit");

    private final VersementRepository versementRepository;
    private final PerimetreCompte perimetre;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final ReglageFinanceService reglageService;
    private final VueFinance vue;

    private record Ecriture(String journal, String date, String piece, String compte, String libelle, long debit, long credit) {
    }

    public EncaissementsDto encaissements(LocalDate debut, LocalDate fin) {
        List<Versement> operations = operations(debut, fin);
        return new EncaissementsDto(operations.size(), operations.stream().mapToLong(Versement::getMontantSigne).sum(), CaisseService.totaux(operations));
    }

    public PlanningService.Document exporter(LocalDate debut, LocalDate fin, boolean csv) {
        List<Ecriture> ecritures = ecritures(operations(debut, fin));
        String nom = "ecritures-" + debut + "-" + fin;
        return csv ? new PlanningService.Document(nom + ".csv", csv(ecritures)) : new PlanningService.Document(nom + ".xlsx", classeur(ecritures));
    }

    /** Argent reçu ou annulé pendant la période, au jour de l'enregistrement. Un report d'avance n'est pas un encaissement. */
    private List<Versement> operations(LocalDate debut, LocalDate fin) {
        CaisseService.verifierPeriode(debut, fin);
        return perimetre.courant().parInscription(versementRepository.findByEtablissementIdAndDateVersementBetweenOrderByDateVersementAscNumeroAsc(TenantContext.get(), debut.atStartOfDay(),
                fin.atTime(LocalTime.MAX)).stream().filter(o -> o.getType() == TypeOperation.VERSEMENT || o.getType() == TypeOperation.ANNULATION).toList(), Versement::getInscriptionId);
    }

    private List<Ecriture> ecritures(List<Versement> operations) {
        ReglageFinance reglage = reglageService.reglage();
        Map<UUID, InscriptionUniversitaire> inscriptions = inscriptionRepository.findAllById(operations.stream().map(Versement::getInscriptionId).distinct().toList()).stream()
                .collect(Collectors.toMap(InscriptionUniversitaire::getId, Function.identity()));
        Map<UUID, Eleve> eleves = vue.eleves(inscriptions.values());
        List<Ecriture> ecritures = new ArrayList<>();
        for (Versement o : operations) {
            Eleve e = eleves.get(inscriptions.get(o.getInscriptionId()).getEleveId());
            boolean annulation = o.getType() == TypeOperation.ANNULATION;
            String date = o.getDateVersement().format(ControlePlanning.DATE);
            String libelle = (annulation ? "Annulation, " : "Frais, ") + e.getMatricule() + " " + e.getNom() + " " + e.getPrenom() + (o.getReference() == null ? "" : ", réf. " + o.getReference());
            long recu = annulation ? 0 : o.getMontant();
            long rendu = annulation ? o.getMontant() : 0;
            ecritures.add(new Ecriture(reglage.getJournal(), date, o.getNumero(), reglage.compte(o.getMode()), libelle, recu, rendu));
            ecritures.add(new Ecriture(reglage.getJournal(), date, o.getNumero(), reglage.getCompteEtudiants(), libelle, rendu, recu));
        }
        return ecritures;
    }

    /** Point-virgule et marque UTF-8 : le fichier s'ouvre directement dans Excel en français. */
    private static byte[] csv(List<Ecriture> ecritures) {
        StringBuilder texte = new StringBuilder("\uFEFF").append(String.join(";", COLONNES)).append("\r\n");
        for (Ecriture e : ecritures) {
            texte.append(List.of(e.journal(), e.date(), e.piece(), e.compte(), e.libelle()).stream().map(ExportComptableService::cellule).collect(Collectors.joining(";")))
                    .append(';').append(e.debit()).append(';').append(e.credit()).append("\r\n");
        }
        return texte.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Un texte qui commence par un signe de formule serait exécuté par le tableur. */
    private static String cellule(String texte) {
        String sur = texte.matches("^[=+\\-@\\t\\r].*") ? "'" + texte : texte;
        return sur.matches("(?s).*[;\"\\r\\n].*") ? "\"" + sur.replace("\"", "\"\"") + "\"" : sur;
    }

    private static byte[] classeur(List<Ecriture> ecritures) {
        try (XSSFWorkbook classeur = new XSSFWorkbook(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            Sheet feuille = classeur.createSheet("Écritures");
            Font gras = classeur.createFont();
            gras.setBold(true);
            CellStyle style = classeur.createCellStyle();
            style.setFont(gras);
            Row titres = feuille.createRow(0);
            for (int i = 0; i < COLONNES.size(); i++) {
                titres.createCell(i).setCellValue(COLONNES.get(i));
                titres.getCell(i).setCellStyle(style);
            }
            for (Ecriture e : ecritures) {
                Row ligne = feuille.createRow(feuille.getLastRowNum() + 1);
                List<String> textes = List.of(e.journal(), e.date(), e.piece(), e.compte(), e.libelle());
                for (int i = 0; i < textes.size(); i++) {
                    ligne.createCell(i).setCellValue(textes.get(i));
                }
                ligne.createCell(5).setCellValue(e.debit());
                ligne.createCell(6).setCellValue(e.credit());
            }
            Row total = feuille.createRow(feuille.getLastRowNum() + 1);
            total.createCell(4).setCellValue("Total");
            total.createCell(5).setCellValue(ecritures.stream().mapToLong(Ecriture::debit).sum());
            total.createCell(6).setCellValue(ecritures.stream().mapToLong(Ecriture::credit).sum());
            total.forEach(c -> c.setCellStyle(style));
            for (int i = 0; i < COLONNES.size(); i++) {
                feuille.autoSizeColumn(i);
            }
            classeur.write(sortie);
            return sortie.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Erreur lors de la génération du classeur", e);
        }
    }
}
