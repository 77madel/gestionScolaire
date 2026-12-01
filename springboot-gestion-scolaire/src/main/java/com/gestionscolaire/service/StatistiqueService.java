package com.gestionscolaire.service;

import com.gestionscolaire.dto.TableauBordDto;

/** Tableau de bord de direction : indicateurs clés de l'année scolaire active - cf. STA-01. */
public interface StatistiqueService {

    TableauBordDto genererTableauBord();

    /** Export PDF du tableau de bord (reporting interne/autorités éducatives) - cf. STA-03. */
    byte[] genererTableauBordPdf();

    /** Export Excel du tableau de bord (reporting interne/autorités éducatives) - cf. STA-03. */
    byte[] genererTableauBordExcel();
}
