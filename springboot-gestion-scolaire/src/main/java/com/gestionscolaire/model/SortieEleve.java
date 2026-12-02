package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.MotifSortie;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Détail d'une sortie définitive de l'établissement.
 */
@Entity
@Table(name = "sortie_eleve")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SortieEleve extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "eleve_id", nullable = false, unique = true)
    private Eleve eleve;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MotifSortie motif;

    @Column(name = "date_sortie", nullable = false)
    private LocalDate dateSortie;

    @Column(name = "document_justificatif", length = 255)
    private String documentJustificatif;

    @Column(name = "nom_fichier_original", length = 255)
    private String nomFichierOriginal;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "valide_par_utilisateur_id")
    private Utilisateur validePar;
}
