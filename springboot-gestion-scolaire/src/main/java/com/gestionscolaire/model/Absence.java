package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.DemiJournee;
import com.gestionscolaire.model.enums.StatutJustification;
import com.gestionscolaire.model.enums.TypeAbsence;
import com.gestionscolaire.model.enums.TypeMotifAbsence;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Absence/retard d'un élève, ou modification ponctuelle de l'emploi du temps concernant
 * un enseignant (absence, remplacement, déplacement de cours) - cf. EDT-06. Selon le type :
 * - ABSENCE/RETARD : eleve renseigné, enseignant/enseignantRemplacant/nouvelle* non utilisés ;
 * - ABSENCE_ENSEIGNANT : enseignant renseigné (eleve nul), creneau+date = occurrence concernée ;
 * - REMPLACEMENT : comme ABSENCE_ENSEIGNANT + enseignantRemplacant renseigné ;
 * - DEPLACEMENT : eleve/enseignant nuls, creneau+date = occurrence d'origine déplacée vers
 *   nouvelleDate/nouvelHeureDebut/nouvelHeureFin/nouvelleSalle.
 */
@Entity
@Table(name = "absence")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Absence extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "eleve_id")
    private Eleve eleve;

    /** Créneau concerné ; nul si absence élève sur la journée entière. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "creneau_id")
    private CreneauEdt creneau;

    @Column(nullable = false)
    private LocalDate date;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TypeAbsence type;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut_justification", length = 20)
    private StatutJustification statutJustification;

    @Column(length = 255)
    private String motif;

    /** Catégorie du motif (maladie, autorisation, sans motif) - cf. ABS-04. */
    @Enumerated(EnumType.STRING)
    @Column(name = "type_motif", length = 20)
    private TypeMotifAbsence typeMotif;

    /** Chemin relatif (sous app.storage.dir) de la pièce jointe justificative - cf. ABS-04. */
    @Column(name = "document_justificatif", length = 255)
    private String documentJustificatif;

    /** Nom de fichier original de la pièce jointe, pour l'affichage/le téléchargement - cf. ABS-04. */
    @Column(name = "nom_fichier_justificatif", length = 255)
    private String nomFichierJustificatif;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "saisi_par_utilisateur_id", nullable = false)
    private Utilisateur saisiPar;

    @Column(name = "date_saisie", nullable = false)
    private LocalDateTime dateSaisie;

    /** Enseignant absent sur le créneau/date - cf. EDT-06 (type ABSENCE_ENSEIGNANT/REMPLACEMENT). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "enseignant_id")
    private Enseignant enseignant;

    /** Enseignant remplaçant affecté - cf. EDT-06 (type REMPLACEMENT). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "enseignant_remplacant_id")
    private Enseignant enseignantRemplacant;

    /** Nouvelle date/heure/salle du cours déplacé - cf. EDT-06 (type DEPLACEMENT). */
    @Column(name = "nouvelle_date")
    private LocalDate nouvelleDate;

    @Column(name = "nouvelle_heure_debut")
    private LocalTime nouvelHeureDebut;

    @Column(name = "nouvelle_heure_fin")
    private LocalTime nouvelHeureFin;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "nouvelle_salle_id")
    private Salle nouvelleSalle;

    /** Appel d'origine ; vide si l'absence a été saisie après coup. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "appel_id")
    private AppelClasse appel;

    /** Vide : toute la journée. */
    @Enumerated(EnumType.STRING)
    @Column(name = "demi_journee", length = 10)
    private DemiJournee demiJournee;

    @Column(name = "minutes_retard")
    private Integer minutesRetard;

    /** Qui a accepté le justificatif (règle 10). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "justifie_par_id")
    private Utilisateur justifiePar;

    @Column(name = "justifie_le")
    private LocalDateTime justifieLe;

    /** Envoi du justificatif par la famille. */
    @Column(name = "justificatif_recu_le")
    private LocalDateTime justificatifRecuLe;
}
