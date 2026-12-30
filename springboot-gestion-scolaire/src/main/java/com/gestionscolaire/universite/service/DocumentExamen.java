package com.gestionscolaire.universite.service;

import com.gestionscolaire.pdf.EcriturePdf;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.universite.model.OrganisationExamen;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Convocations, feuilles d'émargement et étiquettes d'un examen (EF-EVA-03). */
final class DocumentExamen {

    private static final float LARGEUR = PDRectangle.A4.getWidth();
    private static final float HAUTEUR = PDRectangle.A4.getHeight();
    private static final float MARGE = 40;
    private static final float PLACE = LARGEUR - 2 * MARGE;
    private static final float LIGNE = 24;
    /** Place, matricule, nom, copie rendue, signature. */
    private static final float[] EMARGEMENT = {MARGE, 80, 185, 385, 440, LARGEUR - MARGE};
    /** Date, heure, épreuve, salle, place. */
    private static final float[] CONVOCATION = {MARGE, 110, 195, 400, 505, LARGEUR - MARGE};
    private static final int ETIQUETTES_PAR_COLONNE = 10;
    private static final float ETIQUETTE = 74;

    private DocumentExamen() {
    }

    record Personne(String matricule, String nom, String prenom) {

        String nomComplet() {
            return nom + " " + prenom;
        }
    }

    record Place(int numero, String copie, Personne personne) {
    }

    record Salle(UUID id, String nom, List<String> surveillants, List<Place> places) {
    }

    record Passage(String epreuve, LocalDateTime debut, LocalDateTime fin, String salle, int place) {
    }

    record Convocation(Personne personne, List<Passage> passages) {
    }

    @FunctionalInterface
    private interface Contenu {
        void ecrire(PDDocument document) throws IOException;
    }

    /** Le numéro de copie n'y figure pas : cette feuille passe entre les mains des surveillants, qui corrigent parfois. */
    static PlanningService.Document emargement(Etablissement etablissement, String titre, OrganisationExamen o, List<Salle> salles) {
        return document("emargement-" + o.getDebut().toLocalDate() + ".pdf", document -> {
            for (Salle salle : salles) {
                int rang = 0;
                for (int page = 1; rang < salle.places().size(); page++) {
                    try (PDPageContentStream flux = page(document)) {
                        EcriturePdf.ecrire(flux, etablissement.getNom(), MARGE, HAUTEUR - 45, PDType1Font.HELVETICA_BOLD, 13, PLACE - 110);
                        EcriturePdf.ecrire(flux, salle.nom() + ", page " + page, LARGEUR - MARGE - 100, HAUTEUR - 45, PDType1Font.HELVETICA, 9, 100);
                        EcriturePdf.ecrire(flux, "Émargement : " + titre, MARGE, HAUTEUR - 66, PDType1Font.HELVETICA_BOLD, 12, PLACE);
                        EcriturePdf.ecrire(flux, "Le " + o.getDebut().format(ControlePlanning.DATE) + ", de " + heures(o.getDebut(), o.getFin()) + ". " + salle.nom() + ". "
                                + (salle.surveillants().size() > 1 ? "Surveillants : " : "Surveillant : ") + String.join(", ", salle.surveillants()) + ".",
                                MARGE, HAUTEUR - 83, PDType1Font.HELVETICA, 10, PLACE);
                        float y = rangee(flux, EMARGEMENT, HAUTEUR - 112, PDType1Font.HELVETICA_BOLD, "Place", "Matricule", "Nom et prénom", "Copie", "Signature");
                        for (; rang < salle.places().size() && y > 90; rang++) {
                            Place p = salle.places().get(rang);
                            y = rangee(flux, EMARGEMENT, y, PDType1Font.HELVETICA, String.valueOf(p.numero()), p.personne().matricule(), p.personne().nomComplet(), "", "");
                        }
                        if (rang == salle.places().size()) {
                            EcriturePdf.ecrire(flux, "Inscrits : " + salle.places().size() + "    Présents : ........    Copies rendues : ........    Signature des surveillants :",
                                    MARGE, 55, PDType1Font.HELVETICA, 10, PLACE);
                        }
                    }
                }
            }
        });
    }

    /**
     * Copies anonymes : à gauche le talon à détacher, avec le nom, à droite le numéro à coller sur la copie. Sinon, une étiquette de table par étudiant.
     */
    static PlanningService.Document etiquettes(String titre, OrganisationExamen o, List<Salle> salles) {
        String date = o.getDebut().format(ControlePlanning.DATE);
        return document("etiquettes-" + o.getDebut().toLocalDate() + ".pdf", document -> {
            for (Salle salle : salles) {
                int parPage = o.isAnonyme() ? ETIQUETTES_PAR_COLONNE : 2 * ETIQUETTES_PAR_COLONNE;
                for (int premier = 0; premier < salle.places().size(); premier += parPage) {
                    try (PDPageContentStream flux = page(document)) {
                        EcriturePdf.ecrire(flux, titre + ", " + date + ", " + salle.nom(), MARGE, HAUTEUR - 32, PDType1Font.HELVETICA_BOLD, 10, PLACE);
                        for (int i = 0; i < parPage && premier + i < salle.places().size(); i++) {
                            Place p = salle.places().get(premier + i);
                            int rang = o.isAnonyme() ? i : i / 2;
                            etiquette(flux, o.isAnonyme() ? 0 : i % 2, rang, p.personne().nomComplet(), p.personne().matricule(),
                                    salle.nom() + ", place " + p.numero() + (o.isAnonyme() ? ", copie " + p.copie() : ""));
                            if (o.isAnonyme()) {
                                etiquette(flux, 1, rang, "Copie " + p.copie(), titre, date);
                            }
                        }
                    }
                }
            }
        });
    }

    static PlanningService.Document convocations(Etablissement etablissement, List<Convocation> convocations, String nom) {
        return document(nom, document -> {
            for (Convocation c : convocations) {
                try (PDPageContentStream flux = page(document)) {
                    EcriturePdf.ecrire(flux, etablissement.getNom(), MARGE, HAUTEUR - 55, PDType1Font.HELVETICA_BOLD, 14, PLACE);
                    EcriturePdf.ecrire(flux, "CONVOCATION AUX EXAMENS", MARGE, HAUTEUR - 100, PDType1Font.HELVETICA_BOLD, 16, PLACE);
                    EcriturePdf.ecrire(flux, c.personne().nomComplet(), MARGE, HAUTEUR - 135, PDType1Font.HELVETICA_BOLD, 12, PLACE);
                    EcriturePdf.ecrire(flux, "Matricule " + c.personne().matricule(), MARGE, HAUTEUR - 151, PDType1Font.HELVETICA, 11, PLACE);
                    float y = rangee(flux, CONVOCATION, HAUTEUR - 190, PDType1Font.HELVETICA_BOLD, "Date", "Heure", "Épreuve", "Salle", "Place");
                    for (Passage p : c.passages()) {
                        y = rangee(flux, CONVOCATION, y, PDType1Font.HELVETICA, p.debut().format(ControlePlanning.DATE), heures(p.debut(), p.fin()), p.epreuve(), p.salle(),
                                String.valueOf(p.place()));
                    }
                    EcriturePdf.ecrire(flux, "Présentez-vous 15 minutes avant l'épreuve, avec votre carte d'étudiant et cette convocation.", MARGE, y - 20, PDType1Font.HELVETICA, 11, PLACE);
                }
            }
        });
    }

    private static PlanningService.Document document(String nom, Contenu contenu) {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            contenu.ecrire(document);
            document.save(sortie);
            return new PlanningService.Document(nom, sortie.toByteArray());
        } catch (IOException e) {
            throw new UncheckedIOException("Erreur lors de la génération de " + nom, e);
        }
    }

    private static PDPageContentStream page(PDDocument document) throws IOException {
        PDPage page = new PDPage(PDRectangle.A4);
        document.addPage(page);
        return new PDPageContentStream(document, page);
    }

    private static String heures(LocalDateTime debut, LocalDateTime fin) {
        return debut.format(ControlePlanning.HEURE) + " à " + fin.format(ControlePlanning.HEURE);
    }

    private static void etiquette(PDPageContentStream flux, int colonne, int rang, String titre, String deuxieme, String troisieme) throws IOException {
        float largeur = PLACE / 2;
        float x = MARGE + colonne * largeur;
        float y = HAUTEUR - 45 - (rang + 1) * ETIQUETTE;
        flux.setStrokingColor(0.7f, 0.72f, 0.76f);
        flux.addRect(x, y, largeur, ETIQUETTE);
        flux.stroke();
        EcriturePdf.ecrire(flux, titre, x + 12, y + 48, PDType1Font.HELVETICA_BOLD, 14, largeur - 24);
        EcriturePdf.ecrire(flux, deuxieme, x + 12, y + 31, PDType1Font.HELVETICA, 10, largeur - 24);
        EcriturePdf.ecrire(flux, troisieme, x + 12, y + 16, PDType1Font.HELVETICA, 10, largeur - 24);
    }

    /** Écrit une ligne du tableau avec ses traits, et rend la hauteur de la suivante. */
    private static float rangee(PDPageContentStream flux, float[] colonnes, float y, PDType1Font police, String... valeurs) throws IOException {
        flux.setStrokingColor(0.7f, 0.72f, 0.76f);
        for (int i = 0; i < valeurs.length; i++) {
            flux.addRect(colonnes[i], y - 8, colonnes[i + 1] - colonnes[i], LIGNE);
        }
        flux.stroke();
        for (int i = 0; i < valeurs.length; i++) {
            EcriturePdf.ecrire(flux, valeurs[i], colonnes[i] + 4, y, police, 10, colonnes[i + 1] - colonnes[i] - 8);
        }
        return y - LIGNE;
    }
}
