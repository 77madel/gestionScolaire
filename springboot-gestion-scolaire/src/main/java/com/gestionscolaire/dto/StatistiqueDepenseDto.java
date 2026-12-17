package com.gestionscolaire.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Total des dépenses d'une année scolaire, ventilé par catégorie. */
public record StatistiqueDepenseDto(
        UUID anneeScolaireId,
        BigDecimal totalDepenses,
        List<RepartitionCategorieDepenseDto> repartitionParCategorie
) {}
