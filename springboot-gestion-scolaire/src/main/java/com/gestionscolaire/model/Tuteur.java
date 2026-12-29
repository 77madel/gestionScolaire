package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;

import com.gestionscolaire.model.enums.CanalFamille;
import java.util.UUID;

/** Parent ou autre responsable : une seule fiche, reliée à chacun de ses enfants par EleveTuteur. */
@Entity
@Table(name = "tuteur")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Tuteur extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false, length = 100)
    private String nom;

    @Column(nullable = false, length = 100)
    private String prenom;

    @Column(nullable = false, length = 20)
    private String telephone;

    @Column(name = "numero_whatsapp", length = 20)
    private String numeroWhatsapp;

    @Enumerated(EnumType.STRING)
    @Column(name = "canal_prefere", nullable = false, length = 10)
    @Builder.Default
    private CanalFamille canalPrefere = CanalFamille.SMS;

    /** Langue à parler avec la famille, et celle des messages vocaux. */
    @Column(nullable = false, length = 30)
    @Builder.Default
    private String langue = "Français";

    @Column(length = 150)
    private String email;

    @Column(length = 255)
    private String adresse;

    /** Compte de connexion (rôle PARENT), ouvert à la validation de l'inscription si un e-mail est connu. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "utilisateur_id")
    private Utilisateur utilisateur;
}
