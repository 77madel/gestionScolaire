package com.gestionscolaire.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Arrays;

/** Contrôle des rôles pour @PreAuthorize, qui tient compte des droits réglés par l'établissement : « @roles.un('SECRETARIAT') ». */
@Component("roles")
public class RolesOuverts {

    /** Vrai si le compte a l'un de ces rôles, ou si un droit lui a ouvert l'adresse demandée. */
    public boolean un(String... roles) {
        Authentication connecte = SecurityContextHolder.getContext().getAuthentication();
        return connecte != null && (ouvertParUnDroit()
                || connecte.getAuthorities().stream().anyMatch(a -> Arrays.stream(roles).anyMatch(r -> a.getAuthority().equals("ROLE_" + r))));
    }

    /** L'adresse en cours a été ouverte par un droit, et non par les règles habituelles (SecurityConfig). */
    public static boolean ouvertParUnDroit() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes a && SecurityConfig.ouverteParUnDroit(a.getRequest());
    }
}
