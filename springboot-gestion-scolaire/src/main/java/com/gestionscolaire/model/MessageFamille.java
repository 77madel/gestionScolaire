package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.*;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.UUID;

/** Un message à un parent ou à un membre du personnel, avec sa preuve d'envoi (COM-04). */
@Entity
@Table(name = "message_famille")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MessageFamille extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tuteur_id")
    private Tuteur tuteur;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "utilisateur_id")
    private Utilisateur utilisateur;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "eleve_id")
    private Eleve eleve;

    /** Le bulletin à joindre, ou celui que ce message annonce. */
    @Column(name = "bulletin_id", updatable = false)
    private UUID bulletinId;

    @Column(name = "annonce_id")
    private UUID annonceId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TypeMessageFamille type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private CanalMessageFamille canal;

    @Column(length = 150)
    private String adresse;

    @Column(nullable = false, length = 150)
    private String objet;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String contenu;

    /** Valeurs du modèle accepté par WhatsApp, une par ligne ; null : texte libre, en réponse à la famille. */
    @Column(columnDefinition = "TEXT")
    private String variables;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private StatutMessageFamille statut;

    @Column(name = "cree_le", nullable = false)
    private LocalDateTime creeLe;

    /** Pas avant ce moment. */
    @Column(name = "prevu_le", nullable = false)
    private LocalDateTime prevuLe;

    @Column(name = "envoye_le")
    private LocalDateTime envoyeLe;

    @Column(name = "delivre_le")
    private LocalDateTime delivreLe;

    @Column(nullable = false)
    private int tentatives;

    @Column(length = 255)
    private String erreur;

    /** Identifiant du message chez WhatsApp : son accusé de réception le cite. */
    @Column(length = 150)
    private String reference;

    /** Francs CFA. */
    @Column(nullable = false)
    @Builder.Default
    private BigDecimal cout = BigDecimal.ZERO;

    /** Message resté sans succès que celui-ci remplace. */
    @Column(name = "origine_id")
    private UUID origineId;
}
