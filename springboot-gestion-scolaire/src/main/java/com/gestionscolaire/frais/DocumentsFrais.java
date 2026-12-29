package com.gestionscolaire.frais;

import com.gestionscolaire.dto.FraisDtos.*;
import com.gestionscolaire.dto.SituationPaiementDto;
import com.gestionscolaire.dto.SituationPaiementDto.EcheanceSituationDto;
import com.gestionscolaire.dto.SituationPaiementDto.PosteDto;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.PaiementScolarite;
import com.gestionscolaire.pdf.PagePdf;
import com.gestionscolaire.pdf.QrCodeGenerator;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.List;

/** Reçu et état de caisse en PDF. */
final class DocumentsFrais {

    private static final PDType1Font GRAS = PDType1Font.HELVETICA_BOLD;
    private static final PDType1Font NORMAL = PDType1Font.HELVETICA;
    private static final float[] DEUX = {160, 363};

    private DocumentsFrais() {
    }

    private interface Contenu {
        void ecrire(PDDocument document, PagePdf page) throws IOException;
    }

    private static byte[] document(String pied, Contenu contenu) {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            try (PagePdf page = new PagePdf(document, PDRectangle.A4, pied)) {
                contenu.ecrire(document, page);
            }
            document.save(sortie);
            return sortie.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Erreur lors de la génération du document", e);
        }
    }

    static byte[] recu(Etablissement ecole, PaiementScolarite p, SituationPaiementDto situation, boolean duplicata, String adresse) {
        String numero = p.getNumeroRecu() == null ? "-" : p.getNumeroRecu();
        return document("Reçu " + numero, (document, page) -> {
            page.image(PDImageXObject.createFromByteArray(document, QrCodeGenerator.genererPng(adresse, 240, 1), "qr"), PDRectangle.A4.getWidth() - PagePdf.MARGE - 90, -80, 90);
            entete(page, ecole, "REÇU DE PAIEMENT" + (duplicata ? " : DUPLICATA" : ""));
            page.texte("N° " + numero, GRAS, 12);
            page.espace(14);
            if (p.estAnnule()) {
                page.texte("ANNULÉ LE " + p.getAnnuleLe().format(Francs.DATE) + " : ce reçu n'a plus de valeur. Motif : " + p.getAnnulationMotif(), GRAS, 11);
                page.espace(8);
            } else if (p.estRendu()) {
                page.texte("REMBOURSÉ LE " + p.getRemboursementLe().format(Francs.DATE) + " : ce reçu n'a plus de valeur.", GRAS, 11);
                page.espace(8);
            } else if (p.isInscriptionEnAttente()) {
                page.texte("Inscription en attente de validation", GRAS, 11);
                page.espace(8);
            }
            ligne(page, "Élève", PresentationFrais.nom(p.getEleve()) + ", matricule " + p.getEleve().getMatricule());
            if (situation.classe() != null) {
                ligne(page, "Classe", situation.classe());
            }
            ligne(page, "Année scolaire", p.getAnneeScolaire().getLibelle());
            ligne(page, "Payé le", p.getDatePaiement().format(Francs.DATE) + (p.getEnregistreLe() != null && p.getEnregistreLe().toLocalDate().equals(p.getDatePaiement())
                    ? " à " + p.getEnregistreLe().format(Francs.HEURE) : ""));
            if (p.getMode() != null) {
                ligne(page, "Moyen de paiement", p.getMode().libelle() + (p.getReference() == null ? "" : ", référence " + p.getReference()));
            }
            if (p.getPriseEnCharge() != null) {
                ligne(page, "Payé par", p.getPriseEnCharge().getOrganisme());
            }
            if (p.getEncaissePar() != null) {
                ligne(page, "Encaissé par", PresentationFrais.nom(p.getEncaissePar()));
            }
            page.espace(8);
            float[] frais = {363, 160};
            page.rangee(frais, GRAS, 10, true, List.of("Frais réglés", "Montant"));
            for (PartDto part : PresentationFrais.parts(p)) {
                page.rangee(frais, NORMAL, 10, false, List.of(part.type().libelle(), Francs.ecrire(part.montant())));
            }
            page.rangee(frais, GRAS, 11, true, List.of("Montant payé", Francs.ecrire(p.getMontant())));
            page.espace(16);
            situation(page, situation);
            page.espace(20);
            page.reserver(80);
            page.texte("Signature et cachet :", NORMAL, 10);
            page.espace(50);
            page.texte("Pour vérifier ce reçu, scannez le QR code.", NORMAL, 8.5f);
        });
    }

    private static void situation(PagePdf page, SituationPaiementDto s) throws IOException {
        page.texte("Situation au " + LocalDate.now().format(Francs.DATE), GRAS, 11);
        page.espace(4);
        if (s.grilleTarifaireAbsente()) {
            page.texte("Aucun tarif n'est réglé pour cette classe : le reste à payer n'est pas connu.", NORMAL, 10);
            return;
        }
        float[] largeurs = {163, 120, 120, 120};
        page.rangee(largeurs, GRAS, 10, true, List.of("Frais", "À payer", "Payé", "Reste"));
        for (PosteDto poste : s.postes()) {
            page.rangee(largeurs, NORMAL, 10, false, List.of(poste.type().libelle(), Francs.ecrire(poste.du()), Francs.ecrire(poste.paye()), Francs.ecrire(poste.reste())));
        }
        page.espace(4);
        page.texte(s.resteAPayer().signum() == 0 ? "Tout est payé pour cette année." : "Reste à payer : " + Francs.ecrire(s.resteAPayer()), GRAS, 12);
        EcheanceSituationDto prochaine = s.echeances().stream().filter(e -> !e.couverte()).findFirst().orElse(null);
        if (prochaine != null) {
            page.texte("Prochaine somme attendue : " + Francs.ecrire(prochaine.reste()) + " pour le " + prochaine.dateEcheance().format(Francs.DATE) + " (" + prochaine.libelle() + ").", NORMAL, 10);
        }
    }

    static byte[] caisse(Etablissement ecole, CaisseDetailDto detail) {
        CaisseDto c = detail.caisse();
        String jour = c.jour().format(Francs.DATE);
        return document("Caisse du " + jour, (document, page) -> {
            entete(page, ecole, "ÉTAT DE CAISSE DU " + jour);
            page.espace(8);
            ligne(page, "Caisse tenue par", c.caissier());
            ligne(page, "Espèces attendues", Francs.ecrire(c.attendu()));
            if (c.compte() == null) {
                ligne(page, "Espèces comptées", "pas encore comptées");
            } else {
                ligne(page, "Espèces comptées", Francs.ecrire(c.compte()) + ", le " + c.compteeLe().format(Francs.DATE) + " à " + c.compteeLe().format(Francs.HEURE));
                ligne(page, "Écart", Francs.ecrire(c.ecart()) + (c.justification() == null ? "" : ". " + c.justification()));
                ligne(page, "Contrôlée par", c.valideePar() == null ? "pas encore contrôlée" : c.valideePar() + ", le " + c.valideeLe().format(Francs.DATE) + " à " + c.valideeLe().format(Francs.HEURE));
            }
            page.espace(12);
            float[] colonnes = {110, 213, 100, 100};
            page.rangee(colonnes, GRAS, 9.5f, true, List.of("Reçu", "Élève", "Montant", "État"));
            for (RecuDto r : detail.recus()) {
                page.reserver(PagePdf.LIGNE);
                page.rangee(colonnes, NORMAL, 9.5f, false, List.of(r.numeroRecu(), r.eleve(), Francs.ecrire(r.montant()), r.annuleLe() != null ? "Annulé" : r.remboursementMotif() != null
                        && r.remboursement() == com.gestionscolaire.model.enums.Remboursement.RENDU ? "Remboursé" : ""));
            }
            page.reserver(60);
            page.espace(30);
            page.colonnes(new float[]{261, 262}, NORMAL, 10, List.of("Signature de qui a tenu la caisse :", "Signature de qui l'a contrôlée :"));
        });
    }

    private static void entete(PagePdf page, Etablissement ecole, String titre) throws IOException {
        page.texte(ecole.getNom(), GRAS, 14);
        if (ecole.getAdresse() != null && !ecole.getAdresse().isBlank()) {
            page.texte(ecole.getAdresse(), NORMAL, 9);
        }
        page.espace(10);
        page.texte(titre, GRAS, 15);
    }

    private static void ligne(PagePdf page, String titre, String valeur) throws IOException {
        page.colonnes(DEUX, NORMAL, 10.5f, List.of(titre, valeur));
    }
}
