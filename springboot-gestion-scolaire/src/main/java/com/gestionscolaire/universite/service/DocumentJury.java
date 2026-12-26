package com.gestionscolaire.universite.service;

import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.pdf.QrCodeGenerator;
import com.gestionscolaire.universite.web.EvaluationDtos.ResultatDto;
import com.gestionscolaire.universite.web.EvaluationDtos.ResultatEcDto;
import com.gestionscolaire.universite.web.EvaluationDtos.ResultatUeDto;
import com.gestionscolaire.universite.web.JuryDtos.EntetePvDto;
import com.gestionscolaire.universite.web.JuryDtos.LignePvDto;
import com.gestionscolaire.universite.web.JuryDtos.PointsDto;
import com.gestionscolaire.universite.web.JuryDtos.PvDto;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Procès-verbal de délibération et relevés de notes, en PDF. */
final class DocumentJury {

    private static final PDType1Font NORMAL = PDType1Font.HELVETICA;
    private static final PDType1Font GRAS = PDType1Font.HELVETICA_BOLD;
    private static final PDRectangle PAYSAGE = new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth());
    private static final float MARGE = 36;
    private static final float LIGNE = 17;

    private DocumentJury() {
    }

    /** Un relevé : adresse est celle que porte le QR code. */
    record Feuille(String numero, String code, String adresse, LocalDateTime emisLe, Eleve etudiant, String formation, String annee, int niveau, List<ReleveService.Semestre> semestres) {
    }

    /** Écrit de haut en bas, et change de page quand la place manque. */
    private static final class Page implements AutoCloseable {

        private final PDDocument document;
        private final PDRectangle format;
        private final String pied;
        private PDPageContentStream flux;
        private float y;
        private int numero;

        Page(PDDocument document, PDRectangle format, String pied) throws IOException {
            this.document = document;
            this.format = format;
            this.pied = pied;
            suivante();
        }

        float largeur() {
            return format.getWidth() - 2 * MARGE;
        }

        void suivante() throws IOException {
            if (flux != null) {
                flux.close();
            }
            PDPage page = new PDPage(format);
            document.addPage(page);
            flux = new PDPageContentStream(document, page);
            y = format.getHeight() - 45;
            EcriturePdf.ecrire(flux, pied + ", page " + ++numero, MARGE, 22, NORMAL, 8, largeur());
        }

        boolean reserver(float hauteur) throws IOException {
            if (y - hauteur >= 40) {
                return false;
            }
            suivante();
            return true;
        }

        void texte(String texte, PDType1Font police, float taille) throws IOException {
            reserver(taille + 5);
            EcriturePdf.ecrire(flux, texte, MARGE, y, police, taille, largeur());
            y -= taille + 5;
        }

        /** Coupe un long texte entre les mots. */
        void paragraphe(String texte, float taille) throws IOException {
            StringBuilder ligne = new StringBuilder();
            for (String mot : texte.split("\\s+")) {
                if (!ligne.isEmpty() && (ligne.length() + mot.length()) * taille * 0.5f > largeur()) {
                    texte(ligne.toString(), NORMAL, taille);
                    ligne.setLength(0);
                }
                ligne.append(ligne.isEmpty() ? "" : " ").append(mot);
            }
            texte(ligne.toString(), NORMAL, taille);
        }

        void rangee(float[] largeurs, PDType1Font police, float taille, boolean fond, List<String> valeurs) throws IOException {
            float x = MARGE;
            for (int i = 0; i < largeurs.length; i++) {
                if (fond) {
                    flux.setNonStrokingColor(0.94f, 0.95f, 0.97f);
                    flux.addRect(x, y - 5, largeurs[i], LIGNE);
                    flux.fill();
                    flux.setNonStrokingColor(0f, 0f, 0f);
                }
                flux.setStrokingColor(0.7f, 0.72f, 0.76f);
                flux.addRect(x, y - 5, largeurs[i], LIGNE);
                flux.stroke();
                EcriturePdf.ecrire(flux, valeurs.get(i), x + 3, y, police, taille, largeurs[i] - 6);
                x += largeurs[i];
            }
            y -= LIGNE;
        }

        void espace(float hauteur) {
            y -= hauteur;
        }

        @Override
        public void close() throws IOException {
            flux.close();
        }
    }

    // --- Procès-verbal (EF-JUR-08) ---

    static PlanningService.Document pv(PvDto dto) {
        EntetePvDto e = dto.entete();
        return document("proces-verbal-" + dto.pv().numero() + ".pdf", document -> {
            try (Page page = new Page(document, PAYSAGE, dto.pv().numero())) {
                page.texte(e.universite(), GRAS, 13);
                page.texte("PROCÈS-VERBAL DE DÉLIBÉRATION " + dto.pv().numero(), GRAS, 14);
                page.texte(e.formation() + ", semestre " + e.semestre() + ", " + session(e.session()) + ", année " + e.annee(), NORMAL, 11);
                if (!dto.pv().enVigueur()) {
                    page.texte("Ce procès-verbal n'est plus en vigueur : la délibération a été rouverte.", GRAS, 11);
                }
                if (dto.pv().motif() != null) {
                    page.paragraphe("Remplace le procès-verbal précédent : " + dto.pv().motif(), 10);
                }
                page.paragraphe("Président : " + e.president() + ". Membres : " + String.join(", ", e.membres()) + ".", 10);
                for (String regle : e.regles()) {
                    page.paragraphe(regle, 8);
                }
                page.espace(8);

                List<String> ues = dto.lignes().stream().flatMap(l -> l.resultat().ues().stream()).map(ResultatUeDto::code).distinct().sorted().toList();
                float[] largeurs = new float[ues.size() + 5];
                float ue = Math.min(64, (page.largeur() - 75 - 150 - 55 - 50 - 105) / Math.max(1, ues.size()));
                largeurs[0] = 75;
                largeurs[1] = 150;
                for (int i = 0; i < ues.size(); i++) {
                    largeurs[2 + i] = ue;
                }
                largeurs[ues.size() + 2] = 55;
                largeurs[ues.size() + 3] = 50;
                largeurs[ues.size() + 4] = 105;
                List<String> titres = Stream.of(List.of("Matricule", "Nom et prénom"), ues, List.of("Moyenne", "Crédits", "Décision")).flatMap(List::stream).toList();
                page.rangee(largeurs, GRAS, 8, true, titres);
                for (LignePvDto l : dto.lignes()) {
                    if (page.reserver(LIGNE)) {
                        page.rangee(largeurs, GRAS, 8, true, titres);
                    }
                    List<String> valeurs = new ArrayList<>(List.of(l.matricule(), l.nom() + " " + l.prenom()));
                    ues.forEach(code -> valeurs.add(l.resultat().ues().stream().filter(u -> u.code().equals(code)).findFirst().map(DocumentJury::cellule).orElse("")));
                    valeurs.addAll(List.of(nombre(l.resultat().moyenne()), l.resultat().creditsAcquis() + "/" + l.resultat().credits(), l.decision().getLibelle()));
                    page.rangee(largeurs, NORMAL, 8.5f, false, valeurs);
                }
                page.texte("V : UE validée. C : UE validée par compensation.", NORMAL, 8);

                List<String> motives = dto.lignes().stream().flatMap(l -> Stream.concat(
                        l.points().stream().map(p -> nom(l) + " : +" + nombre(p.points()) + " en " + p.ue() + ". " + p.motif()),
                        l.motif() == null ? Stream.<String>empty() : Stream.of(nom(l) + " : " + l.decision().getLibelle() + ", au lieu de « " + l.proposee().getLibelle() + " ». " + l.motif()))).toList();
                if (!motives.isEmpty()) {
                    page.espace(8);
                    page.texte("Points de jury et décisions motivées", GRAS, 11);
                    for (String m : motives) {
                        page.paragraphe(m, 9);
                    }
                }
                page.espace(10);
                page.texte(dto.lignes().stream().collect(Collectors.groupingBy(LignePvDto::decision, TreeMap::new, Collectors.counting())).entrySet().stream()
                        .map(d -> d.getKey().getLibelle() + " : " + d.getValue()).collect(Collectors.joining(". ")) + ". Total : " + dto.lignes().size() + ".", GRAS, 10);
                page.reserver(80);
                page.texte("Signé par " + dto.pv().signePar() + " le " + date(dto.pv().signeLe()) + " à " + dto.pv().signeLe().format(ControlePlanning.HEURE) + ".", NORMAL, 10);
                page.texte("Signatures du président et des membres :", NORMAL, 10);
            }
        });
    }

    private static String cellule(ResultatUeDto ue) {
        return nombre(ue.moyenne()) + ("VALIDEE".equals(ue.etat()) ? " V" : "COMPENSEE".equals(ue.etat()) ? " C" : "");
    }

    private static String nom(LignePvDto l) {
        return l.nom() + " " + l.prenom() + " (" + l.matricule() + ")";
    }

    // --- Relevé de notes (EF-DIP-01, 03, 04) ---

    static PlanningService.Document releves(Etablissement etablissement, List<Feuille> feuilles, String nom) {
        return document(nom, document -> {
            for (Feuille f : feuilles) {
                try (Page page = new Page(document, PDRectangle.A4, f.numero())) {
                    PDImageXObject qr = PDImageXObject.createFromByteArray(document, QrCodeGenerator.genererPng(f.adresse(), 240, 1), "qr");
                    page.flux.drawImage(qr, PDRectangle.A4.getWidth() - MARGE - 72, page.y - 62, 72, 72);
                    page.texte(etablissement.getNom(), GRAS, 13);
                    page.texte("RELEVÉ DE NOTES", GRAS, 16);
                    page.texte("N° " + f.numero() + ". Code de vérification : " + f.code(), NORMAL, 9);
                    page.espace(12);
                    page.texte(f.etudiant().getNom() + " " + f.etudiant().getPrenom(), GRAS, 12);
                    page.texte("Matricule " + f.etudiant().getMatricule() + (f.etudiant().getDateNaissance() == null ? "" : ". Date de naissance : " + f.etudiant().getDateNaissance().format(ControlePlanning.DATE)
                            + (f.etudiant().getLieuNaissance() == null ? "" : ", " + f.etudiant().getLieuNaissance())), NORMAL, 10);
                    page.texte(f.formation() + ", année d'études " + f.niveau() + ". Année académique " + f.annee(), NORMAL, 10);
                    for (ReleveService.Semestre s : f.semestres()) {
                        semestre(page, s);
                    }
                    if (f.semestres().size() > 1) {
                        page.espace(6);
                        page.texte("Crédits de l'année : " + f.semestres().stream().mapToInt(s -> s.ligne().resultat().creditsAcquis()).sum() + " sur "
                                + f.semestres().stream().mapToInt(s -> s.ligne().resultat().credits()).sum() + ".", GRAS, 11);
                    }
                    page.reserver(90);
                    page.espace(14);
                    page.texte("Édité le " + date(f.emisLe()) + ". Pour vérifier ce relevé, scannez le QR code : la page ne montre aucune note.", NORMAL, 8.5f);
                    page.texte("Signature et cachet :", NORMAL, 10);
                }
            }
        });
    }

    private static void semestre(Page page, ReleveService.Semestre s) throws IOException {
        ResultatDto r = s.ligne().resultat();
        float[] largeurs = {70, 243, 45, 60, 105};
        page.espace(10);
        page.reserver(4 * LIGNE);
        page.texte("Semestre " + s.jury().getSemestre() + ", " + session(s.jury().getSession()), GRAS, 11);
        page.espace(4);
        page.rangee(largeurs, GRAS, 9, true, List.of("Code", "Matière", "Crédits", "Note sur 20", "Résultat"));
        for (ResultatUeDto ue : r.ues()) {
            page.reserver(2 * LIGNE);
            page.rangee(largeurs, GRAS, 9, false, List.of(ue.code(), ue.intitule(), String.valueOf(ue.credits()), nombre(ue.moyenne()), switch (ue.etat()) {
                case "VALIDEE" -> "Validée";
                case "COMPENSEE" -> "Compensée";
                default -> "Non validée";
            }));
            for (ResultatEcDto ec : ue.ecs()) {
                page.reserver(LIGNE);
                page.rangee(largeurs, NORMAL, 9, false, List.of("  " + ec.code(), "  " + ec.intitule() + ", coefficient " + ec.coefficient().stripTrailingZeros().toPlainString(), "", nombre(ec.moyenne()), ""));
            }
        }
        if (!s.ligne().points().isEmpty()) {
            page.texte("Points de jury compris : " + s.ligne().points().stream().map((PointsDto p) -> "+" + nombre(p.points()) + " en " + p.ue()).collect(Collectors.joining(", ")) + ".", NORMAL, 8.5f);
        }
        page.espace(3);
        page.texte("Moyenne : " + nombre(r.moyenne()) + ". Crédits : " + r.creditsAcquis() + " sur " + r.credits() + ". Décision du jury : " + s.ligne().decision().getLibelle() + ".", GRAS, 10);
        page.texte("Procès-verbal " + s.pv().getNumero() + " du " + date(s.pv().getSigneLe()) + ".", NORMAL, 8.5f);
    }

    // --- Outils ---

    @FunctionalInterface
    private interface Contenu {
        void ecrire(PDDocument document) throws IOException;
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

    private static String session(int session) {
        return session == 1 ? "première session" : "session de rattrapage";
    }

    private static String date(LocalDateTime moment) {
        return moment.format(ControlePlanning.DATE);
    }

    private static String nombre(BigDecimal n) {
        return n == null ? "-" : n.toPlainString().replace('.', ',');
    }
}
