package com.gestionscolaire.universite.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.universite.service.PerimetreCompte;
import com.gestionscolaire.web.ApiError;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.PathContainer;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;
import org.springframework.web.util.UriUtils;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Un compte limité à une faculté, un département ou une formation n'ouvre et ne modifie rien ailleurs (EF-SEC-05). Tout
 * identifiant reçu dans l'adresse, les paramètres ou le corps d'une requête est contrôlé avant le contrôleur : une route
 * ajoutée plus tard l'est aussi. Les listes, elles, se filtrent dans les services (cf. Perimetre).
 */
@Configuration(proxyBeanMethods = false)
@RestControllerAdvice
@RequiredArgsConstructor
class GardePerimetre extends RequestBodyAdviceAdapter implements HandlerInterceptor, WebMvcConfigurer {

    /** Java accepte aussi un identifiant sans ses zéros de tête. */
    private static final Pattern IDENTIFIANT = Pattern.compile("[0-9a-fA-F]+(?:-[0-9a-fA-F]+){4}");

    /** Adresses du socle qui cherchent parmi tous les étudiants de l'établissement, sans identifiant à contrôler. */
    private static final List<PathPattern> ADRESSES_FERMEES = Stream.of("/api/eleves/supprimes", "/api/eleves/matricule/*", "/api/eleves/doublons", "/api/tuteurs", "/api/tuteurs/connus")
            .map(PathPatternParser.defaultInstance::parse).toList();
    private static final PathPattern CREATION_ETUDIANT = PathPatternParser.defaultInstance.parse("/api/eleves");

    // ObjectProvider : aussi chargée par les tests @WebMvcTest, où ce composant n'existe pas.
    private final ObjectProvider<PerimetreCompte> perimetre;
    private final ObjectProvider<ObjectMapper> json;

    static class HorsPerimetreException extends RuntimeException {
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/api/**").excludePathPatterns("/api/public/**", "/api/auth/**");
    }

    @Override
    public boolean preHandle(HttpServletRequest requete, HttpServletResponse reponse, Object handler) {
        PathContainer chemin = PathContainer.parsePath(requete.getRequestURI());
        if ((ADRESSES_FERMEES.stream().anyMatch(a -> a.matches(chemin)) || "POST".equals(requete.getMethod()) && CREATION_ETUDIANT.matches(chemin)) && limite()) {
            throw new HorsPerimetreException();
        }
        StringBuilder texte = new StringBuilder(UriUtils.decode(requete.getRequestURI(), StandardCharsets.UTF_8));
        requete.getParameterMap().values().forEach(valeurs -> texte.append(' ').append(String.join(" ", valeurs)));
        controler(texte);
        return true;
    }

    @Override
    public boolean supports(MethodParameter parametre, Type type, Class<? extends HttpMessageConverter<?>> convertisseur) {
        return true;
    }

    /** Le corps est contrôlé une fois lu : un identifiant écrit autrement y a déjà sa forme habituelle. */
    @Override
    public Object afterBodyRead(Object corps, HttpInputMessage message, MethodParameter parametre, Type type, Class<? extends HttpMessageConverter<?>> convertisseur) {
        if (limite()) {
            controler(json.getObject().valueToTree(corps).toString());
        }
        return corps;
    }

    @ExceptionHandler(HorsPerimetreException.class)
    ResponseEntity<ApiError> refuser() {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiError.of(403, "Hors de votre périmètre", "Votre compte est limité à une partie de l'université, et cet élément n'en fait pas partie."));
    }

    private boolean limite() {
        PerimetreCompte compte = perimetre.getIfAvailable();
        return compte != null && compte.limite();
    }

    private void controler(CharSequence texte) {
        Set<UUID> ids = IDENTIFIANT.matcher(texte).results().map(MatchResult::group).map(GardePerimetre::lire).flatMap(Optional::stream).collect(Collectors.toSet());
        PerimetreCompte compte = ids.isEmpty() ? null : perimetre.getIfAvailable();
        if (compte != null && compte.ailleurs(ids)) {
            throw new HorsPerimetreException();
        }
    }

    private static Optional<UUID> lire(String texte) {
        try {
            return Optional.of(UUID.fromString(texte));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
