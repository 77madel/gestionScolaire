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

/** Contrat d'un enseignant (EF-ENS-08). */
@Entity
@Table(name = "univ_contrat")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Contrat extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "enseignant_id", nullable = false, updatable = false)
    private UUID enseignantId;

    @Column(nullable = false, updatable = false, length = 30)
    private String numero;

    @Column(nullable = false, updatable = false, length = 300)
    private String objet;

    @Column(nullable = false, updatable = false)
    private LocalDate debut;

    /** Absente : durée indéterminée. */
    @Column(updatable = false)
    private LocalDate fin;

    /** Heures payées au plus. */
    @Column(updatable = false)
    private Integer heures;

    /** Prix d'une heure propre à ce contrat ; sinon celui du grade. */
    @Column(updatable = false)
    private Integer taux;

    /** Contrat signé, numérisé. */
    private String fichier;

    @Column(name = "nom_fichier")
    private String nomFichier;

    /** Dernier jour couvert, quand il s'arrête avant sa fin. */
    @Column(name = "arrete_le")
    private LocalDate arreteLe;

    @Column(length = 500)
    private String motif;

    /** La fin proche a été signalée. */
    @Column(name = "alerte_le")
    private LocalDateTime alerteLe;

    @Column(name = "cree_le", nullable = false, updatable = false)
    private LocalDateTime creeLe;

    public LocalDate dernierJour() {
        return arreteLe == null ? fin : arreteLe;
    }

    public boolean couvre(LocalDate jour) {
        return !jour.isBefore(debut) && (dernierJour() == null || !jour.isAfter(dernierJour()));
    }
}
