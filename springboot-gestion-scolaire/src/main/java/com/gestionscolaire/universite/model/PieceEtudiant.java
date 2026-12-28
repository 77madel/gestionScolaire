package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Pièce numérisée au dossier d'un étudiant, avec sa fin de validité (EF-DOS-08). */
@Entity
@Table(name = "univ_piece_etudiant")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PieceEtudiant extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "eleve_id", nullable = false, updatable = false)
    private UUID eleveId;

    @Column(nullable = false, updatable = false, length = 100)
    private String libelle;

    @Column(nullable = false, updatable = false)
    private String fichier;

    @Column(name = "nom_fichier", nullable = false, updatable = false)
    private String nomFichier;

    /** Null : la pièce n'expire pas. */
    @Column(name = "valable_jusqu_au")
    private LocalDate valableJusquAu;

    @Column(name = "deposee_le", nullable = false, updatable = false)
    private LocalDateTime deposeeLe;

    @Column(name = "deposee_par_id", updatable = false)
    private UUID deposeeParId;

    /** Une pièce plus récente du même nom a pris sa place : elle ne se signale plus. */
    @Column(name = "remplacee_le")
    private LocalDateTime remplaceeLe;

    @Column(name = "rappelee_le")
    private LocalDateTime rappeleeLe;
}
