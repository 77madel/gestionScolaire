package com.gestionscolaire.pdf;

import com.gestionscolaire.dto.SituationPaiementDto;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.PaiementScolarite;
import com.gestionscolaire.model.enums.StatutPaiement;
import com.gestionscolaire.model.enums.TypePaiement;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Génère le reçu PDF d'un paiement de scolarité (numéro de reçu, élève, montant, date) - cf. signalement "pas de reçu imprimable". */
public final class RecuPaiementPdfGenerator {

    private static final float MARGE = 40f;
    private static final float LARGEUR_PAGE = PDRectangle.A4.getWidth();
    private static final float HAUTEUR_PAGE = PDRectangle.A4.getHeight();
    private static final DateTimeFormatter DATE_FR = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final NumberFormat MONTANT_FR = NumberFormat.getNumberInstance(Locale.FRANCE);

    private RecuPaiementPdfGenerator() {
    }

    public static byte[] generer(PaiementScolarite paiement, Etablissement etablissement) {
        return generer(paiement, etablissement, null);
    }

    /**
     * Même reçu, complété de la situation de l'élève (montant dû, déjà payé, reste à payer) quand
     * elle est fournie - cf. demande "mettre sur le reçu ce qui reste à payer".
     */
    public static byte[] generer(PaiementScolarite paiement, Etablissement etablissement, SituationPaiementDto situation) {
        Eleve eleve = paiement.getEleve();
        String nomEtablissement = etablissement != null && etablissement.getNom() != null
                ? etablissement.getNom() : "ÉTABLISSEMENT SCOLAIRE";

        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);

            try (PDPageContentStream cs = new PDPageContentStream(document, page)) {
                float y = HAUTEUR_PAGE - MARGE;

                texte(cs, nomEtablissement, MARGE, y, PDType1Font.HELVETICA_BOLD, 14);
                if (etablissement != null && etablissement.getAdresse() != null && !etablissement.getAdresse().isBlank()) {
                    y -= 16;
                    texte(cs, etablissement.getAdresse(), MARGE, y, PDType1Font.HELVETICA, 9);
                }
                y -= 30;

                texteCentre(cs, "REÇU DE PAIEMENT", LARGEUR_PAGE / 2, y, PDType1Font.HELVETICA_BOLD, 16);
                y -= 20;
                texteCentre(cs, "N° " + (paiement.getNumeroRecu() != null ? paiement.getNumeroRecu() : "-"),
                        LARGEUR_PAGE / 2, y, PDType1Font.HELVETICA_BOLD, 11);
                if (paiement.estAnnule()) {
                    y -= 22;
                    texteCentre(cs, "ANNULÉ LE " + paiement.getAnnuleLe().format(DATE_FR), LARGEUR_PAGE / 2, y, PDType1Font.HELVETICA_BOLD, 14);
                    y -= 14;
                    texteCentre(cs, "Ce reçu n'a plus de valeur.", LARGEUR_PAGE / 2, y, PDType1Font.HELVETICA_OBLIQUE, 9);
                }
                y -= 35;

                cs.setLineWidth(0.7f);
                cs.moveTo(MARGE, y);
                cs.lineTo(LARGEUR_PAGE - MARGE, y);
                cs.stroke();
                y -= 25;

                y = ligne(cs, y, "Élève", eleve != null ? eleve.getPrenom() + " " + eleve.getNom() : "-");
                y = ligne(cs, y, "Matricule", eleve != null ? eleve.getMatricule() : "-");
                y = ligne(cs, y, "Année scolaire",
                        paiement.getAnneeScolaire() != null ? paiement.getAnneeScolaire().getLibelle() : "-");
                y = ligne(cs, y, "Type de paiement", libelleType(paiement.getType()));
                y = ligne(cs, y, "Date de paiement",
                        paiement.getDatePaiement() != null ? paiement.getDatePaiement().format(DATE_FR) : "-");
                y = ligne(cs, y, "Statut", paiement.estAnnule() ? "Annulé" : libelleStatut(paiement.getStatut()));
                if (paiement.getEncaissePar() != null) {
                    y = ligne(cs, y, "Encaissé par", paiement.getEncaissePar().getPrenom() + " " + paiement.getEncaissePar().getNom());
                }
                y -= 15;

                cs.moveTo(MARGE, y);
                cs.lineTo(LARGEUR_PAGE - MARGE, y);
                cs.stroke();
                y -= 30;

                texte(cs, "Montant payé", MARGE, y, PDType1Font.HELVETICA_BOLD, 12);
                texte(cs, montant(paiement.getMontant()) + " FCFA", LARGEUR_PAGE - MARGE - 120, y,
                        PDType1Font.HELVETICA_BOLD, 14);

                if (situation != null) {
                    y -= 40;
                    texte(cs, "Situation de paiement au " + LocalDate.now().format(DATE_FR), MARGE, y, PDType1Font.HELVETICA_BOLD, 11);
                    y -= 22;
                    if (situation.grilleTarifaireAbsente()) {
                        texte(cs, "Aucun tarif n'est configuré pour cet élève : le reste à payer ne peut pas être calculé.",
                                MARGE, y, PDType1Font.HELVETICA_OBLIQUE, 9);
                    } else {
                        y = ligne(cs, y, "Frais d'inscription", "payé " + montant(situation.montantPayeInscription()) + " / "
                                + montant(situation.montantDuInscription()) + " FCFA, reste "
                                + montant(reste(situation.montantDuInscription(), situation.montantPayeInscription())) + " FCFA");
                        y = ligne(cs, y, "Scolarité annuelle", "payé " + montant(situation.montantPayeScolarite()) + " / "
                                + montant(situation.montantDuScolarite()) + " FCFA, reste "
                                + montant(reste(situation.montantDuScolarite(), situation.montantPayeScolarite())) + " FCFA");
                        y -= 8;
                        boolean solde = situation.resteAPayer().signum() == 0;
                        texte(cs, "Reste à payer", MARGE, y, PDType1Font.HELVETICA_BOLD, 12);
                        texte(cs, solde ? "Soldé" : montant(situation.resteAPayer()) + " FCFA", LARGEUR_PAGE - MARGE - 120, y,
                                PDType1Font.HELVETICA_BOLD, 14);
                    }
                }

                texte(cs, "Reçu généré le " + LocalDate.now().format(DATE_FR), MARGE, MARGE,
                        PDType1Font.HELVETICA_OBLIQUE, 8);
            }

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            document.save(baos);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Erreur lors de la génération du reçu de paiement", e);
        }
    }

    /**
     * Montant au format français avec une espace ordinaire comme séparateur de milliers : depuis
     * Java 13 le format FRANCE utilise l'espace fine insécable (U+202F), absente de la police
     * Helvetica du PDF, ce qui faisait échouer le téléchargement de tout reçu à partir de 1 000 FCFA.
     */
    private static String montant(BigDecimal valeur) {
        if (valeur == null) return "0";
        return MONTANT_FR.format(valeur).replace('\u202F', ' ').replace('\u00A0', ' ');
    }

    private static BigDecimal reste(BigDecimal du, BigDecimal paye) {
        BigDecimal d = du != null ? du : BigDecimal.ZERO;
        BigDecimal p = paye != null ? paye : BigDecimal.ZERO;
        return d.subtract(p).max(BigDecimal.ZERO);
    }

    /** Remplace tout caractère que la police ne sait pas dessiner (ex. dans un nom saisi), au lieu de faire échouer le reçu. */
    private static String imprimable(String contenu, PDType1Font police) {
        StringBuilder sb = new StringBuilder(contenu.length());
        contenu.codePoints().forEach(cp -> {
            String c = new String(Character.toChars(cp));
            if (Character.isSpaceChar(cp)) {
                sb.append(' ');
                return;
            }
            try {
                police.encode(c);
                sb.append(c);
            } catch (IOException | IllegalArgumentException e) {
                sb.append('?');
            }
        });
        return sb.toString();
    }

    private static float ligne(PDPageContentStream cs, float y, String label, String valeur) throws IOException {
        texte(cs, label, MARGE, y, PDType1Font.HELVETICA_BOLD, 10);
        texte(cs, valeur != null ? valeur : "-", MARGE + 160, y, PDType1Font.HELVETICA, 10);
        return y - 20;
    }

    private static String libelleType(TypePaiement type) {
        if (type == null) return "-";
        return switch (type) {
            case FRAIS_INSCRIPTION -> "Frais d'inscription";
            case TRANCHE_SCOLARITE -> "Tranche de scolarité";
        };
    }

    private static String libelleStatut(StatutPaiement statut) {
        if (statut == null) return "-";
        return switch (statut) {
            case PAYE -> "Payé";
            case IMPAYE -> "Impayé";
            case PARTIEL -> "Partiel";
        };
    }

    private static void texte(PDPageContentStream cs, String contenu, float x, float y, PDType1Font police, float taille) throws IOException {
        cs.beginText();
        cs.setFont(police, taille);
        cs.newLineAtOffset(x, y);
        cs.showText(contenu != null ? imprimable(contenu, police) : "");
        cs.endText();
    }

    private static void texteCentre(PDPageContentStream cs, String contenu, float centreX, float y, PDType1Font police, float taille) throws IOException {
        float largeurTexte = police.getStringWidth(imprimable(contenu, police)) / 1000 * taille;
        texte(cs, contenu, centreX - largeurTexte / 2, y, police, taille);
    }
}
