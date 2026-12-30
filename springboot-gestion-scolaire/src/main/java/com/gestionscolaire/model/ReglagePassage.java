package com.gestionscolaire.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

/** Réglages du passage et de l'orientation. Les seuils de moyenne sont sur l'établissement. */
@Entity
@Table(name = "reglage_passage")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReglagePassage {

    @Id
    @Column(name = "etablissement_id", updatable = false, nullable = false)
    private UUID etablissementId;

    /** À partir de ce nombre de redoublements, le conseil est prévenu. Jamais une exclusion proposée. */
    @Column(name = "redoublements_max", nullable = false)
    @Builder.Default
    private int redoublementsMax = 2;

    @Column(name = "voeux_max", nullable = false)
    @Builder.Default
    private int voeuxMax = 3;

    /** Dernier jour où les familles écrivent leurs vœux ; vide : l'école les saisit elle-même. */
    @Column(name = "voeux_jusqu_au")
    private LocalDate voeuxJusquAu;

    public boolean voeuxOuverts() {
        return voeuxJusquAu != null && !LocalDate.now().isAfter(voeuxJusquAu);
    }
}
