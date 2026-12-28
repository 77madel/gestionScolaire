package com.gestionscolaire.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Base64;

/**
 * Clé secrète de l'application (signature des connexions, chiffrement de la double authentification).
 * Sans JWT_SECRET, elle est tirée au hasard une fois et gardée en base : aucune clé n'est dans le code (ENF-SEC-07).
 */
@Component
public class CleApplication {

    private static final int OCTETS = 48;

    private final String reglee;
    private final JdbcTemplate jdbc;
    private volatile String valeur;

    public CleApplication(@Value("${jwt.secret:}") String reglee, JdbcTemplate jdbc) {
        this.reglee = reglee;
        this.jdbc = jdbc;
    }

    public String valeur() {
        if (valeur == null) {
            valeur = reglee.isBlank() ? enBase() : reglee;
        }
        return valeur;
    }

    /** Deux serveurs qui démarrent ensemble gardent la même clé : la première enregistrée. */
    private String enBase() {
        byte[] hasard = new byte[OCTETS];
        new SecureRandom().nextBytes(hasard);
        jdbc.update("INSERT INTO cle_application (valeur) VALUES (?) ON CONFLICT DO NOTHING", Base64.getEncoder().encodeToString(hasard));
        return jdbc.queryForObject("SELECT valeur FROM cle_application", String.class);
    }
}
