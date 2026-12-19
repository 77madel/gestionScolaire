package com.gestionscolaire.config;

import com.gestionscolaire.regles.ModuleRequisInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Enregistre l'intercepteur des modules activables (@ModuleRequis). */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final ModuleRequisInterceptor moduleRequisInterceptor;

    public WebMvcConfig(ModuleRequisInterceptor moduleRequisInterceptor) {
        this.moduleRequisInterceptor = moduleRequisInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(moduleRequisInterceptor).addPathPatterns("/api/**");
    }
}
