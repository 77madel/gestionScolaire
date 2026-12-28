package com.gestionscolaire.fichier;

import com.gestionscolaire.exception.RegleGestionException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Étape 7 : le contenu d'un fichier envoyé doit correspondre au type qu'il annonce. */
@Tag("etape-7")
class SignatureFichierTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D};
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10};
    private static final byte[] PDF = "%PDF-1.7\n".getBytes();
    private static final byte[] EXE = {'M', 'Z', (byte) 0x90, 0, 3, 0, 0, 0};

    private static MockMultipartFile fichier(String nom, String type, byte[] contenu) {
        return new MockMultipartFile("fichier", nom, type, contenu);
    }

    @Test
    void unFichierConformeASonTypeEstAccepte() {
        assertThatCode(() -> SignatureFichier.verifier(fichier("photo.png", "image/png", PNG), "image/png")).doesNotThrowAnyException();
        assertThatCode(() -> SignatureFichier.verifier(fichier("photo.jpg", "image/jpeg", JPEG), "IMAGE/JPEG")).doesNotThrowAnyException();
        assertThatCode(() -> SignatureFichier.verifier(fichier("doc.pdf", "application/pdf", PDF), "application/pdf")).doesNotThrowAnyException();
        byte[] webp = "RIFF\0\0\0\0WEBPVP8 ".getBytes();
        assertThatCode(() -> SignatureFichier.verifier(fichier("i.webp", "image/webp", webp), "image/webp")).doesNotThrowAnyException();
        byte[] mp4 = {0, 0, 0, 0x18, 'f', 't', 'y', 'p', 'i', 's', 'o', 'm'};
        assertThatCode(() -> SignatureFichier.verifier(fichier("v.mp4", "video/mp4", mp4), "video/mp4")).doesNotThrowAnyException();
        byte[] docx = {'P', 'K', 3, 4, 0x14, 0};
        assertThatCode(() -> SignatureFichier.verifier(fichier("c.docx", "x", docx),
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document")).doesNotThrowAnyException();
    }

    @Test
    void unExecutableRenommeEnImageOuEnPdfEstRefuse() {
        assertThatThrownBy(() -> SignatureFichier.verifier(fichier("photo.png", "image/png", EXE), "image/png"))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("ne correspond pas");
        assertThatThrownBy(() -> SignatureFichier.verifier(fichier("facture.pdf", "application/pdf", EXE), "application/pdf"))
                .isInstanceOf(RegleGestionException.class);
        // Un JPEG annoncé comme PNG est refusé aussi : l'extension enregistrée serait fausse.
        assertThatThrownBy(() -> SignatureFichier.verifier(fichier("photo.png", "image/png", JPEG), "image/png"))
                .isInstanceOf(RegleGestionException.class);
    }

    @Test
    void unFichierTropCourtOuUnTypeSansSignatureConnueEstRefuse() {
        assertThatThrownBy(() -> SignatureFichier.verifier(fichier("vide.png", "image/png", new byte[0]), "image/png"))
                .isInstanceOf(RegleGestionException.class);
        assertThatThrownBy(() -> SignatureFichier.verifier(fichier("a.svg", "image/svg+xml", "<svg/>".getBytes()), "image/svg+xml"))
                .isInstanceOf(RegleGestionException.class);
        assertThatThrownBy(() -> SignatureFichier.verifier(fichier("a", null, PNG), null))
                .isInstanceOf(RegleGestionException.class);
    }
}
