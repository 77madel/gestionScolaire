package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.SituationAncien;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

/** Ce que devient un ancien élève. La fiche n'existe qu'avec son accord (EXA-08). */
@Entity
@Table(name = "suivi_ancien")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SuiviAncien extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "eleve_id", nullable = false)
    private Eleve eleve;

    @Column(name = "accord_le", nullable = false)
    private LocalDate accordLe;

    @Column(name = "accord_par", nullable = false, length = 150)
    private String accordPar;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private SituationAncien situation;

    @Column(length = 255)
    private String details;

    @Column(length = 30)
    private String telephone;

    @Column(length = 150)
    private String email;

    @Column(name = "maj_le", nullable = false)
    private LocalDate majLe;
}
