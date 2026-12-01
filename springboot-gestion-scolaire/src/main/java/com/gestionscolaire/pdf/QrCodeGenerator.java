package com.gestionscolaire.pdf;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

/** Génère un QR code PNG à partir d'une chaîne (utilisé pour encoder le matricule sur la carte). */
public final class QrCodeGenerator {

    private QrCodeGenerator() {
    }

    public static byte[] genererPng(String contenu, int taille) {
        try {
            QRCodeWriter writer = new QRCodeWriter();
            BitMatrix matrix = writer.encode(contenu, BarcodeFormat.QR_CODE, taille, taille);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", baos);
            return baos.toByteArray();
        } catch (Exception e) {
            throw new UncheckedIOException("Erreur lors de la génération du QR code", new IOException(e));
        }
    }
}
