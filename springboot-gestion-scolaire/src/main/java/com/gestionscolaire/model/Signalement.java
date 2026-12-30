package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.StatutSignalement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

/** Alerte confidentielle, lue par une seule personne (VIE-05). L'heure n'est pas gardée : elle aiderait à deviner l'auteur. */
@Entity
@Table(name = "signalement")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Signalement extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "recu_le", nullable = false)
    private LocalDate recuLe;

    /** Chiffré. */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String contenu;

    /** Chiffré. */
    @Column(columnDefinition = "TEXT")
    private String suivi;

    @Column(name = "destinataire_id", nullable = false)
    private UUID destinataireId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 8)
    @Builder.Default
    private StatutSignalement statut = StatutSignalement.RECU;
}
