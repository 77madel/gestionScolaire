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

/** Version du manuscrit, datée et conservée (EF-STG-05). */
@Entity
@Table(name = "univ_memoire_version")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VersionMemoire extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "memoire_id", nullable = false, updatable = false)
    private UUID memoireId;

    @Column(nullable = false, updatable = false)
    private int numero;

    @Column(nullable = false, updatable = false, length = 255)
    private String fichier;

    @Column(name = "nom_fichier", nullable = false, updatable = false, length = 255)
    private String nomFichier;

    @Column(updatable = false, length = 500)
    private String commentaire;

    @Column(name = "deposee_le", nullable = false, updatable = false)
    private LocalDateTime deposeeLe;

    /** Déposée après la soutenance, avec les corrections du jury. */
    @Column(nullable = false, updatable = false)
    private boolean finale;
}
