package com.gestionscolaire.model;

import com.gestionscolaire.security.TenantContext;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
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
 * L'isolation en lecture (un établissement ne doit jamais voir les données d'un autre) n'est PAS
 * automatique ici : elle est appliquée au cas par cas, module par module, via SecurityService -
 * cf. docs/MULTI_ETABLISSEMENT.md pour l'état d'avancement.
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
}
