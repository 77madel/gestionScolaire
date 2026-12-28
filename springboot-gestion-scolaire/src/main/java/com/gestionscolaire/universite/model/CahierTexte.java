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

/** Contenu traité un jour donné, et travail demandé pour une date (EF-CRS-04). */
@Entity
@Table(name = "univ_cahier_texte")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CahierTexte extends EntiteEtablissement implements ContenuCours {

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

    @Column(nullable = false)
    private LocalDate jour;

    @Column(nullable = false, length = 3000)
    private String contenu;

    @Column(length = 2000)
    private String travail;

    @Column(name = "travail_pour")
    private LocalDate travailPour;

    @Column(name = "auteur_id")
    private UUID auteurId;

    @Column(name = "cree_le", nullable = false, updatable = false)
    private LocalDateTime creeLe;
}
