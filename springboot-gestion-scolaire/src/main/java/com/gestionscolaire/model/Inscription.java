package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.TypeInscription;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Inscription d'un élève dans une classe pour une année scolaire donnée.
 * Contrainte : un élève ne peut avoir qu'une inscription active par année scolaire
 * (index unique combiné eleve_id + annee_scolaire_id géré au niveau de la migration SQL).
 */
@Entity
@Table(name = "inscription")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Inscription extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "eleve_id", nullable = false)
    private Eleve eleve;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "classe_id", nullable = false)
    private Classe classe;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "annee_scolaire_id", nullable = false)
    private AnneeScolaire anneeScolaire;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TypeInscription type;

    @Column(name = "date_inscription", nullable = false)
    private LocalDate dateInscription;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutDossier statut;

    @Column(name = "pieces_justificatives", length = 255)
    private String piecesJustificatives;

    @Column(name = "frais_payes")
    private Boolean fraisPayes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private com.gestionscolaire.model.enums.OrigineInscription origine = com.gestionscolaire.model.enums.OrigineInscription.FAMILLE;

    @Enumerated(EnumType.STRING)
    @Column(name = "canal_saisie", nullable = false, length = 15)
    @Builder.Default
    private com.gestionscolaire.model.enums.CanalSaisie canalSaisie = com.gestionscolaire.model.enums.CanalSaisie.SECRETARIAT;

    @Column(name = "etablissement_origine", length = 150)
    private String etablissementOrigine;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "saisi_par_id")
    private Utilisateur saisiPar;

    /** Entrée dans la file « Inscriptions à valider ». */
    @Column(name = "soumis_le")
    private java.time.LocalDateTime soumisLe;

    /** Rappel envoyé à la direction pour cette attente. */
    @Column(name = "rappel_validation_le")
    private java.time.LocalDateTime rappelValidationLe;

    @Column(name = "decide_par_id")
    private UUID decideParId;

    @Column(name = "decide_le")
    private java.time.LocalDateTime decideLe;

    /** Fin de l'accueil à titre provisoire. */
    @Column(name = "provisoire_jusqu_au")
    private LocalDate provisoireJusquAu;

    /** Rappels déjà envoyés à la famille pour les pièces manquantes. */
    @Column(name = "nombre_relances", nullable = false)
    @Builder.Default
    private Integer nombreRelances = 0;

    @Column(name = "derniere_relance_le")
    private LocalDate derniereRelanceLe;

    /** Plus de rappel d'échéance à cette famille : la direction s'est entendue avec elle (AUT-09). */
    @Column(name = "rappels_paiement_suspendus", nullable = false)
    @Builder.Default
    private boolean rappelsPaiementSuspendus = false;

    /** Motif renseigné quand le dossier est marqué INCOMPLET ou REJETE - cf. INS-06. */
    @Column(name = "motif_statut", length = 255)
    private String motifStatut;

    /** La famille a été prévenue de cette réinscription, préparée par l'école. */
    @Column(name = "reinscription_annoncee_le")
    private java.time.LocalDateTime reinscriptionAnnonceeLe;
}
