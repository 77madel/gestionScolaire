package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** Service, paie et pièces demandées pour un statut (EF-ENS-02). */
@Entity
@Table(name = "univ_regle_service")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RegleService extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 15)
    private StatutEnseignant statut;

    /** Service de l'année : seules les heures au-delà se paient. Absent : non fixé. */
    @Column(name = "heures_dues")
    private Integer heuresDues;

    /** Charge à ne pas dépasser sans motif. */
    @Column(name = "heures_max")
    private Integer heuresMax;

    /** Une heure hors contrat ne se paie pas. */
    @Column(name = "contrat_exige", nullable = false)
    private boolean contratExige;

    /** En % du montant brut. */
    @Column(nullable = false)
    @Builder.Default
    private BigDecimal retenue = BigDecimal.ZERO;

    /** Types de pièces demandées, séparés par des virgules. */
    @Column(nullable = false, length = 200)
    private String pieces;

    public static RegleService proposee(StatutEnseignant statut) {
        boolean permanent = statut == StatutEnseignant.PERMANENT;
        return builder().statut(statut).heuresDues(permanent ? null : 0).contratExige(!permanent)
                .pieces(statut == StatutEnseignant.MISSIONNAIRE ? "IDENTITE,DIPLOME,AUTORISATION" : "IDENTITE,DIPLOME").build();
    }

    public List<TypePieceEnseignant> piecesDemandees() {
        return pieces.isEmpty() ? List.of() : Arrays.stream(pieces.split(",")).map(TypePieceEnseignant::valueOf).toList();
    }
}
