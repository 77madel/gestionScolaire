package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Appareil qui encaisse sans réseau, avec sa propre série de reçus. */
@Entity
@Table(name = "poste_caisse")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PosteCaisse extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    /** Tiré au hasard par l'appareil. */
    @Column(nullable = false, updatable = false)
    private UUID appareil;

    @Column(nullable = false, updatable = false, length = 3)
    private String serie;

    @Column(nullable = false, length = 100)
    private String nom;

    /** Plus grand numéro reçu de cet appareil. */
    @Column(nullable = false)
    private int dernier;

    @Column(name = "cree_par_id", updatable = false)
    private UUID creeParId;

    @Column(name = "cree_le", nullable = false, updatable = false)
    private LocalDateTime creeLe;
}
