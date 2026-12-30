package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;

import com.gestionscolaire.model.enums.CasPiece;
import com.gestionscolaire.model.enums.TypePieceJustificative;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Pièces demandées, rappels et préinscription en ligne, choisis par l'école. */
@Entity
@Table(name = "reglage_inscription")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReglageInscription {

    /** Une seule ligne par école : elle porte son identifiant. */
    @Id
    @Column(name = "etablissement_id", updatable = false, nullable = false)
    private UUID etablissementId;

    /** « TYPE:CAS » séparés par des virgules. */
    @Column(nullable = false, length = 600)
    @Builder.Default
    private String pieces = "EXTRAIT_NAISSANCE:TOUS,BULLETIN_ANTERIEUR:TRANSFERES,CERTIFICAT_TRANSFERT:TRANSFERES,ATTESTATION_DEF:ENTREE_LYCEE";

    /** Fermé au départ : l'école décide quand l'application écrit aux familles. */
    @Column(name = "relances_actives", nullable = false)
    private boolean relancesActives;

    @Column(name = "premiere_relance_jours", nullable = false)
    @Builder.Default
    private int premiereRelanceJours = 7;

    @Column(name = "intervalle_jours", nullable = false)
    @Builder.Default
    private int intervalleJours = 7;

    @Column(name = "relances_max", nullable = false)
    @Builder.Default
    private int relancesMax = 3;

    @Column(name = "rappel_validation_heures", nullable = false)
    @Builder.Default
    private int rappelValidationHeures = 48;

    @Column(name = "duree_provisoire_jours", nullable = false)
    @Builder.Default
    private int dureeProvisoireJours = 90;

    @Column(name = "preinscription_ouverte", nullable = false)
    private boolean preinscriptionOuverte;

    @Column(name = "preinscription_message", length = 1000)
    private String preinscriptionMessage;

    public Map<TypePieceJustificative, CasPiece> piecesDemandees() {
        return pieces.isBlank() ? Map.of() : Arrays.stream(pieces.split(",")).map(p -> p.split(":"))
                .collect(Collectors.toMap(p -> TypePieceJustificative.valueOf(p[0]), p -> CasPiece.valueOf(p[1]), (a, b) -> a, () -> new EnumMap<>(TypePieceJustificative.class)));
    }
}
