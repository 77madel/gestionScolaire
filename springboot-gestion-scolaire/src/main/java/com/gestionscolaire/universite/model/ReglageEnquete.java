package com.gestionscolaire.universite.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** Questionnaire de l'université pour l'avis des étudiants. */
@Entity
@Table(name = "univ_reglage_enquete")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReglageEnquete {

    private static final String DEPART = String.join("\n",
            "Les objectifs du cours ont été présentés clairement.",
            "Les explications sont claires.",
            "Les documents et les exemples aident à comprendre.",
            "Les séances ont lieu aux heures prévues.",
            "L'enseignant répond aux questions.",
            "Les exercices préparent bien aux évaluations.",
            "Dans l'ensemble, je suis satisfait de cet enseignement.");

    @Id
    @Column(name = "etablissement_id", nullable = false, updatable = false)
    private UUID etablissementId;

    /** Une affirmation par ligne, notée de 1 à 5. */
    @Column(nullable = false)
    @Builder.Default
    private String questions = DEPART;

    /** Réponses sans lesquelles aucun résultat ne s'affiche. */
    @Column(nullable = false)
    @Builder.Default
    private int minimum = 5;

    @Column(nullable = false)
    @Builder.Default
    private boolean commentaires = true;
}
