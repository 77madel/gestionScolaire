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
import java.time.LocalDateTime;
import java.util.UUID;

/** Le dossier d'un candidat. Un impayé ne le bloque jamais (EXA-02). */
@Entity
@Table(name = "candidature_examen")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CandidatureExamen extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private SessionExamen session;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "eleve_id", nullable = false)
    private Eleve eleve;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "classe_id", nullable = false)
    private Classe classe;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "filiere_id")
    private Filiere filiere;

    /** Donné par le centre des examens. */
    @Column(name = "numero_place", length = 20)
    private String numeroPlace;

    @Column(length = 150)
    private String centre;

    /** Identité telle qu'elle a été comparée à l'acte de naissance ; si la fiche change ensuite, c'est à refaire. */
    @Column(name = "identite_verifiee", length = 500)
    private String identiteVerifiee;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "identite_verifiee_par_id")
    private Utilisateur identiteVerifieePar;

    @Column(name = "identite_verifiee_le")
    private LocalDateTime identiteVerifieeLe;

    @Column(length = 255)
    private String remarque;

    @Column(name = "transmis_le")
    private LocalDate transmisLe;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "salle_id")
    private Salle salle;

    private Integer place;

    @Column(name = "code_anonymat", length = 10)
    private String codeAnonymat;
}
