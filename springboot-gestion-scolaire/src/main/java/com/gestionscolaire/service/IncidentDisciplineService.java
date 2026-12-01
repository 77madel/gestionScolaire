package com.gestionscolaire.service;

import com.gestionscolaire.model.IncidentDiscipline;

import java.util.List;
import java.util.UUID;

public interface IncidentDisciplineService {

    IncidentDiscipline enregistrer(IncidentDiscipline incident);

    IncidentDiscipline findById(UUID id);

    List<IncidentDiscipline> findByEleve(UUID eleveId);

    /** Nombre d'incidents de l'élève sur une période, utilisé pour le calcul de la note de conduite. */
    long compterSurPeriode(UUID eleveId, UUID periodeId);

    void deleteById(UUID id);
}
