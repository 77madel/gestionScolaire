package com.gestionscolaire.controller;

import com.gestionscolaire.dto.FicheUniversiteDto;
import com.gestionscolaire.dto.StatistiquesPlateformeDto;
import com.gestionscolaire.dto.TableauBordDto;
import com.gestionscolaire.service.StatistiquePlateformeService;
import com.gestionscolaire.service.StatistiqueService;
import com.gestionscolaire.universite.service.UniversitesPlateformeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Tableau de bord de direction : indicateurs clés de l'année scolaire active (cf. STA-01), et
 * exports PDF/Excel pour le reporting interne ou envers les autorités éducatives (cf. STA-03).
 */
@RestController
@RequestMapping("/api/statistiques")
@RequiredArgsConstructor
public class StatistiqueController {

    private final StatistiqueService statistiqueService;
    private final StatistiquePlateformeService statistiquePlateformeService;
    private final UniversitesPlateformeService universitesPlateformeService;

    /** Agrégats tous établissements confondus, réservé au SUPER_ADMIN - cf. SecurityConfig. */
    @GetMapping("/plateforme")
    public StatistiquesPlateformeDto plateforme() {
        return statistiquePlateformeService.genererStatistiquesPlateforme();
    }

    /** Chiffres de chaque université, réservé au SUPER_ADMIN - cf. SecurityConfig. */
    @GetMapping("/plateforme/universites")
    public List<FicheUniversiteDto> universites() {
        return universitesPlateformeService.universites();
    }

    @GetMapping("/tableau-bord")
    @PreAuthorize("hasAnyRole('ADMINISTRATEUR','RESPONSABLE_PEDAGOGIQUE')")
    public TableauBordDto tableauBord() {
        return statistiqueService.genererTableauBord();
    }

    @GetMapping(value = "/tableau-bord/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize("hasAnyRole('ADMINISTRATEUR','RESPONSABLE_PEDAGOGIQUE')")
    public ResponseEntity<byte[]> tableauBordPdf() {
        byte[] pdf = statistiqueService.genererTableauBordPdf();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"tableau-bord-" + nomFichier() + ".pdf\"")
                .body(pdf);
    }

    @GetMapping("/tableau-bord/excel")
    @PreAuthorize("hasAnyRole('ADMINISTRATEUR','RESPONSABLE_PEDAGOGIQUE')")
    public ResponseEntity<byte[]> tableauBordExcel() {
        byte[] excel = statistiqueService.genererTableauBordExcel();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"tableau-bord-" + nomFichier() + ".xlsx\"")
                .body(excel);
    }

    private String nomFichier() {
        return LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
    }
}
