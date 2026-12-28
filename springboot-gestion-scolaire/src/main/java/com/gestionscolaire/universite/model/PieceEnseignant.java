package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/** Document déposé au dossier d'un enseignant. */
@Entity
@Table(name = "univ_piece_enseignant")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PieceEnseignant extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "enseignant_id", nullable = false, updatable = false)
    private UUID enseignantId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 15)
    private TypePieceEnseignant type;

    @Column(nullable = false)
    private String fichier;

    @Column(name = "nom_fichier", nullable = false)
    private String nomFichier;

    @Column(name = "deposee_le", nullable = false)
    private LocalDateTime deposeeLe;
}
