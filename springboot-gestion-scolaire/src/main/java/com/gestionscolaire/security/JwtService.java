package com.gestionscolaire.security;

import com.gestionscolaire.model.Utilisateur;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Génération et validation des jetons JWT (authentification stateless).
 */
@Service
@RequiredArgsConstructor
public class JwtService {

    private final CleApplication cle;

    @Value("${jwt.expiration-ms}")
    private long expirationMs;

    private SecretKey signingKey() {
        return Keys.hmacShaKeyFor(java.util.Base64.getDecoder().decode(cle.valeur()));
    }

    public String genererToken(Utilisateur utilisateur) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", utilisateur.getId().toString());
        claims.put("role", utilisateur.getRole().name());
        claims.put("nom", utilisateur.getNom());
        claims.put("prenom", utilisateur.getPrenom());
        // SUPER_ADMIN n'est rattaché à aucun établissement en particulier (cf. Utilisateur.java) :
        // le claim est alors simplement absent du jeton - cf. extraireEtablissementId.
        if (utilisateur.getEtablissementId() != null) {
            claims.put("etablissementId", utilisateur.getEtablissementId().toString());
        }
        // Session de l'appareil (un seul appareil connecté à la fois) - cf. JwtAuthenticationFilter.
        if (utilisateur.getSessionId() != null) {
            claims.put("sid", utilisateur.getSessionId().toString());
        }

        Date maintenant = new Date();
        Date expiration = new Date(maintenant.getTime() + expirationMs);

        return Jwts.builder()
                .claims(claims)
                .subject(utilisateur.getLogin())
                .issuedAt(maintenant)
                .expiration(expiration)
                .signWith(signingKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    public String extraireLogin(String token) {
        return extraireClaims(token).getSubject();
    }

    public UUID extraireUserId(String token) {
        return UUID.fromString(extraireClaims(token).get("userId", String.class));
    }

    public String extraireRole(String token) {
        return extraireClaims(token).get("role", String.class);
    }

    /** Null pour un compte SUPER_ADMIN (claim absent du jeton) - cf. genererToken. */
    public UUID extraireEtablissementId(String token) {
        String valeur = extraireClaims(token).get("etablissementId", String.class);
        return valeur != null ? UUID.fromString(valeur) : null;
    }

    /** Null pour un jeton émis avant la session unique (claim absent) - cf. genererToken. */
    public UUID extraireSessionId(String token) {
        String valeur = extraireClaims(token).get("sid", String.class);
        return valeur != null ? UUID.fromString(valeur) : null;
    }

    public boolean estValide(String token, UserDetails userDetails) {
        String login = extraireLogin(token);
        return login.equals(userDetails.getUsername()) && !estExpire(token);
    }

    private boolean estExpire(String token) {
        return extraireClaims(token).getExpiration().before(new Date());
    }

    private Claims extraireClaims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
