package com.gestionscolaire.universite.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** Règles des stages et des mémoires, fixées par la direction. */
@Entity
@Table(name = "univ_reglage_stage")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReglageStage {

    @Id
    @Column(name = "etablissement_id", nullable = false, updatable = false)
    private UUID etablissementId;

    /** Étudiants qu'un enseignant peut encadrer dans une année. */
    @Column(nullable = false)
    @Builder.Default
    private int plafond = 10;

    /** Part de mots communs, en %, à partir de laquelle deux thèmes sont signalés comme proches. */
    @Column(nullable = false)
    @Builder.Default
    private int ressemblance = 60;

    @Column(name = "avis_exige", nullable = false)
    @Builder.Default
    private boolean avisExige = true;

    @Column(name = "credits_exiges", nullable = false)
    @Builder.Default
    private boolean creditsExiges = true;

    /** Crédits des semestres précédents qui peuvent encore manquer pour soutenir. */
    @Column(name = "credits_manquants", nullable = false)
    private int creditsManquants;

    @Column(name = "frais_exiges", nullable = false)
    @Builder.Default
    private boolean fraisExiges = true;

    @Column(name = "jury_minimum", nullable = false)
    @Builder.Default
    private int juryMinimum = 3;

    /** Texte de la convention ; les mots entre accolades sont remplacés. */
    @Column(nullable = false, length = 6000)
    @Builder.Default
    private String convention = """
            Entre {universite} et {entreprise}, {adresse}, représentée par {representant}, il est convenu ce qui suit.

            Article 1. {entreprise} accueille en stage {etudiant}, matricule {matricule}, en {formation}, pour {annee}.
            Article 2. Le stage porte sur : {sujet}.
            Article 3. Il se déroule du {debut} au {fin}.
            Article 4. {maitre} suit le stagiaire dans l'entreprise. {encadreur} le suit pour l'université.
            Article 5. Le stagiaire respecte le règlement et le secret professionnel de l'entreprise. Il reste étudiant de l'université pendant tout le stage.
            Article 6. L'entreprise ou l'université peut mettre fin au stage par écrit, après en avoir informé l'autre.""";
}
