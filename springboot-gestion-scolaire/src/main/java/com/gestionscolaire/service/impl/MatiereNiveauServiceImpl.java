package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.MatiereNiveau;
import com.gestionscolaire.repository.MatiereNiveauRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.MatiereNiveauService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class MatiereNiveauServiceImpl implements MatiereNiveauService {

    private final MatiereNiveauRepository matiereNiveauRepository;
    private final SecurityService securityService;

    @Override
    public MatiereNiveau create(MatiereNiveau matiereNiveau) {
        verifierCoherenceEtablissement(matiereNiveau);
        verifierUnicite(matiereNiveau, null);
        return matiereNiveauRepository.save(matiereNiveau);
    }

    @Override
    public MatiereNiveau update(UUID id, MatiereNiveau matiereNiveau) {
        findById(id);
        verifierCoherenceEtablissement(matiereNiveau);
        // Le payload peut changer la matière/le niveau/la filière : revérifié, pas seulement à la création.
        verifierUnicite(matiereNiveau, id);
        matiereNiveau.setId(id);
        return matiereNiveauRepository.save(matiereNiveau);
    }

    /** La matière, le niveau et la filière (payload) pourraient référencer un autre établissement. */
    private void verifierCoherenceEtablissement(MatiereNiveau matiereNiveau) {
        securityService.verifierMemeEtablissement(matiereNiveau.getMatiere().getEtablissementId());
        securityService.verifierMemeEtablissement(matiereNiveau.getNiveau().getEtablissementId());
        if (matiereNiveau.getFiliere() != null) {
            securityService.verifierMemeEtablissement(matiereNiveau.getFiliere().getEtablissementId());
        }
    }

    private void verifierUnicite(MatiereNiveau matiereNiveau, UUID idExclu) {
        UUID filiereId = matiereNiveau.getFiliere() != null ? matiereNiveau.getFiliere().getId() : null;
        matiereNiveauRepository.findByMatiereIdAndNiveauIdAndFiliereId(
                        matiereNiveau.getMatiere().getId(), matiereNiveau.getNiveau().getId(), filiereId)
                .filter(existant -> !existant.getId().equals(idExclu))
                .ifPresent(existant -> {
                    throw new RegleGestionException(
                            "Cette matière est déjà configurée pour ce niveau" + (filiereId != null ? " et cette filière." : "."));
                });
    }

    @Override
    @Transactional(readOnly = true)
    public MatiereNiveau findById(UUID id) {
        MatiereNiveau matiereNiveau = matiereNiveauRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Matiere_Niveau", id));
        securityService.verifierMemeEtablissement(matiereNiveau.getEtablissementId());
        return matiereNiveau;
    }

    @Override
    @Transactional(readOnly = true)
    public List<MatiereNiveau> findByNiveau(UUID niveauId) {
        return matiereNiveauRepository.findByNiveauIdAndEtablissementId(niveauId, TenantContext.get());
    }

    @Override
    @Transactional(readOnly = true)
    public List<MatiereNiveau> findByMatiere(UUID matiereId) {
        return matiereNiveauRepository.findByMatiereIdAndEtablissementId(matiereId, TenantContext.get());
    }

    @Override
    @Transactional(readOnly = true)
    public List<MatiereNiveau> findApplicables(UUID niveauId, UUID filiereId) {
        List<MatiereNiveau> generiques = matiereNiveauRepository.findByNiveauIdAndFiliereIsNullAndEtablissementId(niveauId, TenantContext.get());
        if (filiereId == null) {
            return generiques;
        }
        List<MatiereNiveau> specifiques = matiereNiveauRepository.findByNiveauIdAndFiliereIdAndEtablissementId(niveauId, filiereId, TenantContext.get());
        List<MatiereNiveau> combinees = new ArrayList<>(specifiques);
        combinees.addAll(generiques);
        return combinees;
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        matiereNiveauRepository.deleteById(id);
    }
}
