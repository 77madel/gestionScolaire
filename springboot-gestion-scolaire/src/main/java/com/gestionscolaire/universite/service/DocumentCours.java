package com.gestionscolaire.universite.service;

import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.universite.model.DepotDevoir;
import com.gestionscolaire.universite.model.DevoirCours;
import com.gestionscolaire.universite.service.ReferentielNotes.Cours;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

import java.util.Locale;

/** Accusé de dépôt remis à l'étudiant (EF-CRS-05). */
final class DocumentCours {

    private DocumentCours() {
    }

    static PlanningService.Document accuse(Etablissement etablissement, Cours cours, Eleve eleve, DevoirCours devoir, DepotDevoir depot) {
        return DocumentFinance.document("accuse-" + depot.getNumero() + ".pdf", "Accusé " + depot.getNumero(), (document, page) -> {
            DocumentFinance.entete(page, etablissement, "ACCUSÉ DE DÉPÔT");
            page.texte("N° " + depot.getNumero(), PDType1Font.HELVETICA, 10);
            page.espace(14);
            DocumentFinance.ligne(page, "Étudiant(e)", eleve.getPrenom() + " " + eleve.getNom() + ", matricule " + eleve.getMatricule());
            DocumentFinance.ligne(page, "Cours", cours.code() + ", " + cours.ec().getIntitule());
            DocumentFinance.ligne(page, "Devoir", devoir.getTitre());
            DocumentFinance.ligne(page, "Date limite", devoir.getLimite().format(AnnonceCours.INSTANT));
            DocumentFinance.ligne(page, "Remis le", depot.getDeposeLe().format(AnnonceCours.INSTANT) + (depot.isEnRetard() ? ", en retard" : ""));
            DocumentFinance.ligne(page, "Fichier", depot.getNomFichier() + " (" + poids(depot.getPoids()) + ")");
            page.espace(10);
            page.texte("Empreinte du fichier (SHA-256)", PDType1Font.HELVETICA_BOLD, 10);
            page.texte(depot.getEmpreinte(), PDType1Font.COURIER, 9);
            page.espace(10);
            page.paragraphe("L'université garde ce fichier. Son empreinte change au moindre changement du fichier : elle prouve ce qui a été remis.", 10);
        });
    }

    static String poids(int octets) {
        return octets < 1_000_000 ? Math.max(1, Math.round(octets / 1000f)) + " Ko" : String.format(Locale.FRENCH, "%.1f Mo", octets / 1_000_000f);
    }
}
