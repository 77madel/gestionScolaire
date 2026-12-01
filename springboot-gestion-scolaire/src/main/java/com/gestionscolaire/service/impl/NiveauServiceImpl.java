package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Niveau;
import com.gestionscolaire.repository.NiveauRepository;
import com.gestionscolaire.service.NiveauService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class NiveauServiceImpl implements NiveauService {

    private final NiveauRepository niveauRepository;

    @Override
    public Niveau create(Niveau niveau) {
        return niveauRepository.save(niveau);
    }

    @Override
    public Niveau update(UUID id, Niveau niveau) {
        findById(id);
        niveau.setId(id);
        return niveauRepository.save(niveau);
    }

    @Override
    @Transactional(readOnly = true)
    public Niveau findById(UUID id) {
        return niveauRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Niveau", id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Niveau> findAll() {
        return niveauRepository.findAll();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Niveau> niveauSuivant(Integer ordreActuel) {
        return niveauRepository.findFirstByOrdreGreaterThanOrderByOrdreAsc(ordreActuel);
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        niveauRepository.deleteById(id);
    }
}
