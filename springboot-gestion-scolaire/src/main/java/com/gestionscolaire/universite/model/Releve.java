package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Relevé de notes remis (EF-DIP-01, 03 et 04). Son contenu se relit dans le PV. */
@Entity
@Table(name = "univ_releve")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Releve extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "numero", nullable = false, updatable = false, length = 30)
    private String numero;

    /** Tiré au hasard : c'est lui que porte le QR code. */
    @Column(name = "code", nullable = false, updatable = false, length = 14)
    private String code;

    @Column(name = "inscription_id", nullable = false, updatable = false)
    private UUID inscriptionId;

    @Column(name = "pv_id", nullable = false, updatable = false)
    private UUID pvId;

    /** Second semestre, pour un relevé de l'année. */
    @Column(name = "pv2_id", updatable = false)
    private UUID pv2Id;

    @Column(name = "emis_le", nullable = false, updatable = false)
    private LocalDateTime emisLe;

    @Column(name = "emis_par_id", updatable = false)
    private UUID emisParId;
}
