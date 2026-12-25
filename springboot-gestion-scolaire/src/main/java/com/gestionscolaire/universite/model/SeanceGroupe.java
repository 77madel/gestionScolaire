package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Groupe attendu à une séance. Le créneau est recopié de la séance ; la base le tient à jour. */
@Entity
@Table(name = "univ_seance_groupe")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SeanceGroupe extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "seance_id", nullable = false, updatable = false)
    private UUID seanceId;

    @Column(name = "groupe_id", nullable = false, updatable = false)
    private UUID groupeId;

    @Column(nullable = false, updatable = false)
    private LocalDateTime debut;

    @Column(nullable = false, updatable = false)
    private LocalDateTime fin;

    @Column(nullable = false, updatable = false)
    private boolean occupe;
}
