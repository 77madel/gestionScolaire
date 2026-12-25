package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.pdf.TextePdf;
import com.gestionscolaire.universite.model.StatutSeance;
import com.gestionscolaire.universite.web.PlanningDtos.GroupeSeanceDto;
import com.gestionscolaire.universite.web.PlanningDtos.SeanceDto;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** Emploi du temps imprimable, et au format calendrier des agendas (RFC 5545). */
final class DocumentPlanning {

    private static final float LARGEUR = PDRectangle.A4.getHeight();
    private static final float HAUTEUR = PDRectangle.A4.getWidth();
    private static final float MARGE = 40;
    private static final float LIGNE = 20;
    /** Bord gauche des colonnes : horaire, cours, groupes, enseignant, salle, remarque. */
    private static final float[] COLONNES = {MARGE, 125, 345, 445, 590, 680, LARGEUR - MARGE};
    private static final String[] TITRES = {"Horaire", "Cours", "Groupes", "Enseignant", "Salle", "Remarque"};
    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRENCH);
    private static final DateTimeFormatter ICS = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss");

    private DocumentPlanning() {
    }

    static PlanningService.Document pdf(Etablissement etablissement, String titre, LocalDate du, LocalDate au, List<SeanceDto> seances) {
        exigerSeances(seances);
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            Page page = new Page(document);
            page.ecrire(etablissement.getNom(), MARGE, PDType1Font.HELVETICA_BOLD, 13, LARGEUR - 2 * MARGE);
            page.descendre(20);
            page.ecrire("Emploi du temps : " + titre, MARGE, PDType1Font.HELVETICA_BOLD, 12, LARGEUR - 2 * MARGE);
            page.descendre(16);
            page.ecrire("Du " + du.format(ControlePlanning.DATE) + " au " + au.format(ControlePlanning.DATE) + ", édité le "
                    + LocalDate.now().format(ControlePlanning.DATE), MARGE, PDType1Font.HELVETICA, 9, LARGEUR - 2 * MARGE);
            page.descendre(26);
            page.entete();
            LocalDate jour = null;
            for (SeanceDto s : seances) {
                if (!s.debut().toLocalDate().equals(jour)) {
                    jour = s.debut().toLocalDate();
                    page.jour(jour);
                }
                page.seance(s);
            }
            page.fermer();
            document.save(sortie);
            return new PlanningService.Document("emploi-du-temps-" + du + ".pdf", sortie.toByteArray());
        } catch (IOException e) {
            throw new UncheckedIOException("Erreur lors de la génération de l'emploi du temps", e);
        }
    }

    /** Heures sans fuseau : l'agenda les affiche telles quelles. */
    static PlanningService.Document calendrier(List<SeanceDto> seances) {
        exigerSeances(seances);
        StringBuilder ics = new StringBuilder();
        ligne(ics, "BEGIN:VCALENDAR");
        ligne(ics, "VERSION:2.0");
        ligne(ics, "PRODID:-//DoniSo//Emploi du temps//FR");
        ligne(ics, "METHOD:PUBLISH");
        String edition = LocalDateTime.ofInstant(Instant.now(), ZoneOffset.UTC).format(ICS) + "Z";
        for (SeanceDto s : seances) {
            ligne(ics, "BEGIN:VEVENT");
            ligne(ics, "UID:" + s.id() + "@doniso");
            ligne(ics, "DTSTAMP:" + edition);
            ligne(ics, "DTSTART:" + s.debut().format(ICS));
            ligne(ics, "DTEND:" + s.fin().format(ICS));
            ligne(ics, "SUMMARY:" + echapper(s.ecIntitule() + " (" + s.type() + ")"));
            ligne(ics, "LOCATION:" + echapper(s.salle()));
            ligne(ics, "DESCRIPTION:" + echapper("Groupes : " + groupes(s) + "\nEnseignant : " + s.enseignant()
                    + (remarque(s).isEmpty() ? "" : "\n" + remarque(s))));
            ligne(ics, "STATUS:" + (s.statut().occupe() ? "CONFIRMED" : "CANCELLED"));
            ligne(ics, "END:VEVENT");
        }
        ligne(ics, "END:VCALENDAR");
        return new PlanningService.Document("emploi-du-temps.ics", ics.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static void exigerSeances(List<SeanceDto> seances) {
        if (seances.isEmpty()) {
            throw new RegleGestionException("Aucune séance publiée pour cette période.");
        }
    }

    private static String groupes(SeanceDto s) {
        return ReferentielPlanning.nommer(s.type(), s.groupes().stream().map(GroupeSeanceDto::code).toList());
    }

    private static String remarque(SeanceDto s) {
        if (s.statut() == StatutSeance.REPORTEE) {
            return s.rattrapeeLe() == null ? "Reportée" : "Reportée au " + s.rattrapeeLe().format(ControlePlanning.DATE);
        }
        if (s.statut() == StatutSeance.ANNULEE) {
            return "Annulée";
        }
        return s.rattrape() == null ? "" : "Rattrapage du " + s.rattrape().format(ControlePlanning.DATE);
    }

    private static String echapper(String texte) {
        return texte.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\r", "").replace("\n", "\\n");
    }

    /** Une ligne dépasse rarement 75 octets ; au-delà, la norme demande de la couper. */
    private static void ligne(StringBuilder ics, String contenu) {
        int octets = 0;
        for (int i = 0; i < contenu.length(); ) {
            String caractere = Character.toString(contenu.codePointAt(i));
            int taille = caractere.getBytes(StandardCharsets.UTF_8).length;
            if (octets + taille > 75) {
                ics.append("\r\n ");
                octets = 1;
            }
            ics.append(caractere);
            octets += taille;
            i += caractere.length();
        }
        ics.append("\r\n");
    }

    /** Page en cours d'écriture ; une page pleine en ouvre une autre, avec l'en-tête du tableau. */
    private static final class Page {

        private final PDDocument document;
        private PDPageContentStream flux;
        private float y;

        Page(PDDocument document) throws IOException {
            this.document = document;
            ouvrir();
        }

        private void ouvrir() throws IOException {
            PDPage page = new PDPage(new PDRectangle(LARGEUR, HAUTEUR));
            document.addPage(page);
            flux = new PDPageContentStream(document, page);
            y = HAUTEUR - 45;
        }

        void fermer() throws IOException {
            flux.close();
        }

        void descendre(float hauteur) {
            y -= hauteur;
        }

        private void reserver(float hauteur) throws IOException {
            if (y - hauteur < MARGE) {
                fermer();
                ouvrir();
                entete();
            }
        }

        void entete() throws IOException {
            for (int i = 0; i < TITRES.length; i++) {
                ecrire(TITRES[i], COLONNES[i], PDType1Font.HELVETICA_BOLD, 9, COLONNES[i + 1] - COLONNES[i] - 6);
            }
            trait();
            descendre(LIGNE);
        }

        void jour(LocalDate jour) throws IOException {
            reserver(2 * LIGNE);
            String libelle = jour.format(JOUR);
            flux.setNonStrokingColor(0.93f, 0.95f, 0.98f);
            flux.addRect(MARGE, y - 6, LARGEUR - 2 * MARGE, LIGNE);
            flux.fill();
            flux.setNonStrokingColor(0f, 0f, 0f);
            ecrire(libelle.substring(0, 1).toUpperCase(Locale.FRENCH) + libelle.substring(1), MARGE + 4, PDType1Font.HELVETICA_BOLD, 10, LARGEUR - 2 * MARGE);
            descendre(LIGNE);
        }

        void seance(SeanceDto s) throws IOException {
            reserver(LIGNE);
            String[] valeurs = {s.debut().format(ControlePlanning.HEURE) + " - " + s.fin().format(ControlePlanning.HEURE),
                    s.ecIntitule(), groupes(s), s.enseignant(), s.salle(), remarque(s)};
            for (int i = 0; i < valeurs.length; i++) {
                ecrire(valeurs[i], COLONNES[i], PDType1Font.HELVETICA, 9, COLONNES[i + 1] - COLONNES[i] - 6);
            }
            trait();
            descendre(LIGNE);
        }

        private void trait() throws IOException {
            flux.setStrokingColor(0.82f, 0.84f, 0.88f);
            flux.moveTo(MARGE, y - 6);
            flux.lineTo(LARGEUR - MARGE, y - 6);
            flux.stroke();
        }

        /** Un texte trop long est réduit, puis coupé, pour rester dans sa colonne. */
        void ecrire(String contenu, float x, PDType1Font police, float taille, float place) throws IOException {
            String texte = TextePdf.imprimable(contenu);
            float corps = taille;
            while (corps > taille - 2 && largeur(police, texte, corps) > place) {
                corps -= 0.5f;
            }
            if (largeur(police, texte, corps) > place) {
                while (!texte.isEmpty() && largeur(police, texte + "...", corps) > place) {
                    texte = texte.substring(0, texte.length() - 1);
                }
                texte += "...";
            }
            flux.beginText();
            flux.setFont(police, corps);
            flux.newLineAtOffset(x, y);
            flux.showText(texte);
            flux.endText();
        }

        private static float largeur(PDType1Font police, String texte, float taille) throws IOException {
            return police.getStringWidth(texte) / 1000 * taille;
        }
    }
}
