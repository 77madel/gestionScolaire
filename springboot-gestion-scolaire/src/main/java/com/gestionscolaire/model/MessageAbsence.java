package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.*;
import jakarta.persistence.*;
import lombok.*;

import java.time.*;
import java.util.UUID;

/** Message d'absence à un responsable : un seul par élève et par demi-journée (règles 8 et 9). */
@Entity
@Table(name = "message_absence")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MessageAbsence extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tuteur_id", nullable = false)
    private Tuteur tuteur;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "eleve_id", nullable = false)
    private Eleve eleve;

    @Column(name = "date_absence", nullable = false)
    private LocalDate date;

    @Enumerated(EnumType.STRING)
    @Column(name = "demi_journee", nullable = false, length = 10)
    private DemiJournee demiJournee;

    @Column(nullable = false, length = 500)
    private String contenu;

    @Column(name = "prevu_le", nullable = false)
    private LocalDateTime prevuLe;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private StatutMessageAbsence statut;

    @Column(name = "envoye_le")
    private LocalDateTime envoyeLe;

    private String erreur;
}
