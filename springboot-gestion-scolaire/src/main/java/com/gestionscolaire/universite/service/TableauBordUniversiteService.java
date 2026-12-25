package com.gestionscolaire.universite.service;

import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.Diplome;
import com.gestionscolaire.universite.model.StatutCandidature;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.StatutMaquette;
import com.gestionscolaire.universite.model.TypeUnite;
import com.gestionscolaire.universite.repository.CandidatureRepository;
import com.gestionscolaire.universite.repository.DepartRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.web.UniversiteDto.FormationDto;
import com.gestionscolaire.universite.web.UniversiteDto.FormationsParDiplomeDto;
import com.gestionscolaire.universite.web.UniversiteDto.MaquetteResumeDto;
import com.gestionscolaire.universite.web.UniversiteDto.TableauBordDto;
import com.gestionscolaire.universite.web.UniversiteDto.UniteDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Chiffres et tâches en attente affichés à l'accueil de l'espace université. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TableauBordUniversiteService {

    private final EtablissementRepository etablissementRepository;
    private final EleveRepository eleveRepository;
    private final EnseignantRepository enseignantRepository;
    private final CandidatureRepository candidatureRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final DepartRepository departRepository;
    private final StructureService structureService;
    private final MaquetteService maquetteService;
    private final CarteEtudiantService carteService;

    public TableauBordDto tableauBord() {
        UUID id = TenantContext.get();
        Etablissement etablissement = etablissementRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Établissement", id));
        AnneeScolaire annee = etablissement.getAnneeScolaireActive();
        List<UniteDto> unites = structureService.unites().stream().filter(u -> !u.archivee()).toList();
        List<FormationDto> formations = structureService.formations().stream().filter(f -> !f.archivee()).toList();
        List<MaquetteResumeDto> maquettes = maquetteService.lister();
        Set<UUID> formationsPretes = maquettes.stream().filter(m -> m.statut() == StatutMaquette.VALIDEE)
                .map(MaquetteResumeDto::formationId).collect(Collectors.toSet());
        long departements = unites.stream().filter(u -> u.type() == TypeUnite.DEPARTEMENT).count();
        return new TableauBordDto(etablissement.getNom(), annee == null ? null : annee.getLibelle(),
                eleveRepository.findByEtablissementIdAndStatutScolarite(id, StatutScolarite.ACTIF, PageRequest.of(0, 1))
                        .getTotalElements() - departRepository.compterAbsentsActifs(id),
                enseignantRepository.findByEtablissementId(id).size(),
                unites.size() - departements, departements, formations.size(),
                compter(maquettes, StatutMaquette.VALIDEE), compter(maquettes, StatutMaquette.BROUILLON),
                Arrays.stream(Diplome.values())
                        .map(d -> new FormationsParDiplomeDto(d, formations.stream().filter(f -> f.diplome() == d).count()))
                        .filter(d -> d.nombre() > 0).toList(),
                maquettes.stream().filter(m -> m.statut() == StatutMaquette.SOUMISE).toList(),
                formations.stream().filter(f -> !formationsPretes.contains(f.id())).toList(),
                candidatureRepository.countByEtablissementIdAndStatut(id, StatutCandidature.SOUMISE),
                inscriptionRepository.countByEtablissementIdAndStatut(id, StatutInscription.EN_ATTENTE),
                annee == null ? 0 : carteService.aImprimer(annee.getId()));
    }

    private static long compter(List<MaquetteResumeDto> maquettes, StatutMaquette statut) {
        return maquettes.stream().filter(m -> m.statut() == statut).count();
    }
}
