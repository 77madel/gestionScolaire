package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Somme reçue pour une inscription ; une erreur s'annule, elle ne s'efface pas. */
@Entity
@Table(name = "univ_versement")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Versement extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "inscription_id", nullable = false, updatable = false)
    private UUID inscriptionId;

    @Column(nullable = false, updatable = false, length = 20)
    private String numero;

    @Column(nullable = false, updatable = false)
    private long montant;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 15)
    private ModeVersement mode;

    @Column(updatable = false, length = 80)
    private String reference;

    @Column(name = "date_versement", nullable = false, updatable = false)
    private LocalDateTime dateVersement;

    @Column(name = "recu_par_id", updatable = false)
    private UUID recuParId;

    @Column(name = "motif_annulation", length = 500)
    private String motifAnnulation;
}
