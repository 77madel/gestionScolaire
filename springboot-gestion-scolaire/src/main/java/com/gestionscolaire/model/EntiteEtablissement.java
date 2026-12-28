package com.gestionscolaire.model;

import com.gestionscolaire.security.TenantContext;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PrePersist;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

/**
 * Base commune à toute entité propre à un établissement (cf. V32__multi_etablissement.sql).
 * etablissementId est renseigné automatiquement à la création à partir de la requête en cours
 * (TenantContext) sans qu'aucun service n'ait besoin de le faire explicitement ; il reste
 * modifiable manuellement avant persist pour les cas de bootstrap (création du tout premier
 * compte d'un nouvel établissement, où il n'existe pas encore de contexte de requête rattaché
 * à cet établissement) - cf. EtablissementService.creerAvecPremierAdmin.
 *
 * L'isolation en lecture se fait dans chaque service, via SecurityService ou ses requêtes - cf. docs/MULTI_ETABLISSEMENT.md.
 * refuserUnAutreEtablissement ne fait que rattraper un oubli.
 */
@MappedSuperclass
@Getter
@Setter
public abstract class EntiteEtablissement {

    @Column(name = "etablissement_id", nullable = false, updatable = false)
    private UUID etablissementId;

    @PrePersist
    private void renseignerEtablissementSiAbsent() {
        if (etablissementId == null) {
            etablissementId = TenantContext.get();
        }
    }

    /** Dernier filet : même si un service oublie son contrôle, une donnée d'un autre établissement n'est jamais lue. */
    @PostLoad
    private void refuserUnAutreEtablissement() {
        UUID courant = TenantContext.get();
        if (courant != null && etablissementId != null && !courant.equals(etablissementId) && !partagee() && !superAdministrateur()) {
            throw new AccessDeniedException("Cette ressource n'appartient pas à votre établissement.");
        }
    }

    /** Il suit tous les établissements, même si son compte est rattaché à l'un d'eux ; SecurityConfig limite ses adresses. */
    private static boolean superAdministrateur() {
        Authentication connecte = SecurityContextHolder.getContext().getAuthentication();
        return connecte != null && connecte.getAuthorities().stream().anyMatch(a -> "ROLE_SUPER_ADMIN".equals(a.getAuthority()));
    }

    /** Vrai pour ce que deux établissements lisent, ou qui se cherche avant de connaître l'établissement. */
    protected boolean partagee() {
        return false;
    }
}
