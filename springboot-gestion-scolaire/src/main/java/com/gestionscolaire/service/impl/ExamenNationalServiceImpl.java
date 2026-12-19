package com.gestionscolaire.service.impl;

import com.gestionscolaire.dto.CandidatExamenDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.ResultatExamenNational;
import com.gestionscolaire.model.enums.ExamenNational;
import com.gestionscolaire.model.enums.ResultatExamen;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.regles.ExamensFinDeCycle;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.ResultatExamenNationalRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.ExamenNationalService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class ExamenNationalServiceImpl implements ExamenNationalService {

    private final InscriptionRepository inscriptionRepository;
    private final AnneeScolaireRepository anneeScolaireRepository;
    private final ResultatExamenNationalRepository resultatRepository;
    private final ExamensFinDeCycle examensFinDeCycle;
    private final SecurityService securityService;

    @Override
    @Transactional(readOnly = true)
    public List<CandidatExamenDto> candidats(ExamenNational examen, UUID anneeScolaireId) {
        UUID etablissementId = TenantContext.get();
        Map<UUID, ResultatExamen> resultats = resultatRepository
                .findByAnneeScolaireIdAndExamenAndEtablissementId(anneeScolaireId, examen, etablissementId).stream()
                .collect(Collectors.toMap(r -> r.getEleve().getId(), ResultatExamenNational::getResultat, (a, b) -> b));
        return inscriptionsCandidates(examen, anneeScolaireId).stream()
                .map(i -> versDto(i, resultats.get(i.getEleve().getId())))
                .sorted(Comparator.comparing(CandidatExamenDto::classe).thenComparing(CandidatExamenDto::nom)
                        .thenComparing(CandidatExamenDto::prenom))
                .toList();
    }

    @Override
    public CandidatExamenDto saisirResultat(ExamenNational examen, UUID eleveId, UUID anneeScolaireId, ResultatExamen resultat) {
        AnneeScolaire annee = anneeScolaireRepository.findById(anneeScolaireId)
                .orElseThrow(() -> new ResourceNotFoundException("Année scolaire", anneeScolaireId));
        securityService.verifierMemeEtablissement(annee.getEtablissementId());
        Inscription inscription = inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleveId, anneeScolaireId)
                .orElseThrow(() -> new RegleGestionException("Cet élève n'est pas inscrit pour cette année scolaire."));
        securityService.verifierMemeEtablissement(inscription.getEtablissementId());
        boolean candidat = examensFinDeCycle.examenPour(inscription.getClasse().getNiveau(), TenantContext.get())
                .filter(examen::equals).isPresent();
        if (!candidat) {
            throw new RegleGestionException("La classe " + inscription.getClasse().getNom() + " ne présente pas le "
                    + examen.libelle() + ".");
        }
        ResultatExamenNational ligne = resultatRepository.findByEleveIdAndAnneeScolaireIdAndExamen(eleveId, anneeScolaireId, examen)
                .orElseGet(() -> ResultatExamenNational.builder().eleve(inscription.getEleve()).anneeScolaire(annee)
                        .examen(examen).build());
        ligne.setResultat(resultat);
        ligne.setDateSaisie(LocalDate.now());
        resultatRepository.save(ligne);
        return versDto(inscription, resultat);
    }

    private List<Inscription> inscriptionsCandidates(ExamenNational examen, UUID anneeScolaireId) {
        UUID etablissementId = TenantContext.get();
        Map<UUID, Boolean> classeDExamen = new java.util.HashMap<>();
        return inscriptionRepository.findByAnneeScolaireIdAndStatut(anneeScolaireId, StatutDossier.VALIDE).stream()
                .filter(i -> etablissementId.equals(i.getEtablissementId()))
                .filter(i -> classeDExamen.computeIfAbsent(i.getClasse().getNiveau().getId(), id ->
                        examensFinDeCycle.examenPour(i.getClasse().getNiveau(), etablissementId).filter(examen::equals).isPresent()))
                .toList();
    }

    private static CandidatExamenDto versDto(Inscription inscription, ResultatExamen resultat) {
        var eleve = inscription.getEleve();
        return new CandidatExamenDto(eleve.getId(), eleve.getMatricule(), eleve.getNom(), eleve.getPrenom(),
                inscription.getClasse().getNom(), resultat);
    }
}
