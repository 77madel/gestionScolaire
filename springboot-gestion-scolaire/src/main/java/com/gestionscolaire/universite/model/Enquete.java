package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Période où les étudiants donnent leur avis sur leurs cours (EF-ENS-09). */
@Entity
@Table(name = "univ_enquete")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Enquete extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "annee_id", nullable = false, updatable = false)
    private UUID anneeId;

    @Column(nullable = false, length = 100)
    private String titre;

    /** Absente : toutes les formations. */
    @Column(name = "formation_id", updatable = false)
    private UUID formationId;

    /** 1 ou 2 de l'année ; absent : les deux. */
    @Column(updatable = false)
    private Integer semestre;

    @Column(nullable = false, updatable = false)
    private LocalDate debut;

    @Column(nullable = false)
    private LocalDate fin;

    @Column(nullable = false, updatable = false)
    private String questions;

    @Column(nullable = false, updatable = false)
    private int minimum;

    @Column(nullable = false, updatable = false)
    private boolean commentaires;

    /** Arrêtée avant sa fin. */
    @Column(name = "arretee_le")
    private LocalDateTime arreteeLe;

    @Column(name = "annoncee_le")
    private LocalDateTime annonceeLe;

    @Column(name = "rappelee_le")
    private LocalDateTime rappeleeLe;

    /** La liste de ceux qui ont répondu est effacée et les enseignants sont prévenus. */
    @Column(name = "conclue_le")
    private LocalDateTime conclueLe;

    @Column(name = "cree_le", nullable = false, updatable = false)
    private LocalDateTime creeLe;

    public boolean commencee() {
        return !debut.isAfter(LocalDate.now());
    }

    public boolean terminee() {
        return arreteeLe != null || fin.isBefore(LocalDate.now());
    }

    public boolean ouverte() {
        return commencee() && !terminee();
    }

    public List<String> listeQuestions() {
        return List.of(questions.split("\n"));
    }

    /** Un cours de ce semestre d'études, suivi dans cette formation. */
    public boolean concerne(UUID formation, int semestreEtudes) {
        return (formationId == null || formationId.equals(formation)) && (semestre == null || semestre == (semestreEtudes % 2 == 1 ? 1 : 2));
    }
}
