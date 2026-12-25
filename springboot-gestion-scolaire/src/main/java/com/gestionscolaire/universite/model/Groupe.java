package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** Groupe de CM, TD ou TP d'un semestre (EF-STR-06). */
@Entity
@Table(name = "univ_groupe")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Groupe extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "annee_id", nullable = false, updatable = false)
    private UUID anneeId;

    @Column(name = "formation_id", nullable = false, updatable = false)
    private UUID formationId;

    @Column(nullable = false, updatable = false)
    private int semestre;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 2)
    private TypeGroupe type;

    @Column(nullable = false, length = 20)
    private String code;

    @Column(nullable = false)
    private int capacite;
}
