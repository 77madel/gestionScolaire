package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** Note du second correcteur. Après l'harmonisation, elle garde aussi la première note et celle retenue. */
@Entity
@Table(name = "univ_seconde_note")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SecondeNote extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "evaluation_id", nullable = false, updatable = false)
    private UUID evaluationId;

    @Column(name = "inscription_id", nullable = false, updatable = false)
    private UUID inscriptionId;

    @Column(nullable = false)
    private BigDecimal valeur;

    @Column(name = "saisie_par_id")
    private UUID saisieParId;

    @Column(name = "saisie_le", nullable = false)
    private LocalDateTime saisieLe;

    private BigDecimal premiere;

    private BigDecimal finale;

    @Column(name = "harmonisee_par_id")
    private UUID harmoniseeParId;

    @Column(name = "harmonisee_le")
    private LocalDateTime harmoniseeLe;

    /** Vrai tant que la note enregistrée est encore celle qui a été retenue. */
    public boolean estHarmonisee(NoteUniversitaire note) {
        return finale != null && note != null && note.getEtat() == EtatNote.NOTE && note.getValeur().compareTo(finale) == 0;
    }
}
