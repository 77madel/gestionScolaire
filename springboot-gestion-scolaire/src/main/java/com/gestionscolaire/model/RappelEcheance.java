package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.*;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Rappel déjà envoyé pour une échéance (FRA-08). */
@Entity
@Table(name = "rappel_echeance")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RappelEcheance extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "inscription_id", nullable = false, updatable = false)
    private UUID inscriptionId;

    @Column(name = "date_echeance", nullable = false, updatable = false)
    private LocalDate dateEcheance;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 10)
    private EtapeRappel etape;

    @Column(nullable = false, updatable = false, precision = 10, scale = 2)
    private BigDecimal montant;

    @Column(name = "envoye_le", nullable = false, updatable = false)
    private LocalDateTime envoyeLe;
}
