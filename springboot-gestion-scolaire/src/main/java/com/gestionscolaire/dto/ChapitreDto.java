package com.gestionscolaire.dto;

import java.util.List;
import java.util.UUID;

/** Nœud de l'arborescence d'un cours (chapitre ou sous-chapitre, récursif via sousChapitres). */
public record ChapitreDto(
        UUID id,
        String titre,
        Integer ordre,
        int nbSupports,
        List<ChapitreDto> sousChapitres,
        List<SupportDto> supports
) {}
