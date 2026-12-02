package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Tuteur;
import com.gestionscolaire.repository.TuteurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.TuteurService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class TuteurServiceImpl implements TuteurService {

    private final TuteurRepository tuteurRepository;
    private final SecurityService securityService;

    @Override
    public Tuteur create(Tuteur tuteur) {
        if (Boolean.TRUE.equals(tuteur.getTuteurPrincipal())) {
            demarquerAutresPrincipaux(tuteur.getEleve().getId(), null);
        }
        return tuteurRepository.save(tuteur);
    }

    @Override
    public Tuteur update(UUID id, Tuteur tuteur) {
        findById(id);
        tuteur.setId(id);
        if (Boolean.TRUE.equals(tuteur.getTuteurPrincipal())) {
            demarquerAutresPrincipaux(tuteur.getEleve().getId(), id);
        }
        return tuteurRepository.save(tuteur);
    }

    /** Un seul tuteur principal par élève : on retire le drapeau des autres avant d'enregistrer le nouveau. */
    private void demarquerAutresPrincipaux(UUID eleveId, UUID idAConserver) {
        tuteurRepository.findByEleveId(eleveId).stream()
                .filter(t -> Boolean.TRUE.equals(t.getTuteurPrincipal()))
                .filter(t -> !t.getId().equals(idAConserver))
                .forEach(t -> {
                    t.setTuteurPrincipal(false);
                    tuteurRepository.save(t);
                });
    }

    @Override
    @Transactional(readOnly = true)
    public Tuteur findById(UUID id) {
        Tuteur tuteur = tuteurRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tuteur", id));
        securityService.verifierMemeEtablissement(tuteur.getEtablissementId());
        return tuteur;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Tuteur> findByEleve(UUID eleveId) {
        return tuteurRepository.findByEleveId(eleveId);
    }

    @Override
    @Transactional(readOnly = true)
    public Tuteur findContactPrincipal(UUID eleveId) {
        return tuteurRepository.findByEleveIdAndTuteurPrincipalTrue(eleveId)
                .orElseThrow(() -> new ResourceNotFoundException("Aucun tuteur principal défini pour l'élève " + eleveId));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Tuteur> rechercher(String q, Pageable pageable) {
        return tuteurRepository.rechercher(TenantContext.get(), q, pageable);
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        tuteurRepository.deleteById(id);
    }
}
