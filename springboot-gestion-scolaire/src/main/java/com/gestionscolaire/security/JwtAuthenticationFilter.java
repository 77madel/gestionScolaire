package com.gestionscolaire.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Objects;
import java.util.UUID;

/**
 * Lit l'en-tête "Authorization: Bearer <token>", valide le JWT et alimente
 * le SecurityContext si le jeton est valide. Laisse passer sans authentification
 * sinon (les routes protégées seront de toute façon refusées plus loin par SecurityConfig).
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                     @NonNull HttpServletResponse response,
                                     @NonNull FilterChain filterChain) throws ServletException, IOException {

        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(7);
        boolean changementMotDePasseRequis = false;
        boolean sessionRemplacee = false;
        boolean sessionFermee = false;
        boolean compteDesactive = false;
        try {
            String login = jwtService.extraireLogin(token);
            if (login != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                UserDetails userDetails = userDetailsService.loadUserByUsername(login);
                // Relu en base à chaque requête (pas de délai) : un compte désactivé en cours de
                // session ne doit pas rester utilisable jusqu'à l'expiration naturelle du jeton.
                compteDesactive = !userDetails.isEnabled();
                // Un seul appareil connecté à la fois : le jeton doit porter la session active du
                // compte, relue en base à chaque requête (pas de délai, cf. motDePasseAChanger). Une
                // connexion sur un autre appareil a renouvelé cette session -> ce jeton est périmé.
                sessionRemplacee = !compteDesactive && jwtService.estValide(token, userDetails)
                        && userDetails instanceof CustomUserDetails cud
                        && !Objects.equals(cud.getSessionId(), jwtService.extraireSessionId(token));
                sessionFermee = sessionRemplacee && ((CustomUserDetails) userDetails).getSessionId() == null;
                if (!compteDesactive && !sessionRemplacee && jwtService.estValide(token, userDetails)) {
                    UsernamePasswordAuthenticationToken authToken =
                            new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
                    authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authToken);
                    // L'établissement de la requête vient du jeton (renseigné à la connexion),
                    // pas d'une nouvelle recherche en base - cf. TenantContext.
                    // Null pour un compte SUPER_ADMIN (cf. JwtService.extraireEtablissementId) -
                    // TenantContext.set(null) est volontaire, pas une fuite : ce rôle n'a aucun
                    // établissement courant, cf. Utilisateur.java.
                    UUID etablissementId = jwtService.extraireEtablissementId(token);
                    TenantContext.set(etablissementId);
                    // Permet de retrouver dans les logs toutes les lignes d'un établissement ou
                    // d'un utilisateur donné (ex. incident signalé par un seul établissement
                    // parmi plusieurs) - cf. logback-spring.xml, docs/OBSERVABILITE.md.
                    MDC.put("etablissementId", etablissementId != null ? etablissementId.toString() : "-");
                    MDC.put("login", login);
                    changementMotDePasseRequis = userDetails instanceof CustomUserDetails cud
                            && cud.isMotDePasseAChanger();
                }
            }
        } catch (Exception ex) {
            // Jeton invalide/expiré : on laisse la requête continuer non authentifiée ;
            // SecurityConfig se chargera de refuser l'accès si la route l'exige (401/403).
            SecurityContextHolder.clearContext();
        }

        try {
            // /api/auth/** reste accessible (ex. déconnexion de l'appareil évincé, sans effet).
            if (compteDesactive && !request.getServletPath().startsWith("/api/auth/")) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write(
                        "{\"statut\":401,\"erreur\":\"Compte désactivé\","
                                + "\"message\":\"Votre compte a été désactivé. Vous avez été déconnecté.\"}");
                return;
            }
            if (sessionRemplacee && !request.getServletPath().startsWith("/api/auth/")) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/json;charset=UTF-8");
                // Aucune session active : elle a été fermée depuis l'écran des sessions, pas remplacée.
                response.getWriter().write(sessionFermee
                        ? "{\"statut\":401,\"erreur\":\"Session fermée\",\"message\":\"Votre session a été fermée par l'administration.\"}"
                        : "{\"statut\":401,\"erreur\":\"Session remplacée\","
                                + "\"message\":\"Votre compte a été connecté sur un autre appareil. "
                                + "Vous avez été déconnecté de celui-ci.\"}");
                return;
            }
            if (changementMotDePasseRequis && !routeAutoriseeAvantChangementMotDePasse(request)) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write(
                        "{\"statut\":403,\"erreur\":\"Changement de mot de passe requis\","
                                + "\"message\":\"Vous devez changer votre mot de passe avant de continuer.\"}");
                return;
            }
            filterChain.doFilter(request, response);
        } finally {
            // Indispensable : les threads du pool Tomcat sont réutilisés entre requêtes, une fuite
            // ici attribuerait les données d'un établissement à la requête suivante sur ce thread.
            TenantContext.clear();
            MDC.clear();
        }
    }

    /**
     * Rien d'autre que changer son mot de passe (et se déconnecter) n'est accessible à un compte
     * dont le mot de passe généré automatiquement n'a pas encore été changé - cf.
     * Utilisateur.motDePasseAChanger. Même la modification du profil (PUT /api/mon-compte) reste
     * bloquée : seule la consultation de son propre profil, le changement de mot de passe et la
     * photo de profil (GET/POST /api/mon-compte/photo) le sont - cf. signalement "tous les
     * utilisateurs doivent pouvoir mettre à jour leur photo de profil", y compris avant d'avoir
     * changé leur mot de passe initial.
     */
    private boolean routeAutoriseeAvantChangementMotDePasse(HttpServletRequest request) {
        String chemin = request.getServletPath();
        String methode = request.getMethod();
        if (chemin.startsWith("/api/auth/")) {
            return true;
        }
        if ("/api/mon-compte".equals(chemin) && "GET".equalsIgnoreCase(methode)) {
            return true;
        }
        if ("/api/mon-compte/photo".equals(chemin) && ("GET".equalsIgnoreCase(methode) || "POST".equalsIgnoreCase(methode))) {
            return true;
        }
        return "/api/mon-compte/mot-de-passe".equals(chemin) && "POST".equalsIgnoreCase(methode);
    }
}
