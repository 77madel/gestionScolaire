package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Journée d'un caissier ; fermée, elle ne change plus (EF-FIN-09, RG-FIN-07). */
@Entity
@Table(name = "univ_caisse")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Caisse extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "caissier_id", updatable = false)
    private UUID caissierId;

    @Column(nullable = false, updatable = false)
    private LocalDate jour;

    /** Espèces déjà dans la caisse à l'ouverture. */
    @Column(nullable = false, updatable = false)
    private long fond;

    @Column(name = "ouverte_le", nullable = false, updatable = false)
    private LocalDateTime ouverteLe;

    @Column(name = "fermee_le")
    private LocalDateTime fermeeLe;

    @Column(name = "fermee_par_id")
    private UUID fermeeParId;

    /** Fond et espèces reçues, moins les annulations ; figé à la fermeture. */
    @Column
    private Long attendu;

    /** Espèces comptées à la fermeture. */
    @Column
    private Long compte;

    /** Exigée s'il y a un écart. */
    @Column(length = 500)
    private String explication;
}
