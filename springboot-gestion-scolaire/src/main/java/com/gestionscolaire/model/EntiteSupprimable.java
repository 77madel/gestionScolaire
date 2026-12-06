package com.gestionscolaire.model;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Base commune aux entités à fort enjeu dont la suppression doit être réversible (Élève,
 * Utilisateur, PaiementScolarite, Note, Bulletin - cf. plan "Soft-delete"). Chaque entité
 * concernée porte en plus @SQLDelete (transforme deleteById en UPDATE supprime=true) et
 * @SQLRestriction("supprime = false") (exclut automatiquement les lignes supprimées de toute
 * requête dérivée/JPQL existante, sans modification des finders).
 */
@MappedSuperclass
@Getter
@Setter
public abstract class EntiteSupprimable extends EntiteEtablissement {

    @Column(nullable = false)
    private boolean supprime = false;

    @Column(name = "date_suppression")
    private LocalDateTime dateSuppression;
}
