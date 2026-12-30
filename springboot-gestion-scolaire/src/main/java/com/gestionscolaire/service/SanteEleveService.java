package com.gestionscolaire.service;

import com.gestionscolaire.dto.SanteEleveDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.SanteEleve;
import com.gestionscolaire.repository.SanteEleveRepository;
import com.gestionscolaire.security.Chiffrement;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

/** Santé et handicap d'un élève, lus et écrits par la direction seulement (INS-14, DCP-05). */
@Service
@RequiredArgsConstructor
@Transactional
public class SanteEleveService {

    private final SanteEleveRepository repository;
    private final EleveService eleveService;
    private final Chiffrement chiffrement;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public SanteEleveDto lire(UUID eleveId) {
        eleveService.findById(eleveId);
        return repository.findById(eleveId).map(s -> {
            try {
                return new SanteEleveDto(chiffrement.dechiffrer(s.getInformationsUrgence()), chiffrement.dechiffrer(s.getBesoinsParticuliers()),
                        chiffrement.dechiffrer(s.getContactUrgence()), s.getModifieLe());
            } catch (IllegalStateException e) {
                throw new RegleGestionException("Ces informations ne peuvent plus être lues : la clé de l'application a changé. Saisissez-les de nouveau.");
            }
        }).orElseGet(() -> new SanteEleveDto(null, null, null, null));
    }

    public SanteEleveDto enregistrer(UUID eleveId, SanteEleveDto dto) {
        Eleve eleve = eleveService.findById(eleveId);
        repository.save(SanteEleve.builder().eleveId(eleveId).informationsUrgence(chiffrement.chiffrer(dto.informationsUrgence()))
                .besoinsParticuliers(chiffrement.chiffrer(dto.besoinsParticuliers())).contactUrgence(chiffrement.chiffrer(dto.contactUrgence())).modifieLe(LocalDateTime.now()).build());
        // Le journal dit qui a modifié, jamais le contenu.
        auteur.tracer("MODIFICATION_SANTE_ELEVE", "Eleve", eleveId, null, eleve.getMatricule());
        return lire(eleveId);
    }
}
