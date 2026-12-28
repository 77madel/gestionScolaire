package com.gestionscolaire.pdf;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;

/** Génère un QR code PNG à partir d'une chaîne (utilisé pour encoder le matricule sur la carte). */
public final class QrCodeGenerator {

    private QrCodeGenerator() {
    }

    public static byte[] genererPng(String contenu, int taille) {
        return genererPng(contenu, taille, 4);
    }

    /** marge : bord blanc autour du code, en carrés (4 par défaut). */
    public static byte[] genererPng(String contenu, int taille, int marge) {
        try {
            QRCodeWriter writer = new QRCodeWriter();
            BitMatrix matrix = writer.encode(contenu, BarcodeFormat.QR_CODE, taille, taille, Map.of(EncodeHintType.MARGIN, marge));
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", baos);
            return baos.toByteArray();
        } catch (Exception e) {
            throw new UncheckedIOException("Erreur lors de la génération du QR code", new IOException(e));
        }
    }
}
