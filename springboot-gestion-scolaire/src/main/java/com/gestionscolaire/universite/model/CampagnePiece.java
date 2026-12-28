package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** Pièce demandée aux candidats d'une campagne. */
@Entity
@Table(name = "univ_campagne_piece")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CampagnePiece extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "campagne_id", nullable = false, updatable = false)
    private UUID campagneId;

    @Column(nullable = false, length = 120)
    private String intitule;

    @Column(nullable = false)
    private boolean obligatoire;
}
