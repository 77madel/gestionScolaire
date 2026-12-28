package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/** Un courriel ou un SMS à une personne, gardé comme preuve d'envoi (EF-POR-06). */
@Entity
@Table(name = "univ_message")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MessageEnvoye extends EntiteEtablissement {

    /** Affiché à la place d'un code d'accès : lui seul ouvre un dossier de candidature. */
    public static final String CODE = "[code d'accès]";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private TypeMessage type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 5)
    private CanalMessage canal;

    @Column(nullable = false, updatable = false, length = 220)
    private String destinataire;

    @Column(name = "eleve_id", updatable = false)
    private UUID eleveId;

    @Column(name = "candidature_id", updatable = false)
    private UUID candidatureId;

    @Column(name = "enseignant_id", updatable = false)
    private UUID enseignantId;

    /** Pour les comptes limités à une partie de l'université. */
    @Column(name = "formation_id", updatable = false)
    private UUID formationId;

    @Column(name = "annonce_id", updatable = false)
    private UUID annonceId;

    @Column(length = 150)
    private String adresse;

    /** Null pour un SMS. */
    @Column(updatable = false, length = 300)
    private String objet;

    /** Un code d'accès y est remplacé par MessageEnvoye.CODE. */
    @Column(nullable = false, updatable = false, length = 6000)
    private String contenu;

    /** Code d'accès, gardé seulement jusqu'à l'envoi. */
    @Column(length = 20)
    private String secret;

    /** SMS comptés par l'opérateur ; 0 pour un courriel. */
    @Column(nullable = false, updatable = false)
    private int segments;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private StatutMessage statut;

    @Column(length = 200)
    private String erreur;

    @Column(nullable = false)
    private int tentatives;

    @Column(name = "cree_le", nullable = false, updatable = false)
    private LocalDateTime creeLe;

    @Column(name = "prochain_le")
    private LocalDateTime prochainLe;

    @Column(name = "envoye_le")
    private LocalDateTime envoyeLe;
}
