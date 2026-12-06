package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.Sexe;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.StatutScolarite;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Dossier permanent de l'élève.
 */
@Entity
@Table(name = "eleve")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@SQLDelete(sql = "UPDATE eleve SET supprime = true, date_suppression = now() WHERE id = ?")
@SQLRestriction("supprime = false")
public class Eleve extends EntiteSupprimable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false, unique = true, length = 20)
    private String matricule;

    @Column(nullable = false, length = 100)
    private String nom;

    @Column(nullable = false, length = 100)
    private String prenom;

    @Column(name = "date_naissance", nullable = false)
    private LocalDate dateNaissance;

    @Column(name = "lieu_naissance", length = 100)
    private String lieuNaissance;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 5)
    private Sexe sexe;

    @Column(length = 255)
    private String photo;

    @Column(length = 255)
    private String adresse;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut_scolarite", nullable = false, length = 30)
    private StatutScolarite statutScolarite;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut_dossier", nullable = false, length = 20)
    private StatutDossier statutDossier;

    @Column(name = "date_inscription_initiale", nullable = false)
    private LocalDate dateInscriptionInitiale;

    /** Nombre de redoublements validés sur l'ensemble de la scolarité - cf. INS-04/INS-09. */
    @Column(name = "nombre_redoublements", nullable = false)
    @Builder.Default
    private Integer nombreRedoublements = 0;

    /** Compte portail élève, optionnel. */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "utilisateur_id")
    private Utilisateur utilisateur;
}
