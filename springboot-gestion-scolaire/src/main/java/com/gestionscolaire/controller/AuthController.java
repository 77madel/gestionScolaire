package com.gestionscolaire.controller;

import com.gestionscolaire.security.ConnexionIncompleteException;
import com.gestionscolaire.security.ExtensionSecurite;
import org.springframework.beans.factory.ObjectProvider;
import com.gestionscolaire.dto.DemandeReinitialisationDto;
import com.gestionscolaire.dto.LoginRequestDto;
import com.gestionscolaire.dto.LoginResponseDto;
import com.gestionscolaire.dto.RefreshRequestDto;
import com.gestionscolaire.dto.ReinitialisationMotDePasseDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.RefreshToken;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.JwtService;
import com.gestionscolaire.security.RefreshTokenService;
import com.gestionscolaire.security.TentativeConnexionListener;
import com.gestionscolaire.service.ReinitialisationMotDePasseService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Point d'entrée public unique de l'API : échange login/mot de passe contre un
 * jeton d'accès (courte durée) + un jeton de rafraîchissement (longue durée,
 * révocable). Toutes les autres routes exigent ensuite "Authorization: Bearer <token>".
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final TentativeConnexionListener tentativeConnexionListener;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final UtilisateurRepository utilisateurRepository;
    private final ReinitialisationMotDePasseService reinitialisationMotDePasseService;
    private final ObjectProvider<ExtensionSecurite> extensionSecurite;

    @PostMapping("/login")
    public LoginResponseDto login(@Valid @RequestBody LoginRequestDto dto) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(dto.login(), dto.motDePasse()));

        Utilisateur utilisateur = utilisateurRepository.findByLogin(dto.login())
                .orElseThrow(() -> new IllegalStateException("Utilisateur introuvable après authentification"));

        ExtensionSecurite extension = extensionSecurite.getIfAvailable();
        if (extension != null) {
            extension.avantOuverture(utilisateur, dto.code()).ifPresent(etape -> {
                throw new ConnexionIncompleteException(etape);
            });
        }

        // Un seul appareil connecté à la fois : cette connexion ouvre une nouvelle session, ce qui
        // invalide aussitôt les jetons d'accès des autres appareils (cf. JwtAuthenticationFilter),
        // et on révoque leurs refresh tokens pour qu'ils ne puissent pas la renouveler.
        utilisateur.setDerniereConnexion(LocalDateTime.now());
        utilisateur.setSessionId(UUID.randomUUID());
        utilisateurRepository.save(utilisateur);
        refreshTokenService.revoquerTous(utilisateur);

        String accessToken = jwtService.genererToken(utilisateur);
        RefreshToken refreshToken = refreshTokenService.creer(utilisateur);
        if (extension != null) {
            extension.sessionOuverte(utilisateur);
        }

        tentativeConnexionListener.tracerReussite(utilisateur);

        return LoginResponseDto.bearer(accessToken, refreshToken.getToken(),
                utilisateur.getId(), utilisateur.getLogin(), utilisateur.getRole());
    }

    /**
     * Échange un refresh token valide contre un nouveau jeton d'accès. Le refresh
     * token est immédiatement remplacé (rotation) : l'ancien devient inutilisable.
     */
    @PostMapping("/refresh")
    public LoginResponseDto refresh(@Valid @RequestBody RefreshRequestDto dto) {
        Utilisateur utilisateur = refreshTokenService.valider(dto.refreshToken());
        // Un compte désactivé après l'émission de ce refresh token ne doit pas pouvoir se
        // renouveler un jeton d'accès indéfiniment - cf. JwtAuthenticationFilter.compteDesactive.
        if (!Boolean.TRUE.equals(utilisateur.getStatutActif())) {
            throw new RegleGestionException("Votre compte a été désactivé.");
        }
        ExtensionSecurite extension = extensionSecurite.getIfAvailable();
        if (extension != null) {
            extension.avantProlongation(utilisateur);
        }
        RefreshToken nouveauRefreshToken = refreshTokenService.rotation(dto.refreshToken(), utilisateur);
        String accessToken = jwtService.genererToken(utilisateur);

        return LoginResponseDto.bearer(accessToken, nouveauRefreshToken.getToken(),
                utilisateur.getId(), utilisateur.getLogin(), utilisateur.getRole());
    }

    /** Déconnexion explicite : révoque le refresh token pour qu'il ne soit plus utilisable. */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshRequestDto dto) {
        refreshTokenService.revoquer(dto.refreshToken());
        return ResponseEntity.noContent().build();
    }

    /**
     * Toujours une 204, qu'un compte corresponde ou non à l'identifiant - ne jamais révéler
     * l'existence d'un compte (cf. ReinitialisationMotDePasseService.demander).
     */
    @PostMapping("/mot-de-passe-oublie")
    public ResponseEntity<Void> demanderReinitialisation(@Valid @RequestBody DemandeReinitialisationDto dto) {
        reinitialisationMotDePasseService.demander(dto.identifiant());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/reinitialiser-mot-de-passe")
    public ResponseEntity<Void> reinitialiserMotDePasse(@Valid @RequestBody ReinitialisationMotDePasseDto dto) {
        reinitialisationMotDePasseService.reinitialiser(dto.token(), dto.nouveauMotDePasse());
        return ResponseEntity.noContent().build();
    }
}
