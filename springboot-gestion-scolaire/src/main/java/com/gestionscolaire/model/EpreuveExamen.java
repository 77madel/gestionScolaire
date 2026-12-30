package com.gestionscolaire.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

/** Une épreuve d'un examen blanc ou d'une composition. */
@Entity
@Table(name = "epreuve_examen")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EpreuveExamen extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private SessionExamen session;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "matiere_id", nullable = false)
    private Matiere matiere;

    /** Vide : tous les niveaux de la session. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "niveau_id")
    private Niveau niveau;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "filiere_id")
    private Filiere filiere;

    @Column(nullable = false)
    private LocalDate jour;

    @Column(name = "heure_debut", nullable = false)
    private LocalTime heureDebut;

    @Column(name = "heure_fin", nullable = false)
    private LocalTime heureFin;

    @Column(nullable = false, precision = 4, scale = 1)
    private BigDecimal coefficient;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal bareme;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "correcteur_id")
    private Enseignant correcteur;

    @Column(name = "notes_rendues_le")
    private LocalDateTime notesRenduesLe;

    /** Cette classe passe-t-elle l'épreuve ? */
    public boolean concerne(Classe classe) {
        return (niveau == null || niveau.getId().equals(classe.getNiveau().getId()))
                && (filiere == null || classe.getFiliere() != null && filiere.getId().equals(classe.getFiliere().getId()));
    }

    public boolean chevauche(EpreuveExamen autre) {
        return jour.equals(autre.jour) && heureDebut.isBefore(autre.heureFin) && autre.heureDebut.isBefore(heureFin);
    }
}
