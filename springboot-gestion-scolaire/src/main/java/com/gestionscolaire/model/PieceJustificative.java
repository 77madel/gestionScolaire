package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.TypePieceJustificative;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Document justificatif (extrait de naissance, bulletin antérieur, certificat de scolarité...) d'une inscription. */
@Entity
@Table(name = "piece_justificative")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PieceJustificative extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inscription_id", nullable = false)
    private Inscription inscription;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TypePieceJustificative type;

    @Column(name = "nom_fichier_original", nullable = false, length = 255)
    private String nomFichierOriginal;

    @Column(name = "chemin_fichier", nullable = false, length = 255)
    private String cheminFichier;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    @Builder.Default
    private com.gestionscolaire.model.enums.StatutPiece statut = com.gestionscolaire.model.enums.StatutPiece.RECUE;

    @Column(name = "motif_refus", length = 255)
    private String motifRefus;

    @Column(name = "date_ajout", nullable = false)
    @Builder.Default
    private LocalDateTime dateAjout = LocalDateTime.now();
}
