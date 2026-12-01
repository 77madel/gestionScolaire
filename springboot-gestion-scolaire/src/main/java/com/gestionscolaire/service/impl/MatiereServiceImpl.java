package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Matiere;
import com.gestionscolaire.repository.MatiereRepository;
import com.gestionscolaire.service.MatiereService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class MatiereServiceImpl implements MatiereService {

    private final MatiereRepository matiereRepository;

    @Override
    public Matiere create(Matiere matiere) {
        return matiereRepository.save(matiere);
    }

    @Override
    public Matiere update(UUID id, Matiere matiere) {
        findById(id);
        matiere.setId(id);
        return matiereRepository.save(matiere);
    }

    @Override
    @Transactional(readOnly = true)
    public Matiere findById(UUID id) {
        return matiereRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Matière", id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Matiere> findAll() {
        return matiereRepository.findAll();
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        matiereRepository.deleteById(id);
    }
}
