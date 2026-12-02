package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.TypeNotificationInterne;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Notification du fil d'actualité affiché dans l'espace élève/parent (carte dans "Mes
 * notifications"). Distincte de {@link Notification}, qui trace l'envoi SMS/e-mail réel vers
 * une passerelle externe : celle-ci est purement un affichage in-app, lu/non lu, avec un lien
 * cible vers la page concernée (ex. absences) - cf. demande "Fil d'actualité".
 */
@Entity
@Table(name = "notification_interne")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationInterne extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "destinataire_utilisateur_id", nullable = false)
    private Utilisateur destinataire;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TypeNotificationInterne type;

    @Column(nullable = false, length = 100)
    private String titre;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    @Column(name = "lien_cible", length = 255)
    private String lienCible;

    /** UUID de l'entité concernée (ex. l'absence à l'origine de la notification), si applicable. */
    @Column(name = "reference_id")
    private UUID referenceId;

    @Column(nullable = false)
    @Builder.Default
    private boolean lue = false;

    @Column(name = "date_creation", nullable = false)
    private LocalDateTime dateCreation;
}
