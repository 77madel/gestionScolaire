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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** Note d'une copie anonyme. Une copie sans ligne n'est pas encore corrigée. */
@Entity
@Table(name = "note_examen")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NoteExamen extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "epreuve_id", nullable = false)
    private EpreuveExamen epreuve;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidature_id", nullable = false)
    private CandidatureExamen candidature;

    @Column(precision = 5, scale = 2)
    private BigDecimal valeur;

    @Column(nullable = false)
    private boolean absent;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "saisi_par_id")
    private Utilisateur saisiPar;

    @Column(name = "saisi_le", nullable = false)
    private LocalDateTime saisiLe;
}
