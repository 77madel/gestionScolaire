package com.gestionscolaire.universite.web;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;

/** Réponse portant un fichier, avec un nom qui supporte les accents. */
final class Telechargement {

    static final MediaType EXCEL =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    static final MediaType CALENDRIER = MediaType.parseMediaType("text/calendar;charset=UTF-8");

    private Telechargement() {
    }

    static ResponseEntity<byte[]> reponse(String nom, MediaType type, byte[] contenu) {
        return ResponseEntity.ok().contentType(type).header(HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.attachment().filename(nom, StandardCharsets.UTF_8).build().toString()).body(contenu);
    }
}
