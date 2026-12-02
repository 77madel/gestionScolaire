package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/**
 * Chapitre (ou sous-chapitre, via chapitreParent) d'un Cours - permet une arborescence
 * en "dossiers" pour organiser les Support d'un cours.
 */
@Entity
@Table(name = "chapitre")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Chapitre extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false, length = 255)
    private String titre;

    @Column(nullable = false)
    private Integer ordre;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cours_id", nullable = false)
    private Cours cours;

    /** Null = chapitre racine du cours ; sinon sous-chapitre de ce chapitre parent. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "chapitre_parent_id")
    private Chapitre chapitreParent;
}
