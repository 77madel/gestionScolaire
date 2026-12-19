package com.gestionscolaire.service;

import com.gestionscolaire.dto.CandidatExamenDto;
import com.gestionscolaire.model.enums.ExamenNational;
import com.gestionscolaire.model.enums.ResultatExamen;

import java.util.List;
import java.util.UUID;

/** Candidats et résultats du DEF et du BAC (étape 5 du plan profils). */
public interface ExamenNationalService {

    List<CandidatExamenDto> candidats(ExamenNational examen, UUID anneeScolaireId);

    CandidatExamenDto saisirResultat(ExamenNational examen, UUID eleveId, UUID anneeScolaireId, ResultatExamen resultat);
}
