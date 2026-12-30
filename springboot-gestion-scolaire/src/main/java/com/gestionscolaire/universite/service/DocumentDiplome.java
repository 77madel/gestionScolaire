package com.gestionscolaire.universite.service;

import com.gestionscolaire.pdf.EcriturePdf;
import com.gestionscolaire.pdf.PagePdf;
import com.gestionscolaire.pdf.QrCodeGenerator;
import com.gestionscolaire.pdf.TextePdf;
import com.gestionscolaire.universite.model.TypeDocument;
import com.gestionscolaire.universite.web.DiplomeDtos.ContenuDocument;
import com.gestionscolaire.universite.web.DiplomeDtos.ParcoursDto;
import com.gestionscolaire.universite.web.DiplomeDtos.SemestreDiplomeDto;
import com.gestionscolaire.universite.web.DiplomeDtos.SignataireDto;
import com.gestionscolaire.universite.web.DiplomeDtos.UeDiplomeDto;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Attestations, diplômes et suppléments en PDF, un document après l'autre. */
final class DocumentDiplome {

    private static final PDType1Font NORMAL = PDType1Font.TIMES_ROMAN;
    private static final PDType1Font GRAS = PDType1Font.TIMES_BOLD;
    private static final PDType1Font PETIT = PDType1Font.HELVETICA;
    private static final PDRectangle PAYSAGE = new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth());
    private static final float QR = 70;
    /** Hauteur gardée en bas de page pour les signatures et le QR code. */
    private static final float PIED = 165;
    private static final float MARGE = 60;

    private DocumentDiplome() {
    }

    /** adresse : celle du QR code. verification : page où saisir le numéro. */
    record Feuille(String numero, String code, String adresse, String verification, LocalDateTime emisLe, ContenuDocument contenu, TypeDocument type) {
    }

    /** maquettes et signatures : donnent le PDF d'une maquette et le PNG d'une signature importées. */
    static PlanningService.Document generer(List<Feuille> feuilles, File logo, Function<UUID, byte[]> maquettes, Function<UUID, byte[]> signatures, String nom) {
        try (PDDocument document = new PDDocument(); DessinMaquette dessin = new DessinMaquette(document, maquettes); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            PDImageXObject image = logo == null ? null : PDImageXObject.createFromFileByContent(logo, document);
            Map<UUID, PDImageXObject> connues = new HashMap<>();
            for (Feuille f : feuilles) {
                List<PDImageXObject> signees = signatures(document, f, signatures, connues);
                PDImageXObject qr = PDImageXObject.createFromByteArray(document, QrCodeGenerator.genererPng(f.adresse(), 300, 1), "qr");
                if (f.type() == TypeDocument.SUPPLEMENT) {
                    supplement(document, f, qr, signees);
                } else if (f.contenu().maquette() != null) {
                    dessin.page(f, qr, signees);
                } else {
                    page(document, f, qr, image, signees);
                }
            }
            document.save(sortie);
            return new PlanningService.Document(nom, sortie.toByteArray());
        } catch (IOException e) {
            throw new UncheckedIOException("Erreur lors de la génération de " + nom, e);
        }
    }

    /** Une image par signataire, ou null s'il signe à la main. */
    private static List<PDImageXObject> signatures(PDDocument document, Feuille f, Function<UUID, byte[]> signatures, Map<UUID, PDImageXObject> connues) throws IOException {
        List<PDImageXObject> images = new ArrayList<>();
        for (SignataireDto s : f.contenu().signataires()) {
            if (s.signatureId() != null && !connues.containsKey(s.signatureId())) {
                connues.put(s.signatureId(), PDImageXObject.createFromByteArray(document, signatures.apply(s.signatureId()), "signature"));
            }
            images.add(connues.get(s.signatureId()));
        }
        return images;
    }

    // --- Attestation et diplôme : une seule page ---

    private record Ligne(String texte, PDType1Font police, float taille, float avant) {
    }

    private static void page(PDDocument document, Feuille f, PDImageXObject qr, PDImageXObject logo, List<PDImageXObject> signatures) throws IOException {
        ContenuDocument c = f.contenu();
        PDRectangle format = c.paysage() ? PAYSAGE : PDRectangle.A4;
        PDPage page = new PDPage(format);
        document.addPage(page);
        float largeur = format.getWidth();
        try (PDPageContentStream flux = new PDPageContentStream(document, page)) {
            flux.setStrokingColor(0.15f, 0.25f, 0.45f);
            cadre(flux, format, 22, 2);
            cadre(flux, format, 28, 0.6f);
            float haut = format.getHeight() - 52;
            if (logo != null) {
                float echelle = Math.min(70f / logo.getWidth(), 70f / logo.getHeight());
                flux.drawImage(logo, 45, format.getHeight() - 45 - logo.getHeight() * echelle, logo.getWidth() * echelle, logo.getHeight() * echelle);
            }
            if (c.duplicataDe() != null) {
                centrer(flux, "DUPLICATA du document " + c.duplicataDe(), GRAS, 10, largeur - 160, 240, format.getHeight() - 46);
            }
            // Le texte est libre : il est réduit jusqu'à tenir entre l'en-tête et les signatures.
            float echelle = 1;
            List<Ligne> lignes = lignes(c, echelle, largeur - 2 * MARGE);
            while (hauteur(lignes) > haut - PIED && echelle > 0.4f) {
                echelle -= 0.05f;
                lignes = lignes(c, echelle, largeur - 2 * MARGE);
            }
            float y = haut - Math.max(0, (haut - PIED - hauteur(lignes)) / 3);
            for (Ligne l : lignes) {
                y -= l.avant() + l.taille();
                centrer(flux, l.texte(), l.police(), l.taille(), largeur / 2, largeur - 2 * MARGE, y);
            }
            pied(flux, f, qr, largeur, signatures);
        }
    }

    private static void cadre(PDPageContentStream flux, PDRectangle format, float marge, float epaisseur) throws IOException {
        flux.setLineWidth(epaisseur);
        flux.addRect(marge, marge, format.getWidth() - 2 * marge, format.getHeight() - 2 * marge);
        flux.stroke();
    }

    private static List<Ligne> lignes(ContenuDocument c, float echelle, float place) throws IOException {
        List<Ligne> lignes = new ArrayList<>();
        // L'en-tête laisse la place du logo à gauche.
        if (c.entete() != null) {
            for (String l : c.entete().lines().toList()) {
                couper(lignes, l, NORMAL, 10.5f * echelle, 3 * echelle, place - 110);
            }
        }
        couper(lignes, c.universite(), GRAS, 14 * echelle, 6 * echelle, place - 110);
        couper(lignes, c.titre(), GRAS, 25 * echelle, 24 * echelle, place);
        float avant = 20 * echelle;
        for (String l : c.corps()) {
            boolean grand = l.startsWith("# ");
            couper(lignes, grand ? l.substring(2) : l, grand ? GRAS : NORMAL, (grand ? 19 : 13) * echelle, avant, place);
            avant = 8 * echelle;
        }
        return lignes;
    }

    private static float hauteur(List<Ligne> lignes) {
        return (float) lignes.stream().mapToDouble(l -> l.avant() + l.taille()).sum();
    }

    private static void couper(List<Ligne> lignes, String texte, PDType1Font police, float taille, float avant, float place) throws IOException {
        StringBuilder ligne = new StringBuilder();
        float espace = avant;
        for (String mot : TextePdf.imprimable(texte).split(" ")) {
            String essai = ligne.isEmpty() ? mot : ligne + " " + mot;
            if (!ligne.isEmpty() && largeur(essai, police, taille) > place) {
                lignes.add(new Ligne(ligne.toString(), police, taille, espace));
                espace = 3;
                ligne = new StringBuilder(mot);
            } else {
                ligne = new StringBuilder(essai);
            }
        }
        lignes.add(new Ligne(ligne.toString(), police, taille, espace));
    }

    private static void pied(PDPageContentStream flux, Feuille f, PDImageXObject qr, float largeur, List<PDImageXObject> signatures) throws IOException {
        List<SignataireDto> signataires = f.contenu().signataires();
        float zone = (largeur - 2 * 45 - 190) / signataires.size();
        flux.drawImage(qr, 42, 62, QR, QR);
        EcriturePdf.ecrire(flux, "N° " + f.numero(), 45, 52, PETIT, 8.5f, 190);
        EcriturePdf.ecrire(flux, "Code : " + f.code(), 45, 42, PETIT, 7.5f, 190);
        EcriturePdf.ecrire(flux, "Vérifier : " + f.verification().replaceFirst("^https?://", ""), 45, 33, PETIT, 7f, largeur - 90);
        centrer(flux, "Fait le " + f.emisLe().format(ControlePlanning.DATE), NORMAL, 11, 235 + zone * signataires.size() / 2, zone * signataires.size(), PIED - 14);
        for (int i = 0; i < signataires.size(); i++) {
            float milieu = 235 + zone * i + zone / 2;
            centrer(flux, signataires.get(i).fonction(), NORMAL, 11, milieu, zone - 10, PIED - 30);
            EcriturePdf.dessiner(flux, signatures.get(i), milieu - zone / 2 + 10, 75, zone - 20, 54, true);
            centrer(flux, signataires.get(i).nom(), GRAS, 11, milieu, zone - 10, 62);
        }
    }

    private static void centrer(PDPageContentStream flux, String texte, PDType1Font police, float taille, float milieu, float place, float y) throws IOException {
        float l = Math.min(place, largeur(TextePdf.imprimable(texte), police, taille));
        EcriturePdf.ecrire(flux, texte, milieu - l / 2, y, police, taille, place + 0.5f);
    }

    private static float largeur(String texte, PDType1Font police, float taille) throws IOException {
        return police.getStringWidth(texte) / 1000 * taille;
    }

    // --- Supplément au diplôme (EF-DIP-08) ---

    private static void supplement(PDDocument document, Feuille f, PDImageXObject qr, List<PDImageXObject> signatures) throws IOException {
        ContenuDocument c = f.contenu();
        try (PagePdf page = new PagePdf(document, PDRectangle.A4, f.numero())) {
            page.image(qr, PDRectangle.A4.getWidth() - PagePdf.MARGE - QR, 12 - QR, QR);
            if (c.entete() != null) {
                for (String l : c.entete().lines().toList()) {
                    page.texte(l, PETIT, 9);
                }
            }
            page.texte(c.universite(), PDType1Font.HELVETICA_BOLD, 13);
            page.texte(c.titre(), PDType1Font.HELVETICA_BOLD, 16);
            page.texte("N° " + f.numero() + ". Code de vérification : " + f.code() + (c.duplicataDe() == null ? "" : ". DUPLICATA du document " + c.duplicataDe()), PETIT, 9);
            page.espace(24);
            for (String l : c.corps()) {
                page.paragraphe(l.startsWith("# ") ? l.substring(2) : l, 10);
            }
            titre(page, "Titulaire");
            page.texte(c.nom() + " " + c.prenom() + ", matricule " + c.matricule(), PETIT, 10);
            page.texte("Date et lieu de naissance : " + c.dateNaissance().format(ControlePlanning.DATE) + ", " + c.lieuNaissance(), PETIT, 10);
            titre(page, "Diplôme");
            page.texte(c.diplome() + ", " + c.formation(), PETIT, 10);
            page.texte("Année académique " + c.annee() + ". " + c.credits() + " crédits" + (c.mention() == null ? "." : ". Mention : " + c.mention() + "."), PETIT, 10);
            if (!c.parcours().isEmpty()) {
                titre(page, "Parcours");
                page.paragraphe(c.parcours().stream().map((ParcoursDto p) -> p.annee() + " : année d'études " + p.niveau()).collect(Collectors.joining(". ")) + ".", 10);
            }
            titre(page, "Crédits obtenus");
            float[] largeurs = {80, 353, 90};
            for (SemestreDiplomeDto s : c.semestres()) {
                page.reserver(3 * PagePdf.LIGNE);
                page.rangee(largeurs, PDType1Font.HELVETICA_BOLD, 9, true, List.of("Semestre " + s.semestre(), s.source() == null ? "" : s.source(), s.credits() + " crédits"));
                for (UeDiplomeDto ue : s.ues()) {
                    page.reserver(PagePdf.LIGNE);
                    page.rangee(largeurs, PETIT, 9, false, List.of(ue.code(), ue.intitule(), String.valueOf(ue.credits())));
                }
            }
            titre(page, "Compétences");
            for (String l : c.competences().lines().toList()) {
                page.paragraphe(l, 10);
            }
            page.reserver(120);
            page.espace(16);
            page.texte("Fait le " + f.emisLe().format(ControlePlanning.DATE) + ". Pour vérifier ce document : " + f.verification(), PETIT, 8.5f);
            float[] colonnes = new float[c.signataires().size()];
            Arrays.fill(colonnes, page.largeur() / colonnes.length);
            page.espace(6);
            page.colonnes(colonnes, PETIT, 10, c.signataires().stream().map(SignataireDto::fonction).toList());
            page.images(colonnes, 42, signatures);
            page.espace(12);
            page.colonnes(colonnes, PDType1Font.HELVETICA_BOLD, 10, c.signataires().stream().map(SignataireDto::nom).toList());
        }
    }

    private static void titre(PagePdf page, String titre) throws IOException {
        page.reserver(45);
        page.espace(8);
        page.texte(titre, PDType1Font.HELVETICA_BOLD, 11.5f);
    }
}
