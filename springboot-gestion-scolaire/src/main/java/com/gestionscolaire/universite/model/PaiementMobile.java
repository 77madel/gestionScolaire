package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Ligne d'un relevé de l'opérateur mobile (EF-FIN-10). */
@Entity
@Table(name = "univ_paiement_mobile")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaiementMobile extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 10)
    private CanalReleve canal;

    @Column(nullable = false, updatable = false, length = 80)
    private String reference;

    @Column(nullable = false, updatable = false)
    private long montant;

    @Column(nullable = false, updatable = false)
    private LocalDate jour;

    @Column(updatable = false, length = 30)
    private String telephone;

    @Column(updatable = false, length = 20)
    private String matricule;

    /** Motif du virement, tel que la banque l'écrit. */
    @Column(updatable = false, length = 200)
    private String libelle;

    @Column(name = "importe_le", nullable = false, updatable = false)
    private LocalDateTime importeLe;

    /** Renseigné si ce paiement ne concerne pas les frais d'un étudiant. */
    @Column(name = "motif_ecart", length = 500)
    private String motifEcart;
}
