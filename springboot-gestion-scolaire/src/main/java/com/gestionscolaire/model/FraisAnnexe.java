package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.*;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Tenue, examens, cotisation APE ou autre frais d'un tarif. Sans date, il est dû à l'inscription. */
@Entity
@Table(name = "frais_annexe")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FraisAnnexe extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "grille_id", nullable = false, updatable = false)
    private UUID grilleId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TypePaiement type;

    @Column(nullable = false, length = 100)
    private String libelle;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal montant;

    @Column(name = "date_echeance")
    private LocalDate dateEcheance;
}
