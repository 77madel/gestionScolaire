package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Periode;
import com.gestionscolaire.repository.PeriodeRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.service.PeriodeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class PeriodeServiceImpl implements PeriodeService {

    private final PeriodeRepository periodeRepository;
    private final SecurityService securityService;

    @Override
    public Periode create(Periode periode) {
        return periodeRepository.save(periode);
    }

    @Override
    public Periode update(UUID id, Periode periode) {
        findById(id);
        periode.setId(id);
        return periodeRepository.save(periode);
    }

    @Override
    @Transactional(readOnly = true)
    public Periode findById(UUID id) {
        Periode periode = periodeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Période", id));
        securityService.verifierMemeEtablissement(periode.getEtablissementId());
        return periode;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Periode> findByAnneeScolaire(UUID anneeScolaireId) {
        return periodeRepository.findByAnneeScolaireIdOrderByDateDebutAsc(anneeScolaireId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean saisieEncoreOuverte(UUID periodeId) {
        Periode periode = findById(periodeId);
        return !LocalDate.now().isAfter(periode.getDateLimiteSaisieNotes());
    }

    @Override
    public Periode marquerFinale(UUID id) {
        Periode nouvelle = findById(id);

        periodeRepository.findByAnneeScolaireIdAndPeriodeFinaleTrue(nouvelle.getAnneeScolaire().getId())
                .filter(actuelle -> !actuelle.getId().equals(id))
                .ifPresent(actuelle -> {
                    actuelle.setPeriodeFinale(false);
                    periodeRepository.save(actuelle);
                });

        nouvelle.setPeriodeFinale(true);
        return periodeRepository.save(nouvelle);
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        periodeRepository.deleteById(id);
    }
}
