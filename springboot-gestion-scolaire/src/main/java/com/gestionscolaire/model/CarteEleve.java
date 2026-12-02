package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.StatutCarte;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Carte scolaire générée pour un élève (une ligne par version/duplicata).
 */
@Entity
@Table(name = "carte_eleve")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CarteEleve extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "eleve_id", nullable = false)
    private Eleve eleve;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "annee_scolaire_id", nullable = false)
    private AnneeScolaire anneeScolaire;

    @Column(name = "numero_version", nullable = false)
    @Builder.Default
    private Integer numeroVersion = 1;

    /** Contenu encodé dans le QR code (matricule de l'élève). */
    @Column(name = "qr_code_valeur", nullable = false, length = 100)
    private String qrCodeValeur;

    @Column(name = "date_edition", nullable = false)
    private LocalDate dateEdition;

    @Column(name = "date_validite", nullable = false)
    private LocalDate dateValidite;

    @Column(name = "fichier_pdf", length = 255)
    private String fichierPdf;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutCarte statut;
}
