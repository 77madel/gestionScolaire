package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** Une séance dans un état de vacation, au prix en vigueur ce jour-là. */
@Entity
@Table(name = "univ_etat_ligne")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EtatLigne extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "etat_id", nullable = false, updatable = false)
    private UUID etatId;

    @Column(name = "seance_id", nullable = false, updatable = false)
    private UUID seanceId;

    @Column(name = "contrat_id", updatable = false)
    private UUID contratId;

    /** Minutes comptées dans le service. */
    @Column(nullable = false, updatable = false)
    private int service;

    /** Minutes payées, au-delà du service dû. */
    @Column(nullable = false, updatable = false)
    private int payees;

    @Column(nullable = false, updatable = false)
    private int taux;

    @Column(nullable = false, updatable = false)
    private long montant;

    /** Faux quand l'état est annulé. */
    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;
}
