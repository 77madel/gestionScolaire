package com.gestionscolaire.pdf;

import com.gestionscolaire.model.CarteEleve;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.regles.ModeleCarte;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.graphics.image.JPEGFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Génère le PDF de la carte scolaire en reproduisant fidèlement la carte telle
 * qu'affichée à l'écran (cf. carte-eleve-visual.scss) : bandeau d'en-tête avec
 * logo/nom établissement/année scolaire/badge, liseré bicolore, corps avec
 * photo/identité/QR code, pied de page matricule/signature, bandeau slogan.
 * Un verso est ajouté avec le logo en grand et les coordonnées de l'établissement.
 */
public final class CartePdfGenerator {

    private static final DateTimeFormatter DATE_FR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    // Même proportion que .carte-eleve { aspect-ratio: 1.45 / 1 } côté frontend.
    private static final float LARGEUR = 320f;
    private static final float HAUTEUR = LARGEUR / 1.45f;
    private static final float CQW = LARGEUR / 100f; // 1cqw = 1% de la largeur, comme dans le CSS (container-type: inline-size)

    /** Au-delà de cette taille (octets), la photo est réduite avant d'entrer dans le PDF. */
    private static final long PHOTO_LOURDE = 200 * 1024;

    private static final Color NAVY_DEFAUT = new Color(11, 37, 69);
    private static final Color GOLD_DEFAUT = new Color(201, 162, 39);
    private static final Color GRIS_PHOTO = new Color(217, 221, 229);

    // Hauteurs des bandes, de haut en bas (cf. .ce-entete/.ce-vague/.ce-corps/.ce-pied/.ce-slogan)
    private static final float HAUTEUR_ENTETE = 0.25f * HAUTEUR;
    private static final float HAUTEUR_VAGUE = 1.1f * CQW;
    private static final float HAUTEUR_PIED = 26f;
    private static final float HAUTEUR_SLOGAN = 9f;
    private static final float HAUTEUR_CORPS = HAUTEUR - HAUTEUR_ENTETE - HAUTEUR_VAGUE - HAUTEUR_PIED - HAUTEUR_SLOGAN;

    private CartePdfGenerator() {
    }

    public static byte[] generer(CarteEleve carte, Etablissement etablissement, String nomClasse, String libelleNiveau,
                                  String cheminPhotoAbsolu, String cheminLogoAbsolu) {
        return generer(carte, etablissement, nomClasse, libelleNiveau, cheminPhotoAbsolu, cheminLogoAbsolu,
                ModeleCarte.SCOLAIRE_FONDAMENTAL);
    }

    /** Carte selon le modèle du cycle (étape 6) : seule la qualité du porteur change (élève, lycéen, étudiant). */
    public static byte[] generer(CarteEleve carte, Etablissement etablissement, String nomClasse, String libelleNiveau,
                                  String cheminPhotoAbsolu, String cheminLogoAbsolu, ModeleCarte modele) {
        return genererLot(List.of(new Porteur(carte, nomClasse, libelleNiveau, cheminPhotoAbsolu)), etablissement, cheminLogoAbsolu, modele);
    }

    /** Ce qui change d'une carte à l'autre dans un même lot. */
    public record Porteur(CarteEleve carte, String nomClasse, String libelleNiveau, String cheminPhotoAbsolu) {
    }

    /** Un seul document pour plusieurs porteurs : le recto puis le verso de chacun, prêts pour l'imprimante à cartes. */
    public static byte[] genererLot(List<Porteur> porteurs, Etablissement etablissement, String cheminLogoAbsolu, ModeleCarte modele) {
        String nomEtablissement = etablissement != null && etablissement.getNom() != null
                ? etablissement.getNom() : "ÉTABLISSEMENT SCOLAIRE";

        Color couleurPrimaire = couleur(etablissement != null ? etablissement.getCarteCouleurPrimaire() : null, NAVY_DEFAUT);
        Color couleurSecondaire = couleur(etablissement != null ? etablissement.getCarteCouleurSecondaire() : null, GOLD_DEFAUT);
        String titre = etablissement != null && etablissement.getCarteTitre() != null && !etablissement.getCarteTitre().isBlank()
                ? etablissement.getCarteTitre() : "Carte officielle d'identité scolaire";
        String piedDePage = tronquer(etablissement != null && etablissement.getCartePiedDePage() != null && !etablissement.getCartePiedDePage().isBlank()
                ? etablissement.getCartePiedDePage() : "ASSIDUITÉ • RESPECT • DISCIPLINE • EXCELLENCE", 70);
        boolean afficherPhoto = etablissement == null || etablissement.isCarteAfficherPhoto();
        boolean afficherQrCode = etablissement == null || etablissement.isCarteAfficherQrCode();

        try (PDDocument document = new PDDocument()) {
            PDImageXObject logo = image(document, cheminLogoAbsolu);
            for (Porteur porteur : porteurs) {
                CarteEleve carte = porteur.carte();
                String libelleAnnee = (modele != null ? modele.libelleAnnee() : "Année scolaire") + " "
                        + (carte.getAnneeScolaire() != null ? carte.getAnneeScolaire().getLibelle() : "-");
                PDPage recto = new PDPage(new PDRectangle(LARGEUR, HAUTEUR));
                document.addPage(recto);
                try (PDPageContentStream cs = new PDPageContentStream(document, recto)) {
                    dessinerEntete(cs, nomEtablissement, titre, libelleAnnee, couleurPrimaire, couleurSecondaire, logo);
                    dessinerVague(cs, couleurPrimaire, couleurSecondaire);
                    dessinerCorps(document, cs, porteur, modele, couleurPrimaire, couleurSecondaire, afficherPhoto, afficherQrCode);
                    dessinerPied(cs, carte.getEleve(), couleurPrimaire, couleurSecondaire);
                    dessinerSlogan(cs, piedDePage, couleurPrimaire, couleurSecondaire);
                }

                PDPage verso = new PDPage(new PDRectangle(LARGEUR, HAUTEUR));
                document.addPage(verso);
                try (PDPageContentStream cs = new PDPageContentStream(document, verso)) {
                    dessinerVerso(cs, etablissement, nomEtablissement, couleurPrimaire, couleurSecondaire, piedDePage, logo);
                }
            }

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            document.save(baos);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Erreur lors de la génération du PDF de la carte", e);
        }
    }

    /** Image du disque, ou null si elle est absente ou illisible : la carte sort alors sans elle. */
    private static PDImageXObject image(PDDocument document, String cheminAbsolu) {
        if (cheminAbsolu == null || cheminAbsolu.isBlank() || !new File(cheminAbsolu).exists()) {
            return null;
        }
        try {
            return PDImageXObject.createFromFile(cheminAbsolu, document);
        } catch (IOException | IllegalArgumentException e) {
            return null;
        }
    }

    /** Photo du porteur. Une photo d'appareil est réduite à la taille utile, pour qu'un lot de cartes reste léger. */
    private static PDImageXObject photo(PDDocument document, String cheminAbsolu) {
        PDImageXObject photo = null;
        try {
            if (cheminAbsolu != null && new File(cheminAbsolu).length() > PHOTO_LOURDE) {
                BufferedImage source = ImageIO.read(new File(cheminAbsolu));
                if (source != null) {
                    double echelle = Math.min(1, 700.0 / Math.min(source.getWidth(), source.getHeight()));
                    BufferedImage reduite = new BufferedImage(Math.max(1, (int) (source.getWidth() * echelle)),
                            Math.max(1, (int) (source.getHeight() * echelle)), BufferedImage.TYPE_INT_RGB);
                    Graphics2D g = reduite.createGraphics();
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    g.drawImage(source, 0, 0, reduite.getWidth(), reduite.getHeight(), Color.WHITE, null);
                    g.dispose();
                    photo = JPEGFactory.createFromImage(document, reduite, 0.85f);
                }
            }
        } catch (IOException e) {
            // Réduction impossible : la photo est reprise telle quelle ci-dessous.
        }
        return photo != null ? photo : image(document, cheminAbsolu);
    }

    /** Parse une couleur hexadécimale (#RRGGBB) issue du paramétrage ; retombe sur la couleur par défaut si absente/invalide. */
    private static Color couleur(String hex, Color defaut) {
        if (hex == null || hex.isBlank()) return defaut;
        try {
            return Color.decode(hex);
        } catch (NumberFormatException e) {
            return defaut;
        }
    }

    // ---------- .ce-entete : logo, nom établissement, titre, année scolaire, badge ----------

    private static void dessinerEntete(PDPageContentStream cs, String nomEtablissement, String titre,
                                        String libelleAnnee, Color couleurPrimaire, Color couleurSecondaire,
                                        PDImageXObject logo) throws IOException {
        float yBas = HAUTEUR - HAUTEUR_ENTETE;
        remplir(cs, 0, yBas, LARGEUR, HAUTEUR_ENTETE, couleurPrimaire);

        float padH = 4f * CQW;
        float logoTaille = 11f * CQW;
        float xTexte = padH;

        if (logo != null) {
            cs.drawImage(logo, padH, yBas + (HAUTEUR_ENTETE - logoTaille) / 2, logoTaille, logoTaille);
            xTexte = padH + logoTaille + 3f * CQW;
        }

        texte(cs, PDType1Font.HELVETICA_BOLD, 13, Color.WHITE, xTexte, HAUTEUR - 15, tronquer(nomEtablissement, 24));
        texte(cs, PDType1Font.HELVETICA_OBLIQUE, 5.4f, couleurSecondaire, xTexte, HAUTEUR - 25, tronquer(titre, 42));
        texte(cs, PDType1Font.HELVETICA_BOLD, 7, couleurSecondaire, xTexte, HAUTEUR - 35, libelleAnnee);

        dessinerBadge(cs, "CARTE VALIDE", couleurSecondaire, yBas);
    }

    private static void dessinerBadge(PDPageContentStream cs, String libelle, Color couleurSecondaire, float yBasEntete) throws IOException {
        float taille = 6.7f;
        float largeurTexte = PDType1Font.HELVETICA_BOLD.getStringWidth(libelle) / 1000 * taille;
        float largeurBadge = largeurTexte + 10;
        float hauteurBadge = 15;
        float x = LARGEUR - 10 - largeurBadge;
        float y = yBasEntete + (HAUTEUR_ENTETE - hauteurBadge) / 2;

        cs.setStrokingColor(couleurSecondaire);
        cs.setLineWidth(1f);
        cs.addRect(x, y, largeurBadge, hauteurBadge);
        cs.stroke();
        texteCentre(cs, PDType1Font.HELVETICA_BOLD, taille, Color.WHITE, x + largeurBadge / 2, y + hauteurBadge / 2 - 2.4f, libelle);
    }

    // ---------- .ce-vague : liseré bicolore décoratif ----------

    private static void dessinerVague(PDPageContentStream cs, Color couleurPrimaire, Color couleurSecondaire) throws IOException {
        float y = HAUTEUR - HAUTEUR_ENTETE - HAUTEUR_VAGUE;
        float largeurPrimaire = 0.35f * LARGEUR;
        remplir(cs, 0, y, largeurPrimaire, HAUTEUR_VAGUE, couleurPrimaire);
        remplir(cs, largeurPrimaire, y, LARGEUR - largeurPrimaire, HAUTEUR_VAGUE, couleurSecondaire);
    }

    // ---------- .ce-corps : photo, identité (classe/niveau/naissance/validité), QR code ----------

    private static void dessinerCorps(PDDocument document, PDPageContentStream cs, Porteur porteur, ModeleCarte modele,
                                       Color couleurPrimaire, Color couleurSecondaire,
                                       boolean afficherPhoto, boolean afficherQrCode) throws IOException {
        CarteEleve carte = porteur.carte();
        Eleve eleve = carte.getEleve();
        String qualite = modele != null ? modele.qualite() : "ÉLÈVE";
        float corpsHaut = HAUTEUR - HAUTEUR_ENTETE - HAUTEUR_VAGUE;
        float corpsBas = HAUTEUR_SLOGAN + HAUTEUR_PIED;
        float padH = 4f * CQW;
        float gap = 3f * CQW;

        float xInfos = padH;

        if (afficherPhoto) {
            float largeurPhoto = 22f * CQW;
            float hauteurPhoto = 28f * CQW;
            float xPhoto = padH;
            float yPhoto = corpsBas + (HAUTEUR_CORPS - hauteurPhoto) / 2;
            dessinerPhoto(document, cs, eleve, porteur.cheminPhotoAbsolu(), couleurPrimaire, xPhoto, yPhoto, largeurPhoto, hauteurPhoto);
            xInfos = xPhoto + largeurPhoto + gap;
        }

        float largeurQr = afficherQrCode ? tailleQrCode(carte) : 0;
        float xQr = LARGEUR - padH - largeurQr;
        float largeurInfos = (afficherQrCode ? xQr - gap : LARGEUR - padH) - xInfos;

        dessinerIdentite(cs, eleve, qualite, porteur.nomClasse(), porteur.libelleNiveau(), carte, couleurPrimaire, couleurSecondaire, xInfos, largeurInfos, corpsHaut);

        if (afficherQrCode) {
            dessinerQrCode(document, cs, carte, couleurSecondaire, couleurPrimaire, xQr, largeurQr, corpsBas);
        }
    }

    private static void dessinerPhoto(PDDocument document, PDPageContentStream cs, Eleve eleve, String cheminPhotoAbsolu, Color couleurPrimaire,
                                       float x, float y, float largeur, float hauteur) throws IOException {
        cs.setNonStrokingColor(GRIS_PHOTO);
        cs.addRect(x, y, largeur, hauteur);
        cs.fill();
        cs.setStrokingColor(couleurPrimaire);
        cs.setLineWidth(1.5f);
        cs.addRect(x, y, largeur, hauteur);
        cs.stroke();

        PDImageXObject photo = photo(document, cheminPhotoAbsolu);
        if (photo != null) {
            // Comme à l'écran, la photo remplit le cadre sans être déformée : ce qui dépasse est coupé.
            float echelle = Math.max((largeur - 4) / photo.getWidth(), (hauteur - 4) / photo.getHeight());
            float l = photo.getWidth() * echelle;
            float h = photo.getHeight() * echelle;
            cs.saveGraphicsState();
            cs.addRect(x + 2, y + 2, largeur - 4, hauteur - 4);
            cs.clip();
            cs.drawImage(photo, x + (largeur - l) / 2, y + (hauteur - h) / 2, l, h);
            cs.restoreGraphicsState();
        } else {
            String initiales = (chaine(eleve.getPrenom()).isEmpty() ? "" : chaine(eleve.getPrenom()).substring(0, 1))
                    + (chaine(eleve.getNom()).isEmpty() ? "" : chaine(eleve.getNom()).substring(0, 1));
            texteCentre(cs, PDType1Font.HELVETICA_BOLD, 16, couleurPrimaire, x + largeur / 2, y + hauteur / 2 - 5, initiales.toUpperCase());
        }
    }

    private static String chaine(String valeur) {
        return valeur != null ? valeur : "";
    }

    private static void dessinerIdentite(PDPageContentStream cs, Eleve eleve, String qualite, String nomClasse, String libelleNiveau, CarteEleve carte,
                                          Color couleurPrimaire, Color couleurSecondaire, float x, float largeur, float corpsHaut) throws IOException {
        float y = corpsHaut - 7.68f - 11;
        // Un nom long est écrit plus petit, pour ne pas passer sous le QR code.
        String nom = (eleve.getPrenom() + " " + eleve.getNom()).toUpperCase();
        float tailleNom = Math.max(8, Math.min(15, 15 * largeur / largeurTexte(PDType1Font.HELVETICA_BOLD, 15, nom)));
        texte(cs, PDType1Font.HELVETICA_BOLD, tailleNom, couleurPrimaire, x, y, ajuster(PDType1Font.HELVETICA_BOLD, tailleNom, nom, largeur));

        y -= 11;
        String role = qualite + " — " + (nomClasse != null && !nomClasse.isBlank() ? nomClasse : "-");
        texte(cs, PDType1Font.HELVETICA_BOLD, 8.5f, couleurSecondaire, x, y, ajuster(PDType1Font.HELVETICA_BOLD, 8.5f, role, largeur));

        y -= 10;
        cs.setStrokingColor(new Color(185, 190, 201));
        cs.setLineWidth(0.8f);
        cs.moveTo(x, y);
        cs.lineTo(x + largeur, y);
        cs.stroke();

        y -= 12;
        y = ligneInfo(cs, x, y, "NIVEAU", ajuster(PDType1Font.HELVETICA, 8,
                libelleNiveau != null && !libelleNiveau.isBlank() ? libelleNiveau : "-", largeur), couleurPrimaire);
        y = ligneInfo(cs, x, y, eleve.isNaissanceApproximative() ? "NÉ(E) VERS" : "NÉ(E) LE", eleve.getDateNaissance() == null ? "-"
                : eleve.isNaissanceApproximative() ? String.valueOf(eleve.getDateNaissance().getYear()) : eleve.getDateNaissance().format(DATE_FR), couleurPrimaire);
        ligneInfo(cs, x, y, provisoire(carte) ? "CARTE PROVISOIRE JUSQU'AU" : "VALIDITÉ", carte.getDateValidite() != null ? carte.getDateValidite().format(DATE_FR) : "-", couleurPrimaire);
    }

    private static boolean provisoire(CarteEleve carte) {
        return carte.getDateValidite() != null && carte.getAnneeScolaire() != null && carte.getAnneeScolaire().getDateFin() != null
                && carte.getDateValidite().isBefore(carte.getAnneeScolaire().getDateFin());
    }

    private static float ligneInfo(PDPageContentStream cs, float x, float y, String label, String valeur, Color couleur) throws IOException {
        texte(cs, PDType1Font.HELVETICA_BOLD, 6.5f, couleur, x, y, label);
        texte(cs, PDType1Font.HELVETICA, 8, couleur, x, y - 9, valeur);
        return y - 20;
    }

    /** Un lien demande un QR code plus dense qu'un matricule : il est imprimé plus grand pour rester lisible par un téléphone. */
    private static float tailleQrCode(CarteEleve carte) {
        return (estLien(carte) ? 20f : 15f) * CQW;
    }

    private static boolean estLien(CarteEleve carte) {
        return carte.getQrCodeValeur().startsWith("http");
    }

    private static void dessinerQrCode(PDDocument document, PDPageContentStream cs, CarteEleve carte, Color couleurSecondaire,
                                        Color couleurPrimaire, float x, float largeur, float corpsBas) throws IOException {
        float hauteurBande = 12;
        float yImage = corpsBas + hauteurBande + 2;

        cs.setNonStrokingColor(Color.WHITE);
        cs.addRect(x, yImage, largeur, largeur);
        cs.fill();
        cs.setStrokingColor(couleurPrimaire);
        cs.setLineWidth(1f);
        cs.addRect(x, yImage, largeur, largeur);
        cs.stroke();

        byte[] qrPng = estLien(carte) ? QrCodeGenerator.genererPng(carte.getQrCodeValeur(), 600, 1)
                : QrCodeGenerator.genererPng(carte.getQrCodeValeur(), 220);
        PDImageXObject qrImage = PDImageXObject.createFromByteArray(document, qrPng, "qr-" + carte.getId());
        cs.drawImage(qrImage, x + 2, yImage + 2, largeur - 4, largeur - 4);

        cs.setNonStrokingColor(couleurSecondaire);
        cs.addRect(x, corpsBas, largeur, hauteurBande);
        cs.fill();
        texteCentre(cs, PDType1Font.HELVETICA_BOLD, 4.3f, Color.WHITE, x + largeur / 2, corpsBas + 7, "SCANNER POUR");
        texteCentre(cs, PDType1Font.HELVETICA_BOLD, 4.3f, Color.WHITE, x + largeur / 2, corpsBas + 2, "VÉRIFIER");
    }

    // ---------- .ce-pied : matricule + signature ----------

    private static void dessinerPied(PDPageContentStream cs, Eleve eleve, Color couleurPrimaire, Color couleurSecondaire) throws IOException {
        float yBas = HAUTEUR_SLOGAN;
        remplir(cs, 0, yBas, LARGEUR, HAUTEUR_PIED, couleurPrimaire);

        float padH = 4f * CQW;
        float padV = 1.1f * CQW;

        texte(cs, PDType1Font.HELVETICA, 5.8f, Color.WHITE, padH, yBas + HAUTEUR_PIED - padV - 6, "MATRICULE");
        texte(cs, PDType1Font.HELVETICA_BOLD, 11.5f, couleurSecondaire, padH, yBas + padV + 2, eleve.getMatricule());

        String texteSignature = "Signature de la direction";
        float tailleSignature = 6.4f;
        float largeurSignature = PDType1Font.HELVETICA.getStringWidth(texteSignature) / 1000 * tailleSignature;
        float xSignature = LARGEUR - padH - largeurSignature;
        float ySignature = yBas + padV + 2;

        cs.setStrokingColor(new Color(255, 255, 255));
        cs.setLineWidth(0.8f);
        cs.moveTo(xSignature, ySignature + 9);
        cs.lineTo(LARGEUR - padH, ySignature + 9);
        cs.stroke();
        texte(cs, PDType1Font.HELVETICA, tailleSignature, Color.WHITE, xSignature, ySignature, texteSignature);
    }

    // ---------- .ce-slogan : bandeau de pied de page ----------

    private static void dessinerSlogan(PDPageContentStream cs, String piedDePage, Color couleurPrimaire, Color couleurSecondaire) throws IOException {
        remplir(cs, 0, 0, LARGEUR, HAUTEUR_SLOGAN, couleurPrimaire);
        texteCentre(cs, PDType1Font.HELVETICA_BOLD, 4.2f, couleurSecondaire, LARGEUR / 2, HAUTEUR_SLOGAN / 2 - 1.5f, piedDePage);
    }

    // ---------- Verso : logo en grand + coordonnées de l'établissement ----------

    private static void dessinerVerso(PDPageContentStream cs, Etablissement etablissement,
                                       String nomEtablissement, Color couleurPrimaire, Color couleurSecondaire,
                                       String piedDePage, PDImageXObject logo) throws IOException {
        cs.setStrokingColor(couleurPrimaire);
        cs.setLineWidth(1.5f);
        cs.addRect(1, 1, LARGEUR - 2, HAUTEUR - 2);
        cs.stroke();
        remplir(cs, 0, HAUTEUR - 8, LARGEUR, 8, couleurPrimaire);
        dessinerSlogan(cs, piedDePage, couleurPrimaire, couleurSecondaire);

        float centreX = LARGEUR / 2;
        float tailleLogo = 90;
        float yLogo = HAUTEUR - 24 - tailleLogo;

        if (logo != null) {
            cs.drawImage(logo, centreX - tailleLogo / 2, yLogo, tailleLogo, tailleLogo);
        } else {
            texteCentre(cs, PDType1Font.HELVETICA_BOLD, 16, couleurPrimaire, centreX, yLogo + tailleLogo / 2, tronquer(nomEtablissement, 30));
        }

        float yContact = yLogo - 14;
        if (etablissement != null) {
            if (etablissement.getAdresse() != null && !etablissement.getAdresse().isBlank()) {
                texteCentre(cs, PDType1Font.HELVETICA, 7, new Color(90, 90, 90), centreX, yContact, tronquer(etablissement.getAdresse(), 55));
                yContact -= 11;
            }
            String contact = ligneContact(etablissement);
            if (contact != null) {
                texteCentre(cs, PDType1Font.HELVETICA, 7, new Color(90, 90, 90), centreX, yContact, contact);
                yContact -= 11;
            }
        }

        texteCentre(cs, PDType1Font.HELVETICA_OBLIQUE, 6, new Color(90, 90, 90), centreX, 16,
                "Cette carte est la propriété de l'établissement. En cas de perte, merci de la restituer.");
    }

    private static String ligneContact(Etablissement etablissement) {
        String telephone = etablissement.getTelephone();
        String email = etablissement.getEmail();
        boolean aTelephone = telephone != null && !telephone.isBlank();
        boolean aEmail = email != null && !email.isBlank();
        if (!aTelephone && !aEmail) return null;

        StringBuilder ligne = new StringBuilder();
        if (aTelephone) ligne.append("Tél. ").append(telephone);
        if (aEmail) {
            if (ligne.length() > 0) ligne.append("  •  ");
            ligne.append(email);
        }
        return tronquer(ligne.toString(), 55);
    }

    // ---------- Utilitaires bas niveau ----------

    private static void remplir(PDPageContentStream cs, float x, float y, float largeur, float hauteur, Color couleur) throws IOException {
        cs.setNonStrokingColor(couleur);
        cs.addRect(x, y, largeur, hauteur);
        cs.fill();
    }

    private static void texte(PDPageContentStream cs, PDType1Font police, float taille, Color couleur, float x, float y, String contenu) throws IOException {
        cs.setNonStrokingColor(couleur);
        cs.beginText();
        cs.setFont(police, taille);
        cs.newLineAtOffset(x, y);
        cs.showText(TextePdf.imprimable(contenu));
        cs.endText();
    }

    private static void texteCentre(PDPageContentStream cs, PDType1Font police, float taille, Color couleur, float centreX, float y, String contenu) throws IOException {
        texte(cs, police, taille, couleur, centreX - largeurTexte(police, taille, contenu) / 2, y, contenu);
    }

    private static float largeurTexte(PDType1Font police, float taille, String contenu) throws IOException {
        return police.getStringWidth(TextePdf.imprimable(contenu)) / 1000 * taille;
    }

    /** Coupe la fin d'un texte qui dépasse la largeur disponible. */
    private static String ajuster(PDType1Font police, float taille, String contenu, float largeur) throws IOException {
        String resultat = contenu;
        for (int fin = contenu.length() - 1; fin > 0 && largeurTexte(police, taille, resultat) > largeur; fin--) {
            resultat = contenu.substring(0, fin).stripTrailing() + "…";
        }
        return resultat;
    }

    private static String tronquer(String texte, int max) {
        if (texte == null) return "";
        return texte.length() > max ? texte.substring(0, max - 1) + "…" : texte;
    }
}
