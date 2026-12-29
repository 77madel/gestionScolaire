package com.gestionscolaire.universite.service;

import com.gestionscolaire.pdf.PagePdf;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.universite.web.StageDtos.MembreDto;
import com.gestionscolaire.universite.web.StageDtos.MemoireDto;
import com.gestionscolaire.universite.web.StageDtos.SoutenanceDto;
import com.gestionscolaire.universite.web.StageDtos.StageDto;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

import java.time.LocalDate;
import java.util.List;

/** Convention de stage et procès-verbal de soutenance en PDF. */
final class DocumentStage {

    private static final PDType1Font GRAS = PDType1Font.HELVETICA_BOLD;
    private static final PDType1Font NORMAL = PDType1Font.HELVETICA;

    private DocumentStage() {
    }

    static PlanningService.Document convention(Etablissement etablissement, StageDto s, String texte) {
        return DocumentFinance.document("convention-" + s.numero() + ".pdf", "Convention " + s.numero(), (document, page) -> {
            DocumentFinance.entete(page, etablissement, "CONVENTION DE STAGE" + (s.annuleLe() == null ? "" : " : ANNULÉE"));
            page.texte("N° " + s.numero(), NORMAL, 10);
            page.espace(14);
            for (String paragraphe : texte.strip().split("\\R")) {
                if (paragraphe.isBlank()) {
                    page.espace(4);
                } else {
                    page.paragraphe(paragraphe.trim(), 11);
                    page.espace(6);
                }
            }
            page.reserver(110);
            page.espace(16);
            page.texte("Fait en trois exemplaires.", NORMAL, 10);
            page.espace(12);
            float[] tiers = {174, 174, 175};
            page.colonnes(tiers, GRAS, 10, List.of("L'étudiant(e)", "L'entreprise", "L'université"));
            page.colonnes(tiers, NORMAL, 9, List.of(signature(s.signeEtudiant()), signature(s.signeEntreprise()), signature(s.signeUniversite())));
        });
    }

    private static String signature(LocalDate date) {
        return date == null ? "Date et signature :" : "Signé le " + date.format(ControlePlanning.DATE);
    }

    static PlanningService.Document procesVerbal(Etablissement etablissement, MemoireDto m) {
        SoutenanceDto s = m.soutenance();
        return DocumentFinance.document("pv-soutenance-" + s.numero() + ".pdf", "Procès-verbal " + s.numero(), (document, page) -> {
            DocumentFinance.entete(page, etablissement, "PROCÈS-VERBAL DE SOUTENANCE");
            page.texte("N° " + s.numero(), NORMAL, 10);
            page.espace(14);
            DocumentFinance.ligne(page, "Étudiant(e)", m.etudiant() + ", matricule " + m.matricule());
            DocumentFinance.ligne(page, "Formation", m.formation());
            DocumentFinance.ligne(page, "Année académique", m.annee());
            DocumentFinance.ligne(page, "Directeur", m.directeur());
            DocumentFinance.ligne(page, "Date", s.debut().format(ControlePlanning.DATE) + ", de " + s.debut().format(ControlePlanning.HEURE) + " à " + s.fin().format(ControlePlanning.HEURE));
            DocumentFinance.ligne(page, "Salle", s.salle());
            page.espace(10);
            page.texte(m.genre().getLibelle(), GRAS, 12);
            page.espace(2);
            page.paragraphe(m.theme(), 11);
            page.espace(12);
            page.texte("Décision du jury", GRAS, 12);
            page.espace(4);
            DocumentFinance.ligne(page, "Note", s.note().stripTrailingZeros().toPlainString().replace('.', ',') + " / 20");
            DocumentFinance.ligne(page, "Mention", s.mention() == null ? "Sans mention" : s.mention());
            if (s.observations() != null) {
                page.espace(6);
                page.texte("Observations", GRAS, 11);
                for (String ligne : s.observations().split("\\R")) {
                    page.paragraphe(ligne, 11);
                }
            }
            page.espace(16);
            page.texte("Signatures du jury", GRAS, 12);
            page.espace(6);
            float[] largeurs = {110, 213, 200};
            page.rangee(largeurs, GRAS, 10, true, List.of("Fonction", "Nom", "Signature"));
            for (MembreDto membre : s.jury()) {
                page.reserver(PagePdf.LIGNE + 14);
                page.espace(14);
                page.rangee(largeurs, NORMAL, 10, false, List.of(membre.fonction().getLibelle(), membre.nom(), ""));
            }
        });
    }
}
