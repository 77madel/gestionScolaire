package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.*;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Espèces reçues par une personne en une journée : comptées par elle, puis contrôlées par une autre (FRA-06). */
@Entity
@Table(name = "caisse_journee")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CaisseJournee extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "caissier_id", nullable = false, updatable = false)
    private Utilisateur caissier;

    @Column(nullable = false, updatable = false)
    private LocalDate jour;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatutCaisse statut;

    /** Total des espèces, figé au comptage. */
    @Column(precision = 12, scale = 2)
    private BigDecimal attendu;

    @Column(precision = 12, scale = 2)
    private BigDecimal compte;

    /** Exigée s'il y a un écart. */
    @Column(length = 300)
    private String justification;

    @Column(name = "comptee_le")
    private LocalDateTime compteeLe;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "validee_par_id")
    private Utilisateur valideePar;

    @Column(name = "validee_le")
    private LocalDateTime valideeLe;

    /** Pourquoi il faut recompter. */
    @Column(name = "motif_renvoi", length = 300)
    private String motifRenvoi;
}
