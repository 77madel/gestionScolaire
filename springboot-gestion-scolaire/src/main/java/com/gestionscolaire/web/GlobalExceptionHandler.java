package com.gestionscolaire.web;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Convertit les exceptions métier en réponses HTTP cohérentes pour tous les contrôleurs.
 */
@lombok.extern.slf4j.Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** Module non activé par le profil : 404 sans détail, comme une route inexistante. */
    @ExceptionHandler(com.gestionscolaire.exception.ModuleInactifException.class)
    public ResponseEntity<ApiError> handleModuleInactif(com.gestionscolaire.exception.ModuleInactifException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiError.of(404, "Ressource introuvable", ex.getMessage()));
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(ResourceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiError.of(404, "Ressource introuvable", ex.getMessage()));
    }

    /**
     * Plus spécifique que AuthenticationException ci-dessous (Spring choisit le handler le plus
     * précis quel que soit l'ordre de déclaration) - cf. TentativeConnexionListener. Le message
     * reste volontairement vague sur la durée restante : donner une minuterie précise aiderait un
     * attaquant à synchroniser sa prochaine tentative.
     */
    @ExceptionHandler(org.springframework.security.authentication.LockedException.class)
    public ResponseEntity<ApiError> handleLocked(org.springframework.security.authentication.LockedException ex) {
        return ResponseEntity.status(HttpStatus.LOCKED)
                .body(ApiError.of(423, "Compte temporairement verrouillé",
                        "Trop de tentatives de connexion échouées. Réessayez dans quelques minutes."));
    }

    @ExceptionHandler(org.springframework.security.core.AuthenticationException.class)
    public ResponseEntity<ApiError> handleAuthentication(org.springframework.security.core.AuthenticationException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiError.of(401, "Authentification échouée", "Login ou mot de passe incorrect."));
    }

    /** Sans ce mapping, un refus d'accès (ex. @PreAuthorize) tombait dans handleGeneric et renvoyait 500 - cf. COM-03. */
    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(org.springframework.security.access.AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ApiError.of(403, "Accès refusé", "Vous n'êtes pas autorisé à accéder à cette ressource."));
    }

    /** 428 : l'écran de connexion demande alors le code de la double authentification. */
    @ExceptionHandler(com.gestionscolaire.security.ConnexionIncompleteException.class)
    public ResponseEntity<com.gestionscolaire.security.EtapeConnexion> handleConnexionIncomplete(com.gestionscolaire.security.ConnexionIncompleteException ex) {
        return ResponseEntity.status(HttpStatus.PRECONDITION_REQUIRED).body(ex.getEtape());
    }

    @ExceptionHandler(com.gestionscolaire.exception.LienExpireException.class)
    public ResponseEntity<ApiError> handleLienExpire(com.gestionscolaire.exception.LienExpireException ex) {
        return ResponseEntity.status(HttpStatus.GONE)
                .body(ApiError.of(410, "Lien expiré ou déjà utilisé", ex.getMessage()));
    }

    @ExceptionHandler(RegleGestionException.class)
    public ResponseEntity<ApiError> handleRegleGestion(RegleGestionException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiError.of(409, "Règle de gestion non respectée", ex.getMessage()));
    }

    /** 422 : seul refus que la personne peut passer, en renvoyant la photo avec « forcer ». */
    @ExceptionHandler(com.gestionscolaire.exception.PhotoRefuseeException.class)
    public ResponseEntity<ApiError> handlePhotoRefusee(com.gestionscolaire.exception.PhotoRefuseeException ex) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(ApiError.of(422, "Photo refusée", ex.getMessage()));
    }

    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiError> handleMaxUploadSize(org.springframework.web.multipart.MaxUploadSizeExceededException ex) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(ApiError.of(413, "Fichier trop volumineux", "Le fichier dépasse la taille maximale autorisée (20 Mo)."));
    }

    @ExceptionHandler(java.io.UncheckedIOException.class)
    public ResponseEntity<ApiError> handleUncheckedIO(java.io.UncheckedIOException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiError.of(404, "Fichier introuvable",
                        "Le fichier attendu n'existe plus sur le serveur (répertoire de stockage modifié ou fichier supprimé)."));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> handleIllegalArgument(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiError.of(400, "Requête invalide", ex.getMessage()));
    }

    /**
     * Sans ce mapping, un @RequestParam obligatoire absent (ex. "anneeScolaireId" sur GET /periodes)
     * tombait dans handleGeneric et renvoyait 500 avec le message technique brut de Spring.
     */
    @ExceptionHandler(org.springframework.web.bind.MissingServletRequestParameterException.class)
    public ResponseEntity<ApiError> handleMissingParameter(org.springframework.web.bind.MissingServletRequestParameterException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiError.of(400, "Paramètre manquant",
                        "Le paramètre \"" + ex.getParameterName() + "\" est obligatoire."));
    }

    /** En-tête ou fichier absent, ou liste demandée dans un ordre qui n'existe pas. */
    @ExceptionHandler({org.springframework.web.bind.MissingRequestHeaderException.class, org.springframework.web.multipart.MultipartException.class, org.springframework.data.mapping.PropertyReferenceException.class,
            org.springframework.dao.InvalidDataAccessApiUsageException.class})
    public ResponseEntity<ApiError> handleDemandeIncorrecte(Exception ex) {
        log.warn("Demande incorrecte", ex);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ApiError.of(400, "Requête invalide", "Cette demande est incomplète ou incorrecte."));
    }

    /** Même principe pour un paramètre/variable de chemin dont le type ne correspond pas (ex. UUID mal formé). */
    @ExceptionHandler(org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleTypeMismatch(org.springframework.web.method.annotation.MethodArgumentTypeMismatchException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiError.of(400, "Paramètre invalide",
                        "Le paramètre \"" + ex.getName() + "\" est invalide."));
    }

    /** Corps de requête JSON absent, mal formé, ou valeur d'enum/date non reconnue. */
    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleMessageNotReadable(org.springframework.http.converter.HttpMessageNotReadableException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiError.of(400, "Requête invalide", "Une valeur du formulaire n'est pas lisible. Vérifiez les dates et les nombres."));
    }

    /**
     * Violation d'une contrainte SQL (CHECK, UNIQUE, clé étrangère...). Sans ce mapping, le message
     * d'erreur brut de PostgreSQL (nom de table/colonne, contrainte interne) était renvoyé tel quel au
     * frontend. On traduit les contraintes connues en message utilisateur et on masque le reste.
     */
    @ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> handleDataIntegrityViolation(org.springframework.dao.DataIntegrityViolationException ex) {
        String cause = ex.getMostSpecificCause().getMessage();
        String message = "Les données saisies ne respectent pas une règle de l'application.";
        if (cause != null) {
            if (cause.contains("ck_annee_scolaire_dates")) {
                message = "La date de fin doit être postérieure à la date de début.";
            } else if (cause.contains("ck_creneau_heures")) {
                message = "L'heure de fin doit être postérieure à l'heure de début.";
            } else if (cause.contains("uq_niveau_libelle")) {
                message = "Un niveau avec ce libellé existe déjà.";
            } else if (cause.contains("uq_niveau_ordre")) {
                message = "Un autre niveau utilise déjà cet ordre.";
            } else if (cause.contains("Duplicate") || cause.contains("duplicate") || cause.contains("unique constraint")) {
                message = "Cette valeur existe déjà et doit être unique.";
            }
        }
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiError.of(409, "Donnée invalide", message));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(GlobalExceptionHandler::enClair)
                .distinct()
                .reduce((a, b) -> a + " " + b)
                .orElse("Les données saisies ne sont pas valables.");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiError.of(400, "Validation échouée", message));
    }

    /** « choix[0].dateLimite : ne doit pas être nul » devient « Date limite : ne doit pas être nul. ». Un message écrit par nous suffit seul. */
    private static String enClair(org.springframework.validation.FieldError erreur) {
        String message = java.util.Objects.requireNonNullElse(erreur.getDefaultMessage(), "valeur refusée");
        if (!message.endsWith(".")) message += ".";
        boolean standard = !erreur.contains(jakarta.validation.ConstraintViolation.class)
                || erreur.unwrap(jakarta.validation.ConstraintViolation.class).getMessageTemplate().startsWith("{");
        if (!standard) return org.springframework.util.StringUtils.capitalize(message);
        String champ = erreur.getField().replaceAll(".*\\.(?=[^.]+$)", "").replaceAll("\\[.*?]", "")
                .replaceAll("Ids?$", "").replaceAll("(?<=[a-z])(?=[A-Z])", " ").toLowerCase(java.util.Locale.FRENCH);
        return org.springframework.util.StringUtils.capitalize(champ) + " : " + message;
    }

    /** Adresse inconnue, méthode non prévue, type de contenu refusé... : le code HTTP de Spring, pas un 500. */
    @ExceptionHandler({org.springframework.web.servlet.resource.NoResourceFoundException.class,
            org.springframework.web.HttpRequestMethodNotSupportedException.class,
            org.springframework.web.HttpMediaTypeNotSupportedException.class,
            org.springframework.web.HttpMediaTypeNotAcceptableException.class,
            org.springframework.web.multipart.support.MissingServletRequestPartException.class})
    public ResponseEntity<ApiError> handleRequeteInconnue(Exception ex) {
        int statut = ((org.springframework.web.ErrorResponse) ex).getStatusCode().value();
        return ResponseEntity.status(statut)
                .body(ApiError.of(statut, "Requête refusée", "Cette adresse n'existe pas ou ne s'utilise pas ainsi."));
    }

    /** Le détail technique reste dans le journal du serveur : il renseignerait un attaquant (OWASP). */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleGeneric(Exception ex) {
        log.error("Erreur non prévue", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiError.of(500, "Erreur interne", "Une erreur est survenue. Réessayez dans un instant."));
    }
}
