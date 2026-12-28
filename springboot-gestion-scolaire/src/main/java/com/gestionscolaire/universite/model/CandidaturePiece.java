package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** Pièce numérisée déposée par un candidat. */
@Entity
@Table(name = "univ_candidature_piece")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CandidaturePiece extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "candidature_id", nullable = false, updatable = false)
    private UUID candidatureId;

    @Column(name = "piece_id", nullable = false, updatable = false)
    private UUID pieceId;

    @Column(nullable = false, length = 255)
    private String fichier;

    @Column(name = "nom_fichier", nullable = false, length = 255)
    private String nomFichier;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EtatPiece etat;

    @Column(length = 500)
    private String motif;
}
