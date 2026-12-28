package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Opération sur le compte d'une inscription : elle s'ajoute et ne s'efface jamais (RG-FIN-04). */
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

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 15)
    private TypeOperation type;

    /** Jour du paiement, qui peut précéder celui de l'enregistrement pour un virement ou un paiement mobile. */
    @Column(name = "date_operation", nullable = false, updatable = false)
    private LocalDate dateOperation;

    /** Versement annulé, ou opération qui a fourni l'avance. */
    @Column(name = "origine_id", updatable = false)
    private UUID origineId;

    @Column(updatable = false, length = 500)
    private String motif;

    @Column(name = "caisse_id", updatable = false)
    private UUID caisseId;

    /** Ouvre la page de vérification du reçu. */
    @Column(nullable = false, updatable = false, length = 14)
    private String code;

    /** Première impression du reçu ; les suivantes portent « duplicata ». */
    @Column(name = "imprime_le")
    private LocalDateTime imprimeLe;

    public long getMontantSigne() {
        return type.getSigne() * montant;
    }
}
