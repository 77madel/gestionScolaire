package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.TypeContrat;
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

/** Contrat d'un enseignant (PER-01). */
@Entity
@Table(name = "contrat_personnel")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ContratPersonnel extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "enseignant_id", nullable = false)
    private Enseignant enseignant;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TypeContrat type;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    /** Vide : sans échéance. */
    @Column(name = "date_fin")
    private LocalDate dateFin;

    private String fichier;

    @Column(name = "nom_fichier")
    private String nomFichier;

    /** Nombre de jours avant l'échéance lors du dernier rappel. */
    @Column(name = "dernier_rappel")
    private Integer dernierRappel;
}
