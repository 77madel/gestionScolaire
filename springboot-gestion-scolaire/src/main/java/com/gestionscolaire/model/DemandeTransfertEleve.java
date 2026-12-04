package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.Sexe;
import com.gestionscolaire.model.enums.StatutDemandeTransfert;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Demande de transfert d'un élève vers un autre établissement de la plateforme. N'étend
 * délibérément PAS EntiteEtablissement : contrairement à toute autre entité de ce projet, cette
 * demande est visible par DEUX établissements (origine et destination), jamais par un seul -
 * cf. SecurityService.verifierPartiePrenanteTransfert. L'identité de l'élève est recopiée ici en
 * instantané (nom/prenom/dateNaissance/lieuNaissance/sexe) plutôt que référencée par une relation
 * JPA live vers l'Eleve d'origine, pour ne jamais exposer plus que nécessaire à la destination et
 * ne jamais contourner silencieusement l'isolation multi-établissement à chaque chargement lazy.
 * eleveOrigineId ne sert qu'à la traçabilité côté origine.
 */
@Entity
@Table(name = "demande_transfert_eleve")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DemandeTransfertEleve {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "eleve_origine_id", nullable = false)
    private UUID eleveOrigineId;

    @Column(name = "etablissement_origine_id", nullable = false)
    private UUID etablissementOrigineId;

    @Column(name = "etablissement_destination_id", nullable = false)
    private UUID etablissementDestinationId;

    @Column(nullable = false, length = 100)
    private String nom;

    @Column(nullable = false, length = 100)
    private String prenom;

    @Column(name = "date_naissance", nullable = false)
    private LocalDate dateNaissance;

    @Column(name = "lieu_naissance", length = 100)
    private String lieuNaissance;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 5)
    private Sexe sexe;

    @Column(columnDefinition = "TEXT")
    private String motif;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutDemandeTransfert statut;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "propose_par_utilisateur_id", nullable = false)
    private Utilisateur proposePar;

    @Column(name = "date_proposition", nullable = false)
    private LocalDateTime dateProposition;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "traite_par_utilisateur_id")
    private Utilisateur traiteePar;

    @Column(name = "date_traitement")
    private LocalDateTime dateTraitement;

    @Column(name = "commentaire_reponse", columnDefinition = "TEXT")
    private String commentaireReponse;
}
