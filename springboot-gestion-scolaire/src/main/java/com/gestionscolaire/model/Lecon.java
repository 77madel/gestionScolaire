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
import java.time.LocalDateTime;
import java.util.UUID;

/** Une page du cahier de textes : ce qui a été fait, et le travail à rendre (VIE-03). */
@Entity
@Table(name = "lecon")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Lecon extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "classe_id", nullable = false)
    private Classe classe;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "matiere_id", nullable = false)
    private Matiere matiere;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "enseignant_id", nullable = false)
    private Enseignant enseignant;

    @Column(name = "date_lecon", nullable = false)
    private LocalDate dateLecon;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String contenu;

    @Column(columnDefinition = "TEXT")
    private String devoirs;

    @Column(name = "devoirs_pour_le")
    private LocalDate devoirsPourLe;

    /** Part du programme déjà vue, en pour cent. */
    private Integer avancement;

    @Column(name = "saisie_le", nullable = false)
    private LocalDateTime saisieLe;
}
