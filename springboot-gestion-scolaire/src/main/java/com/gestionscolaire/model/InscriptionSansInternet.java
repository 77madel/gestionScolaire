package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Inscription saisie sans réseau : une fiche envoyée deux fois n'est enregistrée qu'une fois. */
@Entity
@Table(name = "inscription_sans_internet")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InscriptionSansInternet extends EntiteEtablissement {

    /** Tiré au hasard par l'appareil. */
    @Id
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "eleve_id", nullable = false, updatable = false)
    private UUID eleveId;

    @Column(name = "inscription_id", nullable = false, updatable = false)
    private UUID inscriptionId;

    @Column(name = "saisi_le", nullable = false, updatable = false)
    private LocalDateTime saisiLe;

    @Column(name = "recu_le", nullable = false, updatable = false)
    private LocalDateTime recuLe;
}
