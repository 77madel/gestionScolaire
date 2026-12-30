package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.Cycle;
import com.gestionscolaire.model.enums.PorteeAnnonce;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Trace une diffusion d'annonce (classe, niveau ou tout l'établissement) effectuée par la
 * direction - cf. COM-02. Chaque message envoyé porte l'identifiant de son annonce.
 */
@Entity
@Table(name = "annonce")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Annonce extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "expediteur_utilisateur_id")
    private Utilisateur expediteur;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PorteeAnnonce portee;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "classe_id")
    private Classe classe;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "niveau_id")
    private Niveau niveau;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Cycle cycle;

    @Column(length = 100)
    private String titre;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    @Column(name = "date_envoi", nullable = false)
    private LocalDateTime dateEnvoi;

    @Column(name = "nombre_destinataires", nullable = false)
    private Integer nombreDestinataires;

    /** En francs CFA, au moment de l'envoi. */
    @Column(name = "cout_estime")
    private java.math.BigDecimal coutEstime;
}
