package com.gestionscolaire.universite.service;

import com.gestionscolaire.pdf.PagePdf;
import com.gestionscolaire.universite.web.ProgrammeDtos.SyllabusDto;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

/** Programmes détaillés à imprimer : un seul EC, ou tous ceux d'une maquette (EF-MAQ-09). */
final class DocumentSyllabus {

    private static final PDType1Font NORMAL = PDType1Font.HELVETICA;
    private static final PDType1Font GRAS = PDType1Font.HELVETICA_BOLD;

    private DocumentSyllabus() {
    }

    static PlanningService.Document fiche(String universite, SyllabusDto s) {
        return document("programme-" + s.code() + ".pdf", s.code(), page -> {
            page.texte(universite, GRAS, 13);
            page.texte("PROGRAMME DÉTAILLÉ", GRAS, 16);
            page.texte(s.formation() + ", semestre " + s.semestre(), NORMAL, 11);
            page.espace(8);
            ecrire(page, s);
        });
    }

    static PlanningService.Document livret(String universite, String formation, String code, String promotion, List<SyllabusDto> programmes) {
        return document("programmes-" + code + ".pdf", "Programmes " + code, page -> {
            page.texte(universite, GRAS, 13);
            page.texte("PROGRAMMES DÉTAILLÉS", GRAS, 16);
            page.texte(formation + ", promotion " + promotion, NORMAL, 11);
            int semestre = 0;
            for (SyllabusDto s : programmes) {
                if (s.semestre() != semestre) {
                    semestre = s.semestre();
                    page.espace(14);
                    page.reserver(120);
                    page.texte("Semestre " + semestre, GRAS, 14);
                }
                page.espace(12);
                page.reserver(90);
                ecrire(page, s);
            }
        });
    }

    private static void ecrire(PagePdf page, SyllabusDto s) throws IOException {
        page.texte(s.code() + " : " + s.intitule(), GRAS, 12);
        page.texte("UE " + s.ue() + ", " + s.credits() + " crédits. Coefficient " + s.coefficient().stripTrailingZeros().toPlainString() + ".", NORMAL, 10);
        page.texte("Heures : CM " + s.heuresCm() + ", TD " + s.heuresTd() + ", TP " + s.heuresTp() + ", travail personnel " + s.heuresTpe() + ".", NORMAL, 10);
        page.texte("Notes : contrôle continu " + s.poidsControleContinu() + " %, examen " + s.poidsExamen() + " %.", NORMAL, 10);
        if (s.modifieLe() == null) {
            page.texte("Programme pas encore rédigé.", NORMAL, 10);
        }
        partie(page, "Objectifs", s.objectifs());
        partie(page, "Plan du cours", s.plan());
        partie(page, "Évaluation", s.evaluation());
        partie(page, "Bibliographie", s.bibliographie());
    }

    private static void partie(PagePdf page, String titre, String contenu) throws IOException {
        if (contenu == null) {
            return;
        }
        page.espace(4);
        page.reserver(34);
        page.texte(titre, GRAS, 11);
        for (String ligne : contenu.lines().toList()) {
            if (ligne.isBlank()) {
                page.espace(5);
            } else {
                page.paragraphe(ligne.strip(), 10);
            }
        }
    }

    @FunctionalInterface
    private interface Contenu {
        void ecrire(PagePdf page) throws IOException;
    }

    private static PlanningService.Document document(String nom, String pied, Contenu contenu) {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            try (PagePdf page = new PagePdf(document, PDRectangle.A4, pied)) {
                contenu.ecrire(page);
            }
            document.save(sortie);
            return new PlanningService.Document(nom, sortie.toByteArray());
        } catch (IOException e) {
            throw new UncheckedIOException("Erreur lors de la génération de " + nom, e);
        }
    }
}
