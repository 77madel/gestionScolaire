package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/** Mémoire, projet ou rapport de stage d'un étudiant, du thème à l'archivage (EF-STG-02 à 09). */
@Entity
@Table(name = "univ_memoire")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Memoire extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "inscription_id", nullable = false, updatable = false)
    private UUID inscriptionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private GenreMemoire genre;

    @Column(nullable = false, length = 300)
    private String theme;

    @Column(nullable = false, length = 3000)
    private String resume;

    @Column(name = "directeur_souhaite_id")
    private UUID directeurSouhaiteId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatutMemoire statut;

    @Column(name = "propose_le", nullable = false)
    private LocalDateTime proposeLe;

    @Column(name = "decision_motif", length = 500)
    private String decisionMotif;

    @Column(name = "decide_le")
    private LocalDateTime decideLe;

    @Column(name = "decide_par_id")
    private UUID decideParId;

    /** Cours qui reçoit la note de la soutenance. */
    @Column(name = "ec_id")
    private UUID ecId;

    @Column(name = "directeur_id")
    private UUID directeurId;

    @Column(name = "avis_favorable")
    private Boolean avisFavorable;

    @Column(name = "avis_commentaire", length = 1000)
    private String avisCommentaire;

    /** Version du manuscrit que le directeur a lue. */
    @Column(name = "avis_version")
    private Integer avisVersion;

    @Column(name = "avis_le")
    private LocalDateTime avisLe;

    @Column(name = "autorise_le")
    private LocalDateTime autoriseLe;

    @Column(name = "autorise_par_id")
    private UUID autoriseParId;

    /** Motif de la direction quand une condition n'était pas remplie. */
    @Column(length = 500)
    private String derogation;

    @Enumerated(EnumType.STRING)
    @Column(length = 15)
    private Diffusion diffusion;

    @Column(name = "accord_le")
    private LocalDateTime accordLe;

    @Column(name = "transmis_le")
    private LocalDateTime transmisLe;

    @Column(name = "transmis_par_id")
    private UUID transmisParId;
}
