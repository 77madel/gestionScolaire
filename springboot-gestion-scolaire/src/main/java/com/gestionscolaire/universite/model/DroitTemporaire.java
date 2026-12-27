package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

/** Droit ajouté à ceux d'un compte jusqu'à une date, pour un intérim par exemple. */
@Entity
@Table(name = "univ_droit_temporaire")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DroitTemporaire extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "utilisateur_id", nullable = false, updatable = false)
    private UUID utilisateurId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40, updatable = false)
    private Droit droit;

    /** Dernier jour où le droit sert. */
    @Column(name = "jusqu_au", nullable = false)
    private LocalDate jusquAu;

    @Column(nullable = false, length = 200)
    private String motif;
}
