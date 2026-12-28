package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.FondDocument;
import com.gestionscolaire.universite.repository.FondDocumentRepository;
import com.gestionscolaire.universite.web.DiplomeDtos.FondDto;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.multipdf.LayerUtility;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.form.PDFormXObject;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.UUID;

/** Maquettes d'attestation et de diplôme que les universités importent (EF-DIP-02). */
@Service
@RequiredArgsConstructor
@Transactional
public class FondsDocument {

    /** Points PDF par millimètre. */
    static final float POINT = 72 / 25.4f;
    private static final float RESOLUTION_ECRAN = 110;

    private final FondDocumentRepository fondRepository;
    private final ContexteUniversite contexte;

    public FondDto deposer(MultipartFile fichier) {
        FondDocument fond = FichierImporte.lire(fichier, "La maquette", f -> f.pdf() ? depuisPdf(f) : depuisImage(f.octets()));
        fondRepository.retirerInutiles(TenantContext.get(), LocalDateTime.now().minusDays(1));
        fond.setNom(PieceDeposee.nomAffichable(fichier.getOriginalFilename(), "maquette"));
        fond.setDeposeParId(contexte.utilisateurId());
        fond.setDeposeLe(LocalDateTime.now());
        fond = fondRepository.saveAndFlush(fond);
        contexte.tracer("IMPORT_MAQUETTE_DOCUMENT", "FondDocument", fond.getId(), null, fond.getNom());
        return new FondDto(fond.getId(), fond.getNom(), fond.getLargeur(), fond.getHauteur());
    }

    @Transactional(readOnly = true)
    public FondDocument fond(UUID id) {
        return fondRepository.findByIdAndEtablissementId(id, TenantContext.get()).orElseThrow(() -> new ResourceNotFoundException("Maquette", id));
    }

    /** Seul le dessin de la page est repris : ni script, ni formulaire, ni pièce jointe. */
    private static FondDocument depuisPdf(FichierImporte.Contenu contenu) throws IOException {
        try (PDDocument source = FichierImporte.page(contenu); PDDocument document = new PDDocument()) {
            PDPage origine = source.getPage(0);
            // La maquette suit le cadre visible, une fois la page tournée.
            PDRectangle cadre = origine.getCropBox();
            boolean tournee = origine.getRotation() % 180 != 0;
            PDRectangle format = new PDRectangle(tournee ? cadre.getHeight() : cadre.getWidth(), tournee ? cadre.getWidth() : cadre.getHeight());
            FichierImporte.verifierFormat(format);
            source.setAllSecurityToBeRemoved(true);
            PDFormXObject dessin = new LayerUtility(document).importPageAsForm(source, 0);
            PDPage page = new PDPage(format);
            document.addPage(page);
            try (PDPageContentStream flux = new PDPageContentStream(document, page)) {
                flux.drawForm(dessin);
            }
            return fond(document, format);
        }
    }

    /** Une image devient une feuille A4, en hauteur ou en largeur selon sa forme ; ses proportions sont gardées. */
    private static FondDocument depuisImage(byte[] octets) throws IOException {
        FichierImporte.verifierPixels(octets);
        try (PDDocument document = new PDDocument()) {
            PDImageXObject image = PDImageXObject.createFromByteArray(document, octets, "maquette");
            float proportion = (float) image.getHeight() / image.getWidth();
            float petit = PDRectangle.A4.getWidth();
            float grand = PDRectangle.A4.getHeight();
            float cadreLargeur = proportion < 1 ? grand : petit;
            float cadreHauteur = proportion < 1 ? petit : grand;
            float echelle = Math.min(cadreLargeur / image.getWidth(), cadreHauteur / image.getHeight());
            PDRectangle format = new PDRectangle(image.getWidth() * echelle, image.getHeight() * echelle);
            // Un scan d'A4 tombe rarement juste au millimètre : la feuille reste une vraie A4.
            if (Math.abs(format.getWidth() - cadreLargeur) < 0.03f * cadreLargeur && Math.abs(format.getHeight() - cadreHauteur) < 0.03f * cadreHauteur) {
                format = new PDRectangle(cadreLargeur, cadreHauteur);
            }
            FichierImporte.verifierFormat(format);
            PDPage page = new PDPage(format);
            document.addPage(page);
            try (PDPageContentStream flux = new PDPageContentStream(document, page)) {
                flux.drawImage(image, 0, 0, format.getWidth(), format.getHeight());
            }
            return fond(document, format);
        }
    }

    private static FondDocument fond(PDDocument document, PDRectangle format) throws IOException {
        ByteArrayOutputStream pdf = new ByteArrayOutputStream();
        ByteArrayOutputStream image = new ByteArrayOutputStream();
        document.save(pdf);
        try (PDDocument relu = PDDocument.load(pdf.toByteArray())) {
            ImageIO.write(new PDFRenderer(relu).renderImageWithDPI(0, RESOLUTION_ECRAN), "png", image);
        }
        return FondDocument.builder().largeur(millimetres(format.getWidth())).hauteur(millimetres(format.getHeight())).pdf(pdf.toByteArray()).image(image.toByteArray()).build();
    }

    private static BigDecimal millimetres(float points) {
        return BigDecimal.valueOf(points / POINT).setScale(1, RoundingMode.HALF_UP);
    }
}
