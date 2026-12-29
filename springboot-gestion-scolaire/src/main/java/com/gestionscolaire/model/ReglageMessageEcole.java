package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.UUID;

/** Envoi des messages aux familles, réglé par l'école : coût, limite du mois et numéro WhatsApp officiel. */
@Entity
@Table(name = "reglage_message_ecole")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReglageMessageEcole {

    /** Une seule ligne par école : elle porte son identifiant. */
    @Id
    @Column(name = "etablissement_id", updatable = false, nullable = false)
    private UUID etablissementId;

    /** Tout est préparé et montré, rien ne sort. */
    @Column(nullable = false)
    private boolean essai;

    /** Identifiant du numéro dédié chez WhatsApp ; les clés secrètes restent sur le serveur. */
    @Column(name = "whatsapp_numero_id", length = 40)
    private String whatsappNumeroId;

    /** Attente avant d'envoyer un SMS à la place d'un message WhatsApp qui n'arrive pas. */
    @Column(name = "sms_secours_minutes", nullable = false)
    @Builder.Default
    private int smsSecoursMinutes = 60;

    @Column(name = "cout_whatsapp", nullable = false)
    @Builder.Default
    private BigDecimal coutWhatsapp = BigDecimal.valueOf(15);

    @Column(name = "cout_sms", nullable = false)
    @Builder.Default
    private BigDecimal coutSms = BigDecimal.valueOf(25);

    /** Francs CFA par mois ; null : pas de limite. */
    private Integer plafond;

    @Column(name = "alerte_pct", nullable = false)
    @Builder.Default
    private int alertePct = 80;

    /** Mois où la direction a déjà été prévenue. */
    @Column(name = "alerte_le")
    private LocalDate alerteLe;
}
