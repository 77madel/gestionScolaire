package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

/** Échéance accordée à un étudiant, à la place de celles de l'année (EF-FIN-02). */
@Entity
@Table(name = "univ_echeance")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EcheancePersonnelle extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "inscription_id", nullable = false, updatable = false)
    private UUID inscriptionId;

    @Column(nullable = false, updatable = false)
    private LocalDate echeance;

    @Column(nullable = false, updatable = false)
    private long montant;
}
