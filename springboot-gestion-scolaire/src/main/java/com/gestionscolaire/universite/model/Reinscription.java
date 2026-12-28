package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
import java.time.LocalDateTime;
import java.util.UUID;

/** Passage ou redoublement décidé par l'université, que l'étudiant confirme en ligne avec son code (EF-INS-05). */
@Entity
@Table(name = "univ_reinscription")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Reinscription extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "annee_id", nullable = false, updatable = false)
    private UUID anneeId;

    @Column(name = "eleve_id", nullable = false, updatable = false)
    private UUID eleveId;

    @Column(name = "formation_id", nullable = false, updatable = false)
    private UUID formationId;

    @Column(nullable = false)
    private int niveau;

    @Column(nullable = false, length = 500)
    private String decision;

    /** Dernier jour pour confirmer. */
    @Column(nullable = false)
    private LocalDate limite;

    @Column(name = "code_empreinte", length = 64)
    private String codeEmpreinte;

    @Column(name = "confirmee_le")
    private LocalDateTime confirmeeLe;

    /** Inscription créée par la confirmation. */
    @Column(name = "inscription_id")
    private UUID inscriptionId;
}
