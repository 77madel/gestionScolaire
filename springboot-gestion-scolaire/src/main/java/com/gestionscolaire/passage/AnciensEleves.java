package com.gestionscolaire.passage;

import com.gestionscolaire.dto.PassageDtos.*;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.regles.Orthographe;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/** Devenir des anciens élèves, seulement avec leur accord (EXA-08). */
@Service
@RequiredArgsConstructor
@Transactional
public class AnciensEleves {

    private final SuiviAncienRepository repository;
    private final SortieEleveRepository sortieRepository;
    private final EleveRepository eleveRepository;
    private final InscriptionRepository inscriptionRepository;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public Page<AncienDto> chercher(String mot, Pageable page) {
        Page<SortieEleve> sorties = sortieRepository.chercher(TenantContext.get(), Orthographe.sansAccents(mot.trim()).toUpperCase(), null, page);
        List<UUID> eleves = sorties.map(s -> s.getEleve().getId()).getContent();
        Map<UUID, Inscription> dernieres = eleves.isEmpty() ? Map.of() : inscriptionRepository.findByEleveIdIn(eleves).stream().filter(i -> i.getStatut().estAdmis())
                .collect(Collectors.toMap(i -> i.getEleve().getId(), i -> i, (a, b) -> a.getAnneeScolaire().getDateDebut().isAfter(b.getAnneeScolaire().getDateDebut()) ? a : b));
        return sorties.map(s -> {
            Eleve e = s.getEleve();
            Inscription i = dernieres.get(e.getId());
            SuiviAncien f = repository.findByEleveId(e.getId()).orElse(null);
            return new AncienDto(e.getId(), e.getMatricule(), CampagnePassage.nom(e), i == null ? null : i.getClasse().getNom(), i == null ? null : i.getAnneeScolaire().getLibelle(), s.getMotif(), s.getDateSortie(), f == null ? null : f.getAccordLe(),
                    f == null ? null : f.getAccordPar(), f == null ? null : f.getSituation(), f == null ? null : f.getDetails(), f == null ? null : f.getTelephone(), f == null ? null : f.getEmail(), f == null ? null : f.getMajLe());
        });
    }

    @Transactional(readOnly = true)
    public SituationsDto situations() {
        List<SuiviAncien> suivis = repository.findByEtablissementId(TenantContext.get());
        return new SituationsDto(sortieRepository.chercher(TenantContext.get(), "", null, Pageable.ofSize(1)).getTotalElements(), suivis.size(), suivis.stream().collect(Collectors.groupingBy(SuiviAncien::getSituation, TreeMap::new, Collectors.counting())));
    }

    public void ecrire(UUID eleveId, SuiviSaisieDto dto) {
        Eleve e = eleveRepository.findById(eleveId).orElseThrow(() -> new ResourceNotFoundException("Élève", eleveId));
        if (e.getStatutScolarite() != StatutScolarite.SORTI) {
            throw new RegleGestionException("Cet élève est encore dans l'école.");
        }
        SuiviAncien s = repository.findByEleveId(eleveId).orElseGet(() -> SuiviAncien.builder().eleve(e).build());
        s.setAccordLe(dto.accordLe());
        s.setAccordPar(dto.accordPar().trim());
        s.setSituation(dto.situation());
        s.setDetails(net(dto.details()));
        s.setTelephone(net(dto.telephone()));
        s.setEmail(net(dto.email()));
        s.setMajLe(LocalDate.now());
        repository.save(s);
        auteur.tracer("ANCIEN_SUIVI", "Eleve", eleveId, null, dto.situation().name());
    }

    /** L'accord est retiré : tout ce qui a été noté est effacé. */
    public void effacer(UUID eleveId) {
        repository.delete(repository.findByEleveId(eleveId).orElseThrow(() -> new ResourceNotFoundException("Aucun suivi n'est enregistré pour cet élève.")));
        auteur.tracer("ANCIEN_EFFACE", "Eleve", eleveId, null, "Accord retiré");
    }

    private static String net(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
