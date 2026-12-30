package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** En-tête, signature et cachet des documents d'une école (DOC-03). */
@Entity
@Table(name = "reglage_document")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReglageDocument {

    /** Une seule ligne par école : elle porte son identifiant. */
    @Id
    @Column(name = "etablissement_id", updatable = false, nullable = false)
    private UUID etablissementId;

    /** Une ligne par mention : ministère, académie, centre d'animation pédagogique. */
    @Column(name = "en_tete", length = 600)
    private String enTete;

    @Column(length = 100)
    private String ville;

    @Column(length = 150)
    private String signataire;

    @Column(name = "fonction_signataire", length = 100)
    private String fonctionSignataire;

    private byte[] signature;

    private byte[] cachet;

    /** Les familles retrouvent dans leur espace les documents délivrés pour leur enfant. */
    @Column(name = "visible_familles", nullable = false)
    @Builder.Default
    private boolean visibleFamilles = true;
}
