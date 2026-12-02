package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.IncidentDiscipline;
import com.gestionscolaire.repository.IncidentDisciplineRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.IncidentDisciplineService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class IncidentDisciplineServiceImpl implements IncidentDisciplineService {

    private final IncidentDisciplineRepository incidentDisciplineRepository;
    private final SecurityService securityService;

    @Override
    public IncidentDiscipline enregistrer(IncidentDiscipline incident) {
        return incidentDisciplineRepository.save(incident);
    }

    @Override
    @Transactional(readOnly = true)
    public IncidentDiscipline findById(UUID id) {
        IncidentDiscipline incident = incidentDisciplineRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Incident disciplinaire", id));
        securityService.verifierMemeEtablissement(incident.getEtablissementId());
        return incident;
    }

    @Override
    @Transactional(readOnly = true)
    public List<IncidentDiscipline> findByEleve(UUID eleveId) {
        return incidentDisciplineRepository.findByEleveIdAndEtablissementIdOrderByDateDesc(eleveId, TenantContext.get());
    }

    @Override
    @Transactional(readOnly = true)
    public long compterSurPeriode(UUID eleveId, UUID periodeId) {
        return incidentDisciplineRepository.countByEleveIdAndPeriodeId(eleveId, periodeId);
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        incidentDisciplineRepository.deleteById(id);
    }
}
