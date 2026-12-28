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
import java.util.UUID;

/** Sanction disciplinaire ou décision du conseil (EF-DOS-07). Une sanction annulée reste au dossier, avec son motif. */
@Entity
@Table(name = "univ_sanction")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Sanction extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "eleve_id", nullable = false, updatable = false)
    private UUID eleveId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 25)
    private TypeSanction type;

    /** Seulement pour AUTRE. */
    @Column(name = "precision_type", updatable = false, length = 100)
    private String precisionType;

    /** Qui a décidé : conseil de discipline, direction... */
    @Column(nullable = false, updatable = false, length = 100)
    private String instance;

    @Column(name = "decidee_le", nullable = false, updatable = false)
    private LocalDate decideeLe;

    @Column(nullable = false, updatable = false, length = 1000)
    private String faits;

    @Column(nullable = false, updatable = false, length = 1000)
    private String decision;

    @Column(updatable = false)
    private LocalDate debut;

    @Column(updatable = false)
    private LocalDate fin;

    private String fichier;

    @Column(name = "nom_fichier")
    private String nomFichier;

    @Column(name = "saisie_le", nullable = false, updatable = false)
    private LocalDateTime saisieLe;

    @Column(name = "saisie_par_id", updatable = false)
    private UUID saisieParId;

    @Column(name = "annulee_le")
    private LocalDateTime annuleeLe;

    @Column(name = "annulee_par_id")
    private UUID annuleeParId;

    @Column(name = "annulation_motif", length = 500)
    private String annulationMotif;
}
