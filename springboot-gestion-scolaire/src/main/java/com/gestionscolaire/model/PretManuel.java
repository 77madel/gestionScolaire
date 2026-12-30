package com.gestionscolaire.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

/** Manuel prêté à un élève (VIE-06). */
@Entity
@Table(name = "pret_manuel")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PretManuel extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "eleve_id", nullable = false)
    private Eleve eleve;

    @Column(nullable = false, length = 150)
    private String titre;

    @Column(name = "numero_exemplaire", nullable = false, length = 30)
    private String numeroExemplaire;

    @Column(name = "date_pret", nullable = false)
    private LocalDate datePret;

    @Column(name = "retour_prevu")
    private LocalDate retourPrevu;

    @Column(name = "date_retour")
    private LocalDate dateRetour;

    @Column(name = "etat_retour", length = 100)
    private String etatRetour;
}
