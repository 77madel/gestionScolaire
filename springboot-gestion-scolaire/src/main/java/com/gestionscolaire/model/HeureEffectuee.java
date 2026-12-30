package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.StatutHeure;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

/** Cours vraiment fait par un enseignant (PER-02). Des classes réunies ne comptent qu'une fois. */
@Entity
@Table(name = "heure_effectuee")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HeureEffectuee extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "enseignant_id", nullable = false)
    private Enseignant enseignant;

    /** L'appel qui prouve le cours ; vide pour une heure ajoutée à la main. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "appel_id")
    private AppelClasse appel;

    @Column(name = "date_cours", nullable = false)
    private LocalDate dateCours;

    @Column(name = "heure_debut", nullable = false)
    private LocalTime heureDebut;

    @Column(name = "heure_fin", nullable = false)
    private LocalTime heureFin;

    @Column(name = "duree_heures", nullable = false, precision = 4, scale = 2)
    private BigDecimal dureeHeures;

    /** Classe et matière, telles qu'elles étaient ce jour-là. */
    @Column(nullable = false)
    private String cours;

    @Column(nullable = false)
    private boolean remplacement;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    @Builder.Default
    private StatutHeure statut = StatutHeure.A_VALIDER;

    /** Pourquoi elle est ajoutée, contestée ou écartée. */
    private String motif;

    @Column(nullable = false)
    private boolean ajoutee;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "decidee_par_id")
    private Utilisateur decideePar;

    @Column(name = "decidee_le")
    private LocalDateTime decideeLe;
}
