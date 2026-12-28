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

/** Rendez-vous d'encadrement (EF-STG-04). */
@Entity
@Table(name = "univ_memoire_rendez_vous")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RendezVousMemoire extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "memoire_id", nullable = false, updatable = false)
    private UUID memoireId;

    @Column(nullable = false, updatable = false)
    private LocalDate jour;

    @Column(name = "compte_rendu", nullable = false, updatable = false, length = 2000)
    private String compteRendu;

    @Column(updatable = false)
    private LocalDate prochain;

    @Column(name = "note_le", nullable = false, updatable = false)
    private LocalDateTime noteLe;

    @Column(name = "note_par_id", updatable = false)
    private UUID noteParId;
}
