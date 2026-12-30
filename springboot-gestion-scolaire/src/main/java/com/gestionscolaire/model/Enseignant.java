package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.Sexe;
import com.gestionscolaire.model.enums.StatutCompte;
import com.gestionscolaire.model.enums.TypePersonnel;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Fiche du personnel enseignant.
 */
@Entity
@Table(name = "enseignant")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Enseignant extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "utilisateur_id", unique = true)
    private Utilisateur utilisateur;

    @Column(name = "matricule_enseignant", nullable = false, unique = true, length = 20)
    private String matriculeEnseignant;

    @Column(nullable = false, length = 100)
    private String nom;

    @Column(nullable = false, length = 100)
    private String prenom;

    @Column(length = 100)
    private String specialite;

    @Column(length = 20)
    private String telephone;

    @Column(length = 150)
    private String email;

    @Column(name = "date_embauche")
    private LocalDate dateEmbauche;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutCompte statut;

    /** Charge horaire hebdomadaire maximale contractuelle ; null = pas de limite contrôlée - cf. CLS-06. */
    @Column(name = "volume_horaire_max", precision = 4, scale = 1)
    private BigDecimal volumeHoraireMax;

    /** Diplôme le plus élevé. */
    @Column(length = 100)
    private String diplome;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_personnel", nullable = false, length = 20)
    @Builder.Default
    private TypePersonnel typePersonnel = TypePersonnel.PERMANENT;

    /** Demandé par les états du CAP et de l'académie ; vide tant qu'il n'est pas renseigné. */
    @Enumerated(EnumType.STRING)
    @Column(length = 5)
    private Sexe sexe;
}
