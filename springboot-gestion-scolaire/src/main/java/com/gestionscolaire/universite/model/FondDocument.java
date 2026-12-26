package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** Maquette importée : le fond sur lequel les textes d'un document sont écrits. Elle ne change jamais ; une nouvelle version est un autre fond. */
@Entity
@Table(name = "univ_fond_document")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FondDocument extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "nom", nullable = false, updatable = false, length = 200)
    private String nom;

    /** Taille de la page, en millimètres. */
    @Column(name = "largeur", nullable = false, updatable = false, precision = 6, scale = 1)
    private BigDecimal largeur;

    @Column(name = "hauteur", nullable = false, updatable = false, precision = 6, scale = 1)
    private BigDecimal hauteur;

    /** PDF d'une seule page, sans script ni pièce jointe. */
    @Column(name = "pdf", nullable = false, updatable = false)
    private byte[] pdf;

    /** La même page en PNG, pour placer les textes à l'écran. */
    @Column(name = "image", nullable = false, updatable = false)
    private byte[] image;

    @Column(name = "depose_par_id", updatable = false)
    private UUID deposeParId;

    @Column(name = "depose_le", nullable = false, updatable = false)
    private LocalDateTime deposeLe;
}
