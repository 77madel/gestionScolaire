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

/** Document ou lien mis à la disposition des étudiants d'un cours (EF-CRS-01). */
@Entity
@Table(name = "univ_support")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportCours extends EntiteEtablissement implements ContenuCours {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "annee_id", nullable = false, updatable = false)
    private UUID anneeId;

    @Column(name = "ec_code", nullable = false, updatable = false, length = 20)
    private String ecCode;

    @Column(name = "groupe_id")
    private UUID groupeId;

    @Column(name = "seance_id")
    private UUID seanceId;

    @Column(nullable = false, length = 150)
    private String titre;

    @Column(length = 1000)
    private String description;

    @Column(length = 500)
    private String lien;

    private String fichier;

    @Column(name = "nom_fichier")
    private String nomFichier;

    /** En octets, après compression (EF-CRS-06). */
    private Integer poids;

    /** Masqué aux étudiants jusque-là (EF-CRS-03). */
    @Column(name = "publie_le", nullable = false)
    private LocalDateTime publieLe;

    /** Les étudiants ont été prévenus. */
    @Column(name = "annonce_le")
    private LocalDateTime annonceLe;

    @Column(name = "auteur_id")
    private UUID auteurId;

    @Column(name = "cree_le", nullable = false, updatable = false)
    private LocalDateTime creeLe;
}
