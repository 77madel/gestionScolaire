package com.gestionscolaire.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Chiffre d'affaires et recouvrement d'une année scolaire : total reçu (ventilé par type), montant
 * total attendu (grille tarifaire/échéancier), reste à percevoir, détail par niveau et comparaison
 * avec les années précédentes - cf. signalement "pas de chiffre d'affaires global, de statistiques
 * financières détaillées, ni de comparaison avec les années précédentes".
 */
public record StatistiqueFinanciereDto(
        UUID anneeScolaireId,
        String anneeLibelle,
        BigDecimal totalRecetteInscription,
        BigDecimal totalRecetteScolarite,
        /** Chiffre d'affaires global de l'année (tous types de paiement confondus). */
        BigDecimal totalRecette,
        /** Montant total attendu sur l'année, pour tous les élèves actuellement inscrits. */
        BigDecimal totalDu,
        BigDecimal resteAPercevoir,
        int pourcentageRecouvrement,
        List<RecetteNiveauDto> recettesParNiveau,
        List<RecetteAnneeDto> historiqueAnnees
) {
    public record RecetteNiveauDto(String niveauLibelle, BigDecimal totalDu, BigDecimal totalRecette, BigDecimal resteAPercevoir) {}

    /** Total reçu pour une année scolaire - comparaison avec les années précédentes. */
    public record RecetteAnneeDto(String anneeLibelle, BigDecimal totalRecette) {}
}
