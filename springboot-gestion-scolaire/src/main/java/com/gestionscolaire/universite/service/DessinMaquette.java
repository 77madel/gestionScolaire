package com.gestionscolaire.universite.service;

import com.gestionscolaire.pdf.EcriturePdf;
import com.gestionscolaire.pdf.TextePdf;
import com.gestionscolaire.universite.model.AlignementZone;
import com.gestionscolaire.universite.model.PoliceZone;
import com.gestionscolaire.universite.web.DiplomeDtos.ContenuDocument;
import com.gestionscolaire.universite.web.DiplomeDtos.SignataireDto;
import com.gestionscolaire.universite.web.DiplomeDtos.ZoneDto;
import org.apache.pdfbox.multipdf.LayerUtility;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.graphics.form.PDFormXObject;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

import java.awt.Color;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/** Écrit une attestation ou un diplôme sur la maquette importée. Chaque maquette n'est lue qu'une fois par lot. */
final class DessinMaquette implements AutoCloseable {

    /** Mots connus seulement à l'édition du document. */
    static final List<String> MOTS = List.of("numero", "code", "verification", "date_edition", "signataire", "fonction", "second_signataire", "seconde_fonction", "duplicata");
    /** Hauteur d'une ligne, en taille de police : la même qu'à l'écran. */
    private static final float INTERLIGNE = 1.25f;

    private record Fond(PDFormXObject dessin, PDRectangle format) {
    }

    private record Ligne(String texte, float taille) {
    }

    private final PDDocument document;
    private final Function<UUID, byte[]> fichiers;
    private final LayerUtility calques;
    private final Map<UUID, Fond> fonds = new HashMap<>();
    /** À garder ouverts jusqu'à l'enregistrement du lot. */
    private final List<PDDocument> sources = new ArrayList<>();

    DessinMaquette(PDDocument document, Function<UUID, byte[]> fichiers) {
        this.document = document;
        this.fichiers = fichiers;
        this.calques = new LayerUtility(document);
    }

    void page(DocumentDiplome.Feuille f, PDImageXObject qr, List<PDImageXObject> signatures) throws IOException {
        ContenuDocument c = f.contenu();
        Fond fond = fond(c.maquette().fondId());
        PDPage page = new PDPage(fond.format());
        document.addPage(page);
        Map<String, String> valeurs = valeurs(f);
        try (PDPageContentStream flux = new PDPageContentStream(document, page)) {
            if (c.maquette().imprimerFond()) {
                flux.drawForm(fond.dessin());
            }
            float haut = fond.format().getHeight();
            for (ZoneDto z : c.maquette().zones()) {
                if (z.qr()) {
                    float cote = points(z.largeur());
                    flux.drawImage(qr, points(z.x()), haut - points(z.y()) - cote, cote, cote);
                } else if (z.signature() > 0) {
                    float hauteur = points(z.largeur() * ZoneDto.HAUTEUR_SIGNATURE);
                    if (z.signature() <= signatures.size()) {
                        EcriturePdf.dessiner(flux, signatures.get(z.signature() - 1), points(z.x()), haut - points(z.y()) - hauteur, points(z.largeur()), hauteur, true);
                    }
                } else {
                    zone(flux, z, ModelesDiplome.remplir(z.texte(), valeurs), haut);
                }
            }
            // Un duplicata se reconnaît toujours, même si la maquette ne le prévoit pas.
            if (c.duplicataDe() != null && c.maquette().zones().stream().noneMatch(z -> z.avecTexte() && z.texte().contains("{duplicata}"))) {
                float marge = 15;
                zone(flux, new ZoneDto(false, 0, "", marge, 8, fond.format().getWidth() / FondsDocument.POINT - 2 * marge, 10, PoliceZone.TIMES, true, false, "#000000",
                        AlignementZone.CENTRE, true), List.of(valeurs.get("duplicata")), haut);
            }
        }
    }

    private Fond fond(UUID id) throws IOException {
        Fond connu = fonds.get(id);
        if (connu != null) {
            return connu;
        }
        PDDocument source = PDDocument.load(fichiers.apply(id));
        sources.add(source);
        Fond fond = new Fond(calques.importPageAsForm(source, 0), source.getPage(0).getMediaBox());
        fonds.put(id, fond);
        return fond;
    }

    private static Map<String, String> valeurs(DocumentDiplome.Feuille f) {
        ContenuDocument c = f.contenu();
        Map<String, String> valeurs = new HashMap<>(c.valeurs());
        List<SignataireDto> signataires = c.signataires();
        valeurs.put("numero", f.numero());
        valeurs.put("code", f.code());
        valeurs.put("verification", f.verification().replaceFirst("^https?://", ""));
        valeurs.put("date_edition", f.emisLe().format(ControlePlanning.DATE));
        valeurs.put("signataire", signataires.get(0).nom());
        valeurs.put("fonction", signataires.get(0).fonction());
        valeurs.put("second_signataire", signataires.size() < 2 ? null : signataires.get(1).nom());
        valeurs.put("seconde_fonction", signataires.size() < 2 ? null : signataires.get(1).fonction());
        valeurs.put("duplicata", c.duplicataDe() == null ? null : "DUPLICATA du document " + c.duplicataDe());
        return valeurs;
    }

    private static void zone(PDPageContentStream flux, ZoneDto z, List<String> textes, float haut) throws IOException {
        PDType1Font police = police(z);
        float place = points(z.largeur());
        float y = haut - points(z.y());
        flux.setNonStrokingColor(Color.decode(z.couleur()));
        for (String texte : textes) {
            for (Ligne l : couper(TextePdf.imprimable(texte), police, (float) z.taille(), place, z.uneLigne())) {
                float libre = place - largeur(l.texte(), police, l.taille());
                float x = points(z.x()) + switch (z.alignement()) {
                    case GAUCHE -> 0;
                    case CENTRE -> libre / 2;
                    case DROITE -> libre;
                };
                flux.beginText();
                flux.setFont(police, l.taille());
                flux.newLineAtOffset(x, y - (float) z.taille() * (z.police() == PoliceZone.COURIER ? 0.89f : 0.96f));
                flux.showText(l.texte());
                flux.endText();
                y -= (float) z.taille() * INTERLIGNE;
            }
        }
    }

    /** Coupe entre les mots, ou réduit pour tenir sur une ligne. Un nom n'est jamais tronqué. */
    private static List<Ligne> couper(String texte, PDType1Font police, float taille, float place, boolean uneLigne) throws IOException {
        List<Ligne> lignes = new ArrayList<>();
        String ligne = "";
        for (String mot : uneLigne ? new String[]{texte} : texte.split(" ")) {
            String essai = ligne.isEmpty() ? mot : ligne + " " + mot;
            if (!ligne.isEmpty() && largeur(essai, police, taille) > place) {
                lignes.add(ajuster(ligne, police, taille, place));
                ligne = mot;
            } else {
                ligne = essai;
            }
        }
        lignes.add(ajuster(ligne, police, taille, place));
        return lignes;
    }

    private static Ligne ajuster(String texte, PDType1Font police, float taille, float place) throws IOException {
        float largeur = largeur(texte, police, taille);
        return new Ligne(texte, largeur <= place ? taille : taille * place / largeur);
    }

    private static PDType1Font police(ZoneDto z) {
        return switch (z.police()) {
            case TIMES -> choisir(z, PDType1Font.TIMES_ROMAN, PDType1Font.TIMES_BOLD, PDType1Font.TIMES_ITALIC, PDType1Font.TIMES_BOLD_ITALIC);
            case HELVETICA -> choisir(z, PDType1Font.HELVETICA, PDType1Font.HELVETICA_BOLD, PDType1Font.HELVETICA_OBLIQUE, PDType1Font.HELVETICA_BOLD_OBLIQUE);
            case COURIER -> choisir(z, PDType1Font.COURIER, PDType1Font.COURIER_BOLD, PDType1Font.COURIER_OBLIQUE, PDType1Font.COURIER_BOLD_OBLIQUE);
        };
    }

    private static PDType1Font choisir(ZoneDto z, PDType1Font normal, PDType1Font gras, PDType1Font italique, PDType1Font grasItalique) {
        return z.gras() ? z.italique() ? grasItalique : gras : z.italique() ? italique : normal;
    }

    private static float largeur(String texte, PDType1Font police, float taille) throws IOException {
        return police.getStringWidth(texte) / 1000 * taille;
    }

    private static float points(double millimetres) {
        return (float) millimetres * FondsDocument.POINT;
    }

    @Override
    public void close() throws IOException {
        for (PDDocument source : sources) {
            source.close();
        }
    }
}
