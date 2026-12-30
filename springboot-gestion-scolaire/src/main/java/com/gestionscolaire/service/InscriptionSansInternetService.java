package com.gestionscolaire.service;

import com.gestionscolaire.dto.DoublonDtos.RessemblanceDto;
import com.gestionscolaire.dto.SansInternetDtos.*;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.CanalSaisie;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.InscriptionSansInternetRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/** Inscriptions saisies par le secrétariat sans réseau. Si l'élève existe peut-être déjà, une personne choisit avant que rien ne soit créé (règle 28). */
@Service
@RequiredArgsConstructor
@Transactional
public class InscriptionSansInternetService {

    private final InscriptionSansInternetRepository repository;
    private final ClasseRepository classeRepository;
    private final EtablissementRepository etablissementRepository;
    private final PreinscriptionService preinscriptions;
    private final DossierInscriptionService dossiers;
    private final SecurityService securityService;

    @Transactional(readOnly = true)
    public PreparationInscriptionDto preparer() {
        AnneeScolaire annee = etablissementRepository.findById(TenantContext.get()).map(Etablissement::getAnneeScolaireActive).orElse(null);
        if (annee == null) {
            return new PreparationInscriptionDto(null, null, List.of());
        }
        return new PreparationInscriptionDto(annee.getId(), annee.getLibelle(), classeRepository.findByAnneeScolaireIdAndEtablissementId(annee.getId(), TenantContext.get()).stream()
                .sorted(Comparator.comparing((Classe c) -> c.getNiveau().getOrdre(), Comparator.nullsLast(Comparator.naturalOrder())).thenComparing(Classe::getNom))
                .map(c -> new ClasseInscriptionDto(c.getId(), c.getNom(), c.getNiveau().getId(), c.getNiveau().getLibelle())).toList());
    }

    /** Une fiche envoyée de nouveau rend la même réponse. */
    public FicheEnregistreeDto enregistrer(FicheSaisieDto dto) {
        repository.verrouiller(dto.id());
        InscriptionSansInternet connue = repository.findById(dto.id()).orElse(null);
        if (connue != null) {
            securityService.verifierMemeEtablissement(connue.getEtablissementId());
            return new FicheEnregistreeDto(connue.getEleveId(), connue.getInscriptionId(), List.of());
        }
        PreinscriptionService.verifier(dto.fiche());
        Classe classe = classeRepository.findById(dto.classeId()).orElseThrow(() -> new ResourceNotFoundException("Classe", dto.classeId()));
        securityService.verifierMemeEtablissement(classe.getEtablissementId());
        Preinscription fiche = PreinscriptionService.fiche(dto.fiche(), classe.getNiveau());
        if (dto.eleveId() == null && !dto.nouveau()) {
            List<RessemblanceDto> doublons = preinscriptions.doublons(fiche);
            if (!doublons.isEmpty()) {
                return new FicheEnregistreeDto(null, null, doublons);
            }
        }
        LocalDateTime maintenant = LocalDateTime.now();
        fiche.setDeposeeLe(dto.saisiLe().isAfter(maintenant) ? maintenant : dto.saisiLe());
        Inscription inscription = preinscriptions.inscrire(fiche, dto.classeId(), dto.eleveId(), CanalSaisie.SECRETARIAT);
        repository.save(InscriptionSansInternet.builder().id(dto.id()).eleveId(inscription.getEleve().getId()).inscriptionId(inscription.getId()).saisiLe(fiche.getDeposeeLe())
                .recuLe(maintenant).build());
        dossiers.annoncerAttente();
        return new FicheEnregistreeDto(inscription.getEleve().getId(), inscription.getId(), List.of());
    }
}
