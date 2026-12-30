package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.JourSemaine;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalTime;
import java.util.UUID;

/**
 * Créneau horaire d'un cours dans l'emploi du temps.
 * L'unicité (classe/enseignant/salle x jour x heure) est contrôlée au niveau service
 * pour détecter les conflits avant persistance (cf. règles de gestion EDT-02).
 */
@Entity
@Table(name = "creneau_edt")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreneauEdt extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "classe_id", nullable = false)
    private Classe classe;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "matiere_id", nullable = false)
    private Matiere matiere;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "enseignant_id", nullable = false)
    private Enseignant enseignant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "salle_id", nullable = false)
    private Salle salle;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "annee_scolaire_id", nullable = false)
    private AnneeScolaire anneeScolaire;

    @Enumerated(EnumType.STRING)
    @Column(name = "jour_semaine", nullable = false, length = 20)
    private JourSemaine jourSemaine;

    @Column(name = "heure_debut", nullable = false)
    private LocalTime heureDebut;

    @Column(name = "heure_fin", nullable = false)
    private LocalTime heureFin;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "emploi_du_temps_id", nullable = false)
    private EmploiDuTemps emploiDuTemps;

    /** Même code : un seul cours pour plusieurs classes réunies. */
    @Column(name = "code_regroupement", length = 40)
    private String codeRegroupement;

    public PlageHoraire plage() {
        return new PlageHoraire(jourSemaine, heureDebut, heureFin);
    }
}
