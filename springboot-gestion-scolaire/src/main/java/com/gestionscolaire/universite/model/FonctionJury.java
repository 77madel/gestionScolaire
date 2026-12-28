package com.gestionscolaire.universite.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Place d'un membre dans un jury de soutenance. */
@Getter
@RequiredArgsConstructor
public enum FonctionJury {
    PRESIDENT("Président"),
    RAPPORTEUR("Rapporteur"),
    EXAMINATEUR("Examinateur");

    private final String libelle;
}
