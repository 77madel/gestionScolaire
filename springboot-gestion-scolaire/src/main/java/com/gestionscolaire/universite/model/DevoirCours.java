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

/** Travail à remettre avant une date limite (EF-CRS-05). */
@Entity
@Table(name = "univ_devoir")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DevoirCours extends EntiteEtablissement implements ContenuCours {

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

    @Column(nullable = false, length = 150)
    private String titre;

    @Column(length = 3000)
    private String consigne;

    private String fichier;

    @Column(name = "nom_fichier")
    private String nomFichier;

    private Integer poids;

    @Column(name = "publie_le", nullable = false)
    private LocalDateTime publieLe;

    @Column(nullable = false)
    private LocalDateTime limite;

    /** Après la date limite, un dépôt est accepté et marqué en retard. */
    @Column(name = "retard_accepte", nullable = false)
    private boolean retardAccepte;

    @Column(name = "annonce_le")
    private LocalDateTime annonceLe;

    /** Ceux qui n'ont rien remis ont été rappelés, la veille. */
    @Column(name = "rappele_le")
    private LocalDateTime rappeleLe;

    @Column(name = "auteur_id")
    private UUID auteurId;

    @Column(name = "cree_le", nullable = false, updatable = false)
    private LocalDateTime creeLe;

    @Override
    public UUID getSeanceId() {
        return null;
    }
}
