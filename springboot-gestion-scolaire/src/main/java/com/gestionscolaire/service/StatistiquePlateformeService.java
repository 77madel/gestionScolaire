package com.gestionscolaire.service;

import com.gestionscolaire.dto.StatistiquesPlateformeDto;

/** Statistiques agrégées tous établissements confondus, réservées au SUPER_ADMIN. */
public interface StatistiquePlateformeService {

    StatistiquesPlateformeDto genererStatistiquesPlateforme();
}
