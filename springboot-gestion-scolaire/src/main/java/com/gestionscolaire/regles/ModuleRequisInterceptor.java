package com.gestionscolaire.regles;

import com.gestionscolaire.exception.ModuleInactifException;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.security.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.UUID;

/**
 * Applique @ModuleRequis : avant d'exécuter une route annotée, vérifie que le profil de
 * l'établissement de la requête (TenantContext) active le module ; sinon 404. Une requête sans
 * établissement résolu (ex. SUPER_ADMIN) n'a accès à aucun module.
 */
@Component
public class ModuleRequisInterceptor implements HandlerInterceptor {

    // ObjectProvider : l'intercepteur est aussi chargé par les tests @WebMvcTest, où ce
    // repository n'existe pas toujours ; il n'est résolu que pour une route annotée.
    private final ObjectProvider<EtablissementRepository> etablissementRepository;

    public ModuleRequisInterceptor(ObjectProvider<EtablissementRepository> etablissementRepository) {
        this.etablissementRepository = etablissementRepository;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod methode)) {
            return true;
        }
        ModuleRequis surMethode = AnnotatedElementUtils.findMergedAnnotation(methode.getMethod(), ModuleRequis.class);
        ModuleRequis requis = surMethode != null
                ? surMethode
                : AnnotatedElementUtils.findMergedAnnotation(methode.getBeanType(), ModuleRequis.class);
        if (requis == null) {
            return true;
        }
        UUID etablissementId = TenantContext.get();
        boolean actif = etablissementId != null && etablissementRepository.getObject().findById(etablissementId)
                .map(Etablissement::getProfil)
                .map(profil -> profil.moduleActif(requis.value()))
                .orElse(false);
        if (!actif) {
            throw new ModuleInactifException();
        }
        return true;
    }
}
