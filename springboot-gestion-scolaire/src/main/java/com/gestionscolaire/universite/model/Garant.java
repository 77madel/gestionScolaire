package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/** Compte garant relié à un étudiant (EF-POR-03). Un même compte peut suivre plusieurs étudiants. */
@Entity
@Table(name = "univ_garant")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Garant extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "eleve_id", nullable = false, updatable = false)
    private UUID eleveId;

    @Column(name = "utilisateur_id", nullable = false, updatable = false)
    private UUID utilisateurId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private LienGarant lien;

    /** Accord de l'étudiant, sans effet tant qu'il est mineur : son garant voit alors tout. */
    @Column(nullable = false)
    private boolean resultats;

    @Column(nullable = false)
    private boolean paiements;

    @Column(nullable = false)
    private boolean absences;

    @Column(name = "accord_le")
    private LocalDateTime accordLe;

    /** L'étudiant lui-même, ou la personne qui a reçu son accord écrit. */
    @Column(name = "accord_par_id")
    private UUID accordParId;

    @Column(name = "cree_le", nullable = false, updatable = false)
    private LocalDateTime creeLe;

    public boolean accepte(PartGarant part) {
        return switch (part) {
            case RESULTATS -> resultats;
            case PAIEMENTS -> paiements;
            case ABSENCES -> absences;
        };
    }
}
