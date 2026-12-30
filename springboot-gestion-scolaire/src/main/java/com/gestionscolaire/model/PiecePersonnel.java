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

/** Diplôme, pièce d'identité ou autorisation d'un enseignant. */
@Entity
@Table(name = "piece_personnel")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PiecePersonnel extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "enseignant_id", nullable = false)
    private Enseignant enseignant;

    @Column(nullable = false, length = 100)
    private String libelle;

    @Column(name = "expire_le")
    private LocalDate expireLe;

    private String fichier;

    @Column(name = "nom_fichier")
    private String nomFichier;

    /** Nombre de jours avant l'échéance lors du dernier rappel. */
    @Column(name = "dernier_rappel")
    private Integer dernierRappel;
}
