package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** Membre d'un jury de soutenance. */
@Entity
@Table(name = "univ_soutenance_membre")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MembreSoutenance extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "memoire_id", nullable = false, updatable = false)
    private UUID memoireId;

    @Column(nullable = false, updatable = false)
    private int position;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 12)
    private FonctionJury fonction;

    @Column(name = "enseignant_id", updatable = false)
    private UUID enseignantId;

    /** Personne extérieure à l'université. */
    @Column(updatable = false, length = 150)
    private String nom;
}
