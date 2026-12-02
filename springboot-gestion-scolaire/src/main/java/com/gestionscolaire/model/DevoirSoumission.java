package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.StatutSoumission;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** Réponse d'un élève à un Devoir (un seul enregistrement par élève/devoir), puis sa correction. */
@Entity
@Table(name = "devoir_soumission")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DevoirSoumission extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "devoir_id", nullable = false)
    private Devoir devoir;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "eleve_id", nullable = false)
    private Eleve eleve;

    @Column(name = "date_soumission", nullable = false)
    @Builder.Default
    private LocalDateTime dateSoumission = LocalDateTime.now();

    @Column(name = "fichier_reponse", nullable = false, length = 500)
    private String fichierReponse;

    @Column(name = "nom_fichier_reponse", length = 255)
    private String nomFichierReponse;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private StatutSoumission statut = StatutSoumission.SOUMIS;

    @Column(precision = 5, scale = 2)
    private BigDecimal note;

    @Column(columnDefinition = "TEXT")
    private String appreciation;

    @Column(name = "fichier_corrige", length = 500)
    private String fichierCorrige;

    @Column(name = "nom_fichier_corrige", length = 255)
    private String nomFichierCorrige;

    @Column(name = "date_correction")
    private LocalDateTime dateCorrection;
}
