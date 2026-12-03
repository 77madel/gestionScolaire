package com.gestionscolaire.security;

import java.security.SecureRandom;

/**
 * Génère un mot de passe temporaire respectant la même règle de robustesse que celle imposée au
 * choix volontaire d'un mot de passe (8 caractères minimum, une majuscule, un chiffre, un
 * caractère spécial) - cf. UtilisateurServiceImpl.creerAvecMotDePasseGenere.
 */
public final class GenerateurMotDePasse {

    private static final String MAJUSCULES = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String MINUSCULES = "abcdefghijkmnpqrstuvwxyz";
    private static final String CHIFFRES = "23456789";
    private static final String SPECIAUX = "!@#$%?-_";
    private static final String TOUS = MAJUSCULES + MINUSCULES + CHIFFRES + SPECIAUX;
    private static final int LONGUEUR = 12;

    private static final SecureRandom ALEATOIRE = new SecureRandom();

    private GenerateurMotDePasse() {
    }

    public static String generer() {
        char[] motDePasse = new char[LONGUEUR];
        // Garantit au moins un caractère de chaque catégorie exigée par la règle de robustesse.
        motDePasse[0] = tirer(MAJUSCULES);
        motDePasse[1] = tirer(MINUSCULES);
        motDePasse[2] = tirer(CHIFFRES);
        motDePasse[3] = tirer(SPECIAUX);
        for (int i = 4; i < LONGUEUR; i++) {
            motDePasse[i] = tirer(TOUS);
        }
        melanger(motDePasse);
        return new String(motDePasse);
    }

    private static char tirer(String alphabet) {
        return alphabet.charAt(ALEATOIRE.nextInt(alphabet.length()));
    }

    private static void melanger(char[] caracteres) {
        for (int i = caracteres.length - 1; i > 0; i--) {
            int j = ALEATOIRE.nextInt(i + 1);
            char tmp = caracteres[i];
            caracteres[i] = caracteres[j];
            caracteres[j] = tmp;
        }
    }
}
