package com.gestionscolaire.util;

import org.springframework.http.MediaType;

/** Détection du type MIME à partir de l'extension d'un chemin stocké - cf. SupportController. */
public final class FichierUtil {

    private FichierUtil() {
    }

    public static MediaType typeMedia(String chemin) {
        String c = chemin.toLowerCase();
        if (c.endsWith(".pdf")) return MediaType.APPLICATION_PDF;
        if (c.endsWith(".docx")) return MediaType.valueOf("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
        if (c.endsWith(".doc")) return MediaType.valueOf("application/msword");
        if (c.endsWith(".mp4")) return MediaType.valueOf("video/mp4");
        if (c.endsWith(".webm")) return MediaType.valueOf("video/webm");
        if (c.endsWith(".png")) return MediaType.IMAGE_PNG;
        if (c.endsWith(".jpg") || c.endsWith(".jpeg")) return MediaType.IMAGE_JPEG;
        return MediaType.APPLICATION_OCTET_STREAM;
    }
}
