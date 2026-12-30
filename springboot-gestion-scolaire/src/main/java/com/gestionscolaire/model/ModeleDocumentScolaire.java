package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.TypeDocumentScolaire;
import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;
import java.util.UUID;

/** Titre et texte d'un document, réécrits par l'école ; sans ligne, le modèle de départ s'applique. */
@Entity
@Table(name = "modele_document")
@IdClass(ModeleDocumentScolaire.Cle.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ModeleDocumentScolaire {

    @Id
    @Column(name = "etablissement_id", updatable = false, nullable = false)
    private UUID etablissementId;

    @Id
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TypeDocumentScolaire type;

    @Column(nullable = false, length = 100)
    private String titre;

    @Column(nullable = false, length = 3000)
    private String texte;

    public record Cle(UUID etablissementId, TypeDocumentScolaire type) implements Serializable {
    }
}
