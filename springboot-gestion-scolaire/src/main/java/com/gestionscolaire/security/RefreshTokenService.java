package com.gestionscolaire.security;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.RefreshToken;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Émet, valide et révoque les jetons de rafraîchissement (opaques, stockés en base,
 * contrairement au JWT d'accès qui n'est jamais persisté).
 */
@Service
@RequiredArgsConstructor
@Transactional
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;

    @Value("${jwt.refresh-expiration-ms}")
    private long refreshExpirationMs;

    public String creer(Utilisateur utilisateur) {
        String jeton = UUID.randomUUID() + "." + UUID.randomUUID();
        RefreshToken refreshToken = RefreshToken.builder()
                .utilisateur(utilisateur)
                .token(Empreinte.de(jeton))
                .dateExpiration(LocalDateTime.now().plusNanos(refreshExpirationMs * 1_000_000))
                .revoque(Boolean.FALSE)
                .dateCreation(LocalDateTime.now())
                .build();
        // Bootstrap (cf. EntiteEtablissement) : à la connexion, aucun TenantContext n'est encore
        // posé (c'est justement ce jeton qui va permettre d'en poser un sur les requêtes suivantes),
        // donc on reprend directement l'établissement de l'utilisateur qui se connecte.
        refreshToken.setEtablissementId(utilisateur.getEtablissementId());
        refreshTokenRepository.save(refreshToken);
        return jeton;
    }

    /** Valide le jeton (existe, non révoqué, non expiré) et renvoie l'utilisateur associé. */
    @Transactional(readOnly = true)
    public Utilisateur valider(String token) {
        RefreshToken refreshToken = refreshTokenRepository.findByToken(Empreinte.de(token))
                .orElseThrow(() -> new RegleGestionException("Jeton de rafraîchissement invalide."));

        if (Boolean.TRUE.equals(refreshToken.getRevoque())) {
            throw new RegleGestionException("Jeton de rafraîchissement révoqué.");
        }
        if (refreshToken.getDateExpiration().isBefore(LocalDateTime.now())) {
            throw new RegleGestionException("Jeton de rafraîchissement expiré, veuillez vous reconnecter.");
        }
        return refreshToken.getUtilisateur();
    }

    /** Révoque un jeton précis (déconnexion explicite). */
    public void revoquer(String token) {
        refreshTokenRepository.findByToken(Empreinte.de(token)).ifPresent(rt -> {
            rt.setRevoque(Boolean.TRUE);
            refreshTokenRepository.save(rt);
        });
    }

    /** Révoque tous les jetons encore actifs d'un compte : les autres appareils ne pourront plus
     * renouveler leur session (un seul appareil connecté à la fois, cf. AuthController.login). */
    public void revoquerTous(Utilisateur utilisateur) {
        refreshTokenRepository.revoquerTousPourUtilisateur(utilisateur.getId());
    }

    /** Rotation : révoque l'ancien jeton et en émet un nouveau pour le même utilisateur. */
    public String rotation(String ancienToken, Utilisateur utilisateur) {
        revoquer(ancienToken);
        return creer(utilisateur);
    }
}
