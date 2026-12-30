package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.*;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Réduction d'un frais, ou part prise en charge par un organisme (FRA-03, FRA-11). Elle ne compte qu'une fois accordée par la direction. */
@Entity
@Table(name = "remise_scolarite")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RemiseScolarite extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inscription_id", nullable = false, updatable = false)
    private Inscription inscription;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private TypeRemise type;

    /** Frais concerné. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 30)
    private TypePaiement frais;

    @Column(nullable = false, updatable = false, precision = 10, scale = 2)
    private BigDecimal montant;

    /** Qui paie à la place de la famille. */
    @Column(length = 150, updatable = false)
    private String organisme;

    @Column(nullable = false, updatable = false, length = 300)
    private String motif;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutRemiseScolarite statut;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "demande_par_id", updatable = false)
    private Utilisateur demandePar;

    @Column(name = "demande_le", nullable = false, updatable = false)
    private LocalDateTime demandeLe;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "decide_par_id")
    private Utilisateur decidePar;

    @Column(name = "decide_le")
    private LocalDateTime decideLe;

    /** Pourquoi elle est refusée ou retirée. */
    @Column(length = 300)
    private String reponse;
}
