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

/** Livre que l'on tient en main, reconnu par son code (EF-BIB-01). */
@Entity
@Table(name = "univ_exemplaire")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Exemplaire extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "ouvrage_id", nullable = false, updatable = false)
    private UUID ouvrageId;

    @Column(nullable = false, updatable = false, length = 40)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EtatExemplaire etat;

    @Column(name = "ajoute_le", nullable = false, updatable = false)
    private LocalDateTime ajouteLe;
}
