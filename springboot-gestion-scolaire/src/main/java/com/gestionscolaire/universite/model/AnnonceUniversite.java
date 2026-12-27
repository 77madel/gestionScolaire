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

/** Annonce à une partie de l'université (EF-POR-07). */
@Entity
@Table(name = "univ_annonce")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnnonceUniversite extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "annee_id", nullable = false, updatable = false)
    private UUID anneeId;

    @Column(nullable = false, updatable = false, length = 100)
    private String titre;

    @Column(nullable = false, updatable = false, length = 1500)
    private String texte;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 12)
    private CibleAnnonce cible;

    @Column(name = "unite_id", updatable = false)
    private UUID uniteId;

    /** Aussi celle du groupe visé. */
    @Column(name = "formation_id", updatable = false)
    private UUID formationId;

    @Column(updatable = false)
    private Integer niveau;

    @Column(name = "groupe_id", updatable = false)
    private UUID groupeId;

    @Column(name = "cible_libelle", nullable = false, updatable = false, length = 400)
    private String cibleLibelle;

    @Column(nullable = false, updatable = false)
    private boolean etudiants;

    @Column(nullable = false, updatable = false)
    private boolean enseignants;

    @Column(name = "par_email", nullable = false, updatable = false)
    private boolean parEmail;

    @Column(name = "par_sms", nullable = false, updatable = false)
    private boolean parSms;

    @Column(nullable = false, updatable = false)
    private int destinataires;

    @Column(name = "auteur_id", updatable = false)
    private UUID auteurId;

    @Column(name = "publiee_le", nullable = false, updatable = false)
    private LocalDateTime publieeLe;

    @Column(name = "retiree_le")
    private LocalDateTime retireeLe;
}
