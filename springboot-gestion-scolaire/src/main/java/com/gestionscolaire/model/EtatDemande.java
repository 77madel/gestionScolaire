package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.DestinataireEtat;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** État statistique demandé par l'administration ; une fois transmis, ses chiffres ne bougent plus (AUT-19). */
@Entity
@Table(name = "etat_demande")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EtatDemande extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "annee_scolaire_id", nullable = false)
    private AnneeScolaire anneeScolaire;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private DestinataireEtat destinataire;

    @Column(length = 150)
    private String objet;

    /** L'école est décrite telle qu'elle était ce jour-là. */
    @Column(name = "date_situation", nullable = false)
    private LocalDate dateSituation;

    @Column(name = "a_rendre_le")
    private LocalDate aRendreLe;

    /** Jours restants au dernier rappel. */
    @Column(name = "dernier_rappel")
    private Integer dernierRappel;

    /** Chiffres envoyés, en JSON ; vide avant l'envoi. */
    @Column(columnDefinition = "TEXT")
    private String contenu;

    @Column(length = 500)
    private String remarque;

    @Column(name = "transmis_le")
    private LocalDateTime transmisLe;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transmis_par_id")
    private Utilisateur transmisPar;
}
