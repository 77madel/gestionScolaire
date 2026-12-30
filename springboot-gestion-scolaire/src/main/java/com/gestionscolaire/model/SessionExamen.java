package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.TypeSessionExamen;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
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
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/** Un examen national, un examen blanc ou des compositions (EXA-01, EXA-04, EDT-11). */
@Entity
@Table(name = "session_examen")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SessionExamen extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "annee_scolaire_id", nullable = false)
    private AnneeScolaire anneeScolaire;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private TypeSessionExamen type;

    @Column(nullable = false, length = 100)
    private String libelle;

    @Column(name = "date_debut")
    private LocalDate dateDebut;

    @Column(name = "date_fin")
    private LocalDate dateFin;

    @Column(name = "date_limite_dossiers")
    private LocalDate dateLimiteDossiers;

    @Column(length = 150)
    private String centre;

    /** Dernier rappel parti avant la date limite, en jours. */
    @Column(name = "dernier_rappel")
    private Integer dernierRappel;

    /** Programme annoncé aux familles et aux enseignants. */
    @Column(name = "publiee_le")
    private LocalDateTime publieeLe;

    /** Avant, personne ne voit une note à côté d'un nom. */
    @Column(name = "anonymat_leve_le")
    private LocalDateTime anonymatLeveLe;

    @ElementCollection
    @CollectionTable(name = "session_examen_classe", joinColumns = @JoinColumn(name = "session_id"))
    @Column(name = "classe_id", nullable = false)
    @Builder.Default
    private Set<UUID> classes = new LinkedHashSet<>();
}
