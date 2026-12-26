package com.gestionscolaire.universite.service;

import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.pdf.QrCodeGenerator;
import com.gestionscolaire.universite.model.ModeVersement;
import com.gestionscolaire.universite.model.StatutRemise;
import com.gestionscolaire.universite.model.TypeRemise;
import com.gestionscolaire.universite.web.FinanceDtos.CaisseDetailDto;
import com.gestionscolaire.universite.web.FinanceDtos.CaisseDto;
import com.gestionscolaire.universite.web.FinanceDtos.EcheanceDto;
import com.gestionscolaire.universite.web.FinanceDtos.LigneCaisseDto;
import com.gestionscolaire.universite.web.FinanceDtos.OperationDto;
import com.gestionscolaire.universite.web.FinanceDtos.RemiseDto;
import com.gestionscolaire.universite.web.FinanceDtos.TotalModeDto;
import com.gestionscolaire.universite.web.ScolariteDto.InscriptionDto;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.List;

/** Reçu, relevé de compte et état de caisse en PDF. */
final class DocumentFinance {

    private static final PDType1Font GRAS = PDType1Font.HELVETICA_BOLD;
    private static final PDType1Font NORMAL = PDType1Font.HELVETICA;
    private static final float[] DEUX = {160, 363};

    private DocumentFinance() {
    }

    private interface Contenu {
        void ecrire(PDDocument document, PagePdf page) throws IOException;
    }

    private static PlanningService.Document document(String nom, String pied, Contenu contenu) {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            try (PagePdf page = new PagePdf(document, PDRectangle.A4, pied)) {
                contenu.ecrire(document, page);
            }
            document.save(sortie);
            return new PlanningService.Document(nom, sortie.toByteArray());
        } catch (IOException e) {
            throw new UncheckedIOException("Erreur lors de la génération du document", e);
        }
    }

    static PlanningService.Document recu(Etablissement etablissement, InscriptionDto i, OperationDto o, boolean duplicata, String code, String adresse) {
        return document("recu-" + o.numero() + ".pdf", "Reçu " + o.numero(), (document, page) -> {
            PDImageXObject qr = PDImageXObject.createFromByteArray(document, QrCodeGenerator.genererPng(adresse, 240, 1), "qr");
            page.image(qr, PDRectangle.A4.getWidth() - PagePdf.MARGE - 80, -70, 80);
            entete(page, etablissement, "REÇU DE VERSEMENT" + (o.annulation() != null ? " : ANNULÉ" : duplicata ? " : DUPLICATA" : ""));
            page.texte("Code de vérification : " + code, NORMAL, 9);
            page.espace(20);
            if (o.annulation() != null) {
                page.texte("Ce reçu ne vaut plus paiement. Motif de l'annulation : " + o.annulation(), GRAS, 11);
                page.espace(8);
            }
            ligne(page, "Reçu n°", o.numero());
            ligne(page, "Date du paiement", o.dateOperation().format(ControlePlanning.DATE));
            etudiant(page, i);
            ligne(page, "Montant versé", VueFinance.montant(o.montant()));
            ligne(page, "Moyen de paiement", mode(o.mode()) + (o.reference() == null ? "" : ", référence " + o.reference()));
            ligne(page, "Reçu par", o.par() == null ? "" : o.par());
            page.espace(12);
            page.texte("Situation au " + LocalDate.now().format(ControlePlanning.DATE), GRAS, 11);
            page.espace(4);
            solde(page, i);
            page.espace(24);
            page.texte("Signature et cachet :", NORMAL, 10);
            page.espace(50);
            page.texte("Pour vérifier ce reçu, scannez le QR code.", NORMAL, 8.5f);
        });
    }

    /** Détail du calcul, échéancier et opérations : tient lieu de facture. */
    static PlanningService.Document releve(Etablissement etablissement, InscriptionDto i) {
        return document("compte-" + i.matricule() + ".pdf", "Relevé de compte " + i.matricule(), (document, page) -> {
            entete(page, etablissement, "RELEVÉ DE COMPTE");
            page.texte("Au " + LocalDate.now().format(ControlePlanning.DATE) + ".", NORMAL, 10);
            page.espace(12);
            etudiant(page, i);
            page.espace(10);
            page.texte("Calcul des frais", GRAS, 12);
            page.espace(4);
            for (RemiseDto r : i.remises()) {
                if (r.statut() == StatutRemise.VALIDEE) {
                    ligne(page, remise(r.type()) + (r.pourcentage() == null ? "" : " " + r.pourcentage() + " %"), "- " + VueFinance.montant(r.montant()) + (r.organisme() == null ? "" : ", " + r.organisme()));
                }
            }
            solde(page, i);
            page.espace(10);
            page.texte("Échéancier", GRAS, 12);
            page.espace(6);
            float[] largeurs = {130, 131, 131, 131};
            page.rangee(largeurs, GRAS, 10, true, List.of("À régler avant le", "Montant", "Déjà réglé", "État"));
            for (EcheanceDto e : i.echeances()) {
                page.reserver(PagePdf.LIGNE);
                page.rangee(largeurs, NORMAL, 10, false, List.of(e.date().format(ControlePlanning.DATE), VueFinance.montant(e.montant()), VueFinance.montant(e.regle()),
                        e.regle() == e.montant() ? "Réglée" : e.enRetard() ? "En retard" : "À venir"));
            }
            page.espace(16);
            page.texte("Opérations", GRAS, 12);
            page.espace(6);
            float[] colonnes = {70, 90, 215, 148};
            page.rangee(colonnes, GRAS, 10, true, List.of("Date", "Numéro", "Opération", "Montant"));
            for (OperationDto o : i.versements()) {
                page.reserver(PagePdf.LIGNE);
                page.rangee(colonnes, NORMAL, 10, false, List.of(o.dateOperation().format(ControlePlanning.DATE), o.numero(), operation(o), VueFinance.montant(o.type().getSigne() * o.montant())));
            }
        });
    }

    static PlanningService.Document caisse(Etablissement etablissement, CaisseDetailDto detail) {
        CaisseDto c = detail.caisse();
        String jour = c.jour().format(ControlePlanning.DATE);
        return document("caisse-" + c.jour() + ".pdf", "Caisse du " + jour, (document, page) -> {
            entete(page, etablissement, "ÉTAT DE CAISSE DU " + jour);
            page.texte("Caissier : " + (c.caissier() == null ? "compte supprimé" : c.caissier()) + ". " + (c.fermeeLe() == null ? "Caisse encore ouverte." : "Fermée le " + c.fermeeLe().format(ControlePlanning.DATE)
                    + " à " + c.fermeeLe().format(ControlePlanning.HEURE) + (c.fermeePar() == null ? "." : " par " + c.fermeePar() + ".")), NORMAL, 10);
            page.espace(12);
            for (TotalModeDto t : c.totaux()) {
                ligne(page, mode(t.mode()), VueFinance.montant(t.montant()) + " (" + t.nombre() + (t.nombre() > 1 ? " opérations)" : " opération)"));
            }
            ligne(page, "Fond à l'ouverture", VueFinance.montant(c.fond()));
            ligne(page, "Espèces attendues", VueFinance.montant(c.attendu()));
            if (c.compte() != null) {
                ligne(page, "Espèces comptées", VueFinance.montant(c.compte()));
                ligne(page, "Écart", VueFinance.montant(c.ecart()) + (c.explication() == null ? "" : ". " + c.explication()));
            }
            page.espace(12);
            float[] colonnes = {40, 80, 165, 138, 100};
            page.rangee(colonnes, GRAS, 9, true, List.of("Heure", "Numéro", "Étudiant", "Moyen", "Montant"));
            for (LigneCaisseDto l : detail.lignes()) {
                page.reserver(PagePdf.LIGNE);
                page.rangee(colonnes, NORMAL, 9, false, List.of(l.heure().format(ControlePlanning.HEURE), l.numero(), l.etudiant(), mode(l.mode()) + (l.reference() == null ? "" : ", " + l.reference()),
                        VueFinance.montant(l.montant())));
            }
            page.reserver(60);
            page.espace(30);
            page.colonnes(new float[]{261, 262}, NORMAL, 10, List.of("Signature du caissier :", "Signature du responsable :"));
        });
    }

    private static void entete(PagePdf page, Etablissement etablissement, String titre) throws IOException {
        page.texte(etablissement.getNom(), GRAS, 13);
        if (etablissement.getAdresse() != null) {
            page.texte(etablissement.getAdresse(), NORMAL, 9);
        }
        page.espace(6);
        page.texte(titre, GRAS, 16);
    }

    private static void etudiant(PagePdf page, InscriptionDto i) throws IOException {
        ligne(page, "Étudiant(e)", i.nom() + " " + i.prenom() + ", matricule " + i.matricule());
        ligne(page, "Formation", i.formationIntitule() + ", année " + i.niveau());
        ligne(page, "Année académique", i.annee());
    }

    private static void solde(PagePdf page, InscriptionDto i) throws IOException {
        ligne(page, "Frais de l'année", VueFinance.montant(i.compte().frais()));
        if (i.compte().remises() > 0) {
            ligne(page, "Bourses et remises", "- " + VueFinance.montant(i.compte().remises()));
        }
        ligne(page, "Total versé", VueFinance.montant(i.compte().verse()));
        ligne(page, i.compte().avance() > 0 ? "Avance" : "Reste à payer", VueFinance.montant(i.compte().avance() > 0 ? i.compte().avance() : i.compte().reste()));
    }

    private static void ligne(PagePdf page, String nom, String valeur) throws IOException {
        page.colonnes(DEUX, NORMAL, 11, List.of(nom, valeur));
    }

    private static String operation(OperationDto o) {
        return switch (o.type()) {
            case VERSEMENT -> mode(o.mode()) + (o.reference() == null ? "" : ", " + o.reference());
            case ANNULATION -> "Annulation : " + o.motif();
            case AVANCE_UTILISEE -> "Avance reportée sur une autre inscription";
            case AVANCE_RECUE -> "Avance d'une autre inscription";
        };
    }

    private static String mode(ModeVersement mode) {
        return switch (mode) {
            case ESPECES -> "Espèces";
            case MOBILE_MONEY -> "Mobile money";
            case VIREMENT -> "Virement";
            case CHEQUE -> "Chèque";
            case AVANCE -> "Avance";
        };
    }

    private static String remise(TypeRemise type) {
        return switch (type) {
            case BOURSE -> "Bourse";
            case EXONERATION -> "Exonération";
            case REMISE -> "Remise";
            case PRISE_EN_CHARGE -> "Prise en charge";
        };
    }
}
