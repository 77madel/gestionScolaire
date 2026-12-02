package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Lettre d'avertissement pour absences répétées, adressée aux parents/tuteurs,
 * archivée avec son PDF et le texte réellement envoyé (éventuellement édité à
 * partir du modèle de l'établissement) - cf. ABS-08.
 */
@Entity
@Table(name = "lettre_avertissement")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LettreAvertissement extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "eleve_id", nullable = false)
    private Eleve eleve;

    /** Classe de l'élève au moment de la génération (peut devenir nulle si la classe est supprimée ensuite). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "classe_id")
    private Classe classe;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "date_fin", nullable = false)
    private LocalDate dateFin;

    /** Compteurs au moment de la génération (snapshot, ne varient pas si l'absence est justifiée après coup). */
    @Column(name = "absences_non_justifiees", nullable = false)
    private long absencesNonJustifiees;

    @Column(name = "retards_non_justifies", nullable = false)
    private long retardsNonJustifies;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String contenu;

    /** Chemin relatif (sous app.storage.dir) du PDF généré. */
    @Column(name = "chemin_pdf", nullable = false, length = 255)
    private String cheminPdf;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "saisi_par_utilisateur_id", nullable = false)
    private Utilisateur saisiPar;

    @Column(name = "date_generation", nullable = false)
    private LocalDateTime dateGeneration;
}
