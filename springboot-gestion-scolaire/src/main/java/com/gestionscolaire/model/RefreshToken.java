package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Jeton de rafraîchissement, stocké côté serveur pour pouvoir être révoqué
 * (contrairement à un JWT classique). Permet de renouveler un jeton d'accès
 * expiré sans redemander le mot de passe.
 */
@Entity
@Table(name = "refresh_token")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
// Un compte SUPER_ADMIN (etablissementId null, cf. Utilisateur.java) peut se connecter et donc
// obtenir un refresh token sans qu'aucun établissement ne soit concerné - cf.
// V42__refresh_token_journal_audit_etablissement_nullable.sql.
@AttributeOverride(name = "etablissementId", column = @Column(name = "etablissement_id", nullable = true, updatable = false))
public class RefreshToken extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "utilisateur_id", nullable = false)
    private Utilisateur utilisateur;

    @Column(nullable = false, unique = true, length = 500)
    private String token;

    @Column(name = "date_expiration", nullable = false)
    private LocalDateTime dateExpiration;

    @Column(nullable = false)
    @Builder.Default
    private Boolean revoque = Boolean.FALSE;

    @Column(name = "date_creation", nullable = false)
    private LocalDateTime dateCreation;
}
