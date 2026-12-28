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

/** Avis d'un service sur une demande, avant la décision du dernier (EF-REC-05). */
@Entity
@Table(name = "univ_demande_avis")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AvisDemande extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "demande_id", nullable = false, updatable = false)
    private UUID demandeId;

    @Column(nullable = false, updatable = false)
    private int etape;

    @Column(nullable = false, updatable = false)
    private boolean favorable;

    @Column(updatable = false, length = 1000)
    private String commentaire;

    @Column(name = "donne_le", nullable = false, updatable = false)
    private LocalDateTime donneLe;

    @Column(name = "donne_par_id", updatable = false)
    private UUID donneParId;
}
