package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Jeton de réinitialisation de mot de passe (self-service), à usage unique et courte durée -
 * même principe que RefreshToken (jeton opaque stocké en base, pas un JWT) mais révocable par
 * usage plutôt que par révocation explicite.
 */
@Entity
@Table(name = "token_reinitialisation_mot_de_passe")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
// Un compte SUPER_ADMIN (etablissementId null, cf. Utilisateur.java) peut lui aussi demander une
// réinitialisation de mot de passe - cf. V42__refresh_token_journal_audit_etablissement_nullable.sql.
@AttributeOverride(name = "etablissementId", column = @Column(name = "etablissement_id", nullable = true, updatable = false))
public class TokenReinitialisationMotDePasse extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "utilisateur_id", nullable = false)
    private Utilisateur utilisateur;

    @Column(nullable = false, unique = true, length = 100)
    private String token;

    @Column(name = "date_expiration", nullable = false)
    private LocalDateTime dateExpiration;

    @Column(nullable = false)
    @Builder.Default
    private Boolean utilise = Boolean.FALSE;

    @Column(name = "date_creation", nullable = false)
    private LocalDateTime dateCreation;
}
