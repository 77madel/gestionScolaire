package com.gestionscolaire.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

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
        try {
            String login = jwtService.extraireLogin(token);
            if (login != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                UserDetails userDetails = userDetailsService.loadUserByUsername(login);
                if (jwtService.estValide(token, userDetails)) {
                    UsernamePasswordAuthenticationToken authToken =
                            new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
                    authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authToken);
                    // L'établissement de la requête vient du jeton (renseigné à la connexion),
                    // pas d'une nouvelle recherche en base - cf. TenantContext.
                    TenantContext.set(jwtService.extraireEtablissementId(token));
                }
            }
        } catch (Exception ex) {
            // Jeton invalide/expiré : on laisse la requête continuer non authentifiée ;
            // SecurityConfig se chargera de refuser l'accès si la route l'exige (401/403).
            SecurityContextHolder.clearContext();
        }

        try {
            filterChain.doFilter(request, response);
        } finally {
            // Indispensable : les threads du pool Tomcat sont réutilisés entre requêtes, une fuite
            // ici attribuerait les données d'un établissement à la requête suivante sur ce thread.
            TenantContext.clear();
        }
    }
}
