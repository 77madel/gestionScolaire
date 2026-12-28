package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Inscription administrative d'un étudiant dans une formation pour une année. */
@Entity
@Table(name = "univ_inscription")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InscriptionUniversitaire extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "annee_id", nullable = false, updatable = false)
    private UUID anneeId;

    @Column(name = "formation_id", nullable = false, updatable = false)
    private UUID formationId;

    @Column(name = "maquette_id", nullable = false, updatable = false)
    private UUID maquetteId;

    @Column(name = "eleve_id", nullable = false, updatable = false)
    private UUID eleveId;

    @Column(name = "candidature_id", updatable = false)
    private UUID candidatureId;

    @Column(nullable = false, updatable = false)
    private int niveau;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 15)
    private TypeInscriptionUniversitaire type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private StatutInscription statut;

    @Column(name = "date_inscription", nullable = false, updatable = false)
    private LocalDate dateInscription;

    /** Décision qui autorise le passage, le redoublement, l'équivalence ou la reprise. */
    @Column(updatable = false, length = 500)
    private String justification;

    /** Statut qui désigne la ligne de la grille, dont le montant et le minimum sont recopiés ici. */
    @Column(name = "statut_tarif", nullable = false, length = 60)
    @Builder.Default
    private String statutTarif = Tarif.NORMAL;

    @Column(nullable = false)
    private long montant;

    @Column(nullable = false)
    private long minimum;

    @Column(name = "derogation_motif", length = 500)
    private String derogationMotif;

    @Column(name = "derogation_echeance")
    private LocalDate derogationEcheance;

    @Column(name = "derogation_par_id")
    private UUID derogationParId;

    /** Autorisation de suivre une UE sans l'un de ses prérequis. */
    @Column(name = "prerequis_motif", length = 500)
    private String prerequisMotif;

    @Column(name = "prerequis_le")
    private LocalDateTime prerequisLe;

    @Column(name = "prerequis_par_id")
    private UUID prerequisParId;

    @Column(name = "validee_par_id")
    private UUID valideeParId;

    @Column(name = "validee_le")
    private LocalDateTime valideeLe;

    @Column(name = "motif_annulation", length = 500)
    private String motifAnnulation;

    /** Import qui a créé cette inscription, null pour une saisie. */
    @Column(name = "import_id")
    private UUID importId;

    /** Cet import a aussi créé le dossier de l'étudiant. */
    @Column(name = "eleve_cree", nullable = false)
    private boolean eleveCree;
}
