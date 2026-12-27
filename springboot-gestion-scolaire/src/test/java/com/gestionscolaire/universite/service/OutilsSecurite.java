package com.gestionscolaire.universite.service;

/** Donne aux tests d'API les codes que calculerait le téléphone. */
public final class OutilsSecurite {

    private static final String BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";

    private OutilsSecurite() {
    }

    /** decalage : nombre d'intervalles de 30 secondes par rapport à maintenant. */
    public static String code(String cle, int decalage) {
        byte[] octets = new byte[cle.length() * 5 / 8];
        for (int i = 0; i < octets.length * 8; i++) {
            if ((BASE32.indexOf(cle.charAt(i / 5)) >> 4 - i % 5 & 1) == 1) {
                octets[i / 8] |= (byte) (1 << 7 - i % 8);
            }
        }
        return CodeTemporaire.code(octets, CodeTemporaire.pas(System.currentTimeMillis() / 1000) + decalage);
    }
}
