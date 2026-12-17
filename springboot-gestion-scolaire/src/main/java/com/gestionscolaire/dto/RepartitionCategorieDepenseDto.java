package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.CategorieDepense;

import java.math.BigDecimal;

/** Total des dépenses d'une catégorie donnée - cf. StatistiqueDepenseDto. */
public record RepartitionCategorieDepenseDto(CategorieDepense categorie, BigDecimal total) {}
