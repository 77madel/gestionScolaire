package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Remise d'un bulletin à un responsable : lien personnel, code, ouverture, confirmation ou papier (NOT-18 à 21). */
@Entity
@Table(name = "diffusion_bulletin")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DiffusionBulletin extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bulletin_id", nullable = false, updatable = false)
    private Bulletin bulletin;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tuteur_id", nullable = false, updatable = false)
    private Tuteur tuteur;

    /** Empreinte de la fin de l'adresse envoyée ; l'adresse elle-même n'est pas gardée ici. */
    @Column(name = "jeton_hash")
    private String jetonHash;

    @Column(name = "expire_le")
    private LocalDateTime expireLe;

    /** Empreinte du code envoyé, puis, une fois le code donné, de l'accès ouvert pour quelques minutes. */
    @Column(name = "code_hash")
    private String codeHash;

    @Column(name = "code_expire_le")
    private LocalDateTime codeExpireLe;

    @Column(name = "code_essais", nullable = false)
    private int codeEssais;

    @Column(name = "codes_envoyes", nullable = false)
    private int codesEnvoyes;

    @Column(name = "code_envoye_le")
    private LocalDateTime codeEnvoyeLe;

    @Column(name = "ouvert_le")
    private LocalDateTime ouvertLe;

    @Column(name = "confirme_le")
    private LocalDateTime confirmeLe;

    @Column(name = "papier_le")
    private LocalDateTime papierLe;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "papier_par_id")
    private Utilisateur papierPar;
}
