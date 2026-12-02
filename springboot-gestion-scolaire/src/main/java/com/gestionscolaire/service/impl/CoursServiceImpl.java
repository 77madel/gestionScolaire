package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Cours;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.repository.CoursRepository;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AnneeScolaireService;
import com.gestionscolaire.service.CoursService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Cours visibles par un élève : ceux de la classe où il a une inscription VALIDE pour l'année
 * scolaire active - espace élève "Mes cours".
 */
@Service
@RequiredArgsConstructor
@Transactional
public class CoursServiceImpl implements CoursService {

    private final CoursRepository coursRepository;
    private final EleveRepository eleveRepository;
    private final InscriptionRepository inscriptionRepository;
    private final AnneeScolaireService anneeScolaireService;
    private final SecurityService securityService;

    @Override
    @Transactional(readOnly = true)
    public Page<Cours> findPourEleveConnecte(UUID utilisateurId, String q, Pageable pageable) {
        UUID classeId = resoudreClasseInscriteValide(utilisateurId).classeId();
        return coursRepository.findDisponiblesPourClasse(classeId, resoudreAnneeActive().getId(), q, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Cours findDetailPourEleveConnecte(UUID coursId, UUID utilisateurId) {
        Cours cours = findById(coursId);
        UUID classeId = resoudreClasseInscriteValide(utilisateurId).classeId();
        if (!cours.getClasse().getId().equals(classeId)) {
            throw new AccessDeniedException("Vous n'êtes pas inscrit dans la classe de ce cours.");
        }
        return cours;
    }

    private AnneeScolaire resoudreAnneeActive() {
        return anneeScolaireService.findActive();
    }

    private record ClasseInscrite(UUID classeId) {}

    /** Résout l'élève connecté puis sa classe d'inscription VALIDE pour l'année active. */
    private ClasseInscrite resoudreClasseInscriteValide(UUID utilisateurId) {
        Eleve eleve = eleveRepository.findByUtilisateurId(utilisateurId)
                .orElseThrow(() -> new ResourceNotFoundException("Aucun dossier élève n'est lié à ce compte."));
        AnneeScolaire annee = resoudreAnneeActive();
        Inscription inscription = inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleve.getId(), annee.getId())
                .orElseThrow(() -> new AccessDeniedException("Aucune inscription pour l'année scolaire active."));
        if (inscription.getStatut() != StatutDossier.VALIDE) {
            throw new AccessDeniedException("Votre inscription n'est pas validée pour l'année scolaire active.");
        }
        return new ClasseInscrite(inscription.getClasse().getId());
    }

    @Override
    @Transactional(readOnly = true)
    public Cours findById(UUID id) {
        Cours cours = coursRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cours", id));
        securityService.verifierMemeEtablissement(cours.getEtablissementId());
        return cours;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Cours> findByEnseignant(UUID enseignantId) {
        return coursRepository.findByEnseignantIdAndEtablissementIdOrderByDateCreationDesc(enseignantId, TenantContext.get());
    }

    @Override
    public Cours create(Cours cours) {
        securityService.verifierProprietaireCours(cours.getEnseignant().getId());
        return coursRepository.save(cours);
    }

    @Override
    public Cours update(UUID id, Cours cours) {
        Cours existant = findById(id);
        securityService.verifierProprietaireCours(existant.getEnseignant().getId());
        cours.setId(id);
        return coursRepository.save(cours);
    }

    @Override
    public void deleteById(UUID id) {
        Cours existant = findById(id);
        securityService.verifierProprietaireCours(existant.getEnseignant().getId());
        coursRepository.deleteById(id);
    }
}
