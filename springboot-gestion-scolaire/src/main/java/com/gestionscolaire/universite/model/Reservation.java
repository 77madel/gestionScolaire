package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Demande d'un ouvrage dont tous les exemplaires sont sortis (EF-BIB-02). */
@Entity
@Table(name = "univ_reservation")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Reservation extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "ouvrage_id", nullable = false, updatable = false)
    private UUID ouvrageId;

    @Column(name = "eleve_id", updatable = false)
    private UUID eleveId;

    @Column(name = "enseignant_id", updatable = false)
    private UUID enseignantId;

    @Column(name = "demandee_le", nullable = false, updatable = false)
    private LocalDateTime demandeeLe;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatutReservation statut;

    /** Mis de côté pour ce lecteur. */
    @Column(name = "exemplaire_id")
    private UUID exemplaireId;

    /** Dernier jour pour venir le prendre. */
    @Column(name = "jusqu_au")
    private LocalDate jusquAu;
}
