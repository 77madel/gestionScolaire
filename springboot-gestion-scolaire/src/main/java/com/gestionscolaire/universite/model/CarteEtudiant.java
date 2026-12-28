package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Carte éditée pour une inscription validée. Son code, dans le QR code, donne l'état réel de l'inscription (EF-DOS-03). */
@Entity
@Table(name = "univ_carte")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CarteEtudiant extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "inscription_id", nullable = false, updatable = false)
    private UUID inscriptionId;

    @Column(nullable = false, updatable = false)
    private int version;

    @Column(nullable = false, updatable = false, length = 20)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EtatCarte etat;

    /** Informations imprimées, pour savoir si elles ont changé depuis (PR-11). */
    @Column(nullable = false, updatable = false, columnDefinition = "TEXT")
    private String contenu;

    @Column(name = "editee_le", nullable = false, updatable = false)
    private LocalDateTime editeeLe;

    @Column(name = "editee_par_id", updatable = false)
    private UUID editeeParId;
}
