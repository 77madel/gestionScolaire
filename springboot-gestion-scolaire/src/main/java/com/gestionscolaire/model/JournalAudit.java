package com.gestionscolaire.model;

import org.hibernate.annotations.Immutable;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Traçabilité des actions sensibles effectuées dans le système.
 */
@Entity
// Une ligne écrite ne change plus : Hibernate ignore toute modification, et la base la refuse (V87).
@Immutable
@Table(name = "journal_audit")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
// Une connexion réussie/échouée d'un compte SUPER_ADMIN (etablissementId null, cf.
// Utilisateur.java) est tracée elle aussi - cf. TentativeConnexionListener,
// V42__refresh_token_journal_audit_etablissement_nullable.sql.
@AttributeOverride(name = "etablissementId", column = @Column(name = "etablissement_id", nullable = true, updatable = false))
public class JournalAudit extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "utilisateur_id")
    private Utilisateur utilisateur;

    /** Création, Modification, Suppression */
    @Column(nullable = false, length = 50)
    private String action;

    @Column(name = "entite_concernee", nullable = false, length = 50)
    private String entiteConcernee;

    @Column(name = "id_entite", nullable = false)
    private UUID idEntite;

    @Column(name = "ancienne_valeur", columnDefinition = "TEXT")
    private String ancienneValeur;

    @Column(name = "nouvelle_valeur", columnDefinition = "TEXT")
    private String nouvelleValeur;

    @Column(name = "date_action", nullable = false)
    private LocalDateTime dateAction;

    /** Adresse de connexion de l'auteur, relevée pour les universités seulement. */
    @Column(length = 45)
    private String adresse;
}
