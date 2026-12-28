package com.gestionscolaire.universite.service;

import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.Remise;
import com.gestionscolaire.universite.model.TypeOperation;
import com.gestionscolaire.universite.model.Versement;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.RemiseRepository;
import com.gestionscolaire.universite.repository.VersementRepository;
import com.gestionscolaire.universite.web.FinanceDtos.OperationDto;
import com.gestionscolaire.universite.web.FinanceDtos.RemiseDto;
import com.gestionscolaire.universite.web.UniversiteDto.FormationDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Présente les opérations et les remises, avec les noms à la place des identifiants. */
@Component
@RequiredArgsConstructor
class VueFinance {

    private final VersementRepository versementRepository;
    private final RemiseRepository remiseRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final EleveRepository eleveRepository;
    private final StructureService structureService;
    private final ContexteUniversite contexte;

    List<OperationDto> operations(UUID inscriptionId) {
        List<Versement> operations = versementRepository.findByInscriptionIdOrderByDateVersement(inscriptionId);
        Map<UUID, String> annulations = operations.stream().filter(o -> o.getType() == TypeOperation.ANNULATION)
                .collect(Collectors.toMap(Versement::getOrigineId, Versement::getMotif));
        Map<UUID, String> noms = new HashMap<>();
        return operations.stream().map(o -> new OperationDto(o.getId(), o.getNumero(), o.getType(), o.getMontant(), o.getMode(), o.getReference(), o.getDateOperation(),
                o.getDateVersement(), nom(noms, o.getRecuParId()), o.getMotif(), annulations.get(o.getId()), o.getType() == TypeOperation.VERSEMENT)).toList();
    }

    List<RemiseDto> remises(InscriptionUniversitaire inscription) {
        return remises(remiseRepository.findByInscriptionIdInOrderBySaisieLe(List.of(inscription.getId())));
    }

    List<RemiseDto> remises(Collection<Remise> remises) {
        Map<UUID, InscriptionUniversitaire> inscriptions = inscriptionRepository.findAllById(remises.stream().map(Remise::getInscriptionId).distinct().toList()).stream()
                .collect(Collectors.toMap(InscriptionUniversitaire::getId, Function.identity()));
        Map<UUID, Eleve> eleves = eleves(inscriptions.values());
        Map<UUID, String> formations = formations();
        Map<UUID, String> noms = new HashMap<>();
        UUID moi = contexte.utilisateurId();
        return remises.stream().map(r -> {
            InscriptionUniversitaire i = inscriptions.get(r.getInscriptionId());
            Eleve e = eleves.get(i.getEleveId());
            return new RemiseDto(r.getId(), i.getId(), e.getMatricule(), e.getNom(), e.getPrenom(), formations.get(i.getFormationId()), i.getNiveau(), r.getType(), r.getPourcentage(),
                    r.getMontant(), r.getOrganisme(), r.getMotif(), r.getNomFichier(), r.getStatut(), r.getSaisieLe(), nom(noms, r.getSaisieParId()), r.getDecideeLe(),
                    nom(noms, r.getDecideeParId()), r.getDecisionMotif(), moi != null && moi.equals(r.getSaisieParId()));
        }).toList();
    }

    Map<UUID, Eleve> eleves(Collection<InscriptionUniversitaire> inscriptions) {
        return eleveRepository.findAllById(inscriptions.stream().map(InscriptionUniversitaire::getEleveId).distinct().toList()).stream()
                .collect(Collectors.toMap(Eleve::getId, Function.identity()));
    }

    Map<UUID, String> formations() {
        return structureService.formations().stream().collect(Collectors.toMap(FormationDto::id, FormationDto::intitule));
    }

    static Comparator<Eleve> parNom() {
        return Comparator.comparing(Eleve::getNom, String.CASE_INSENSITIVE_ORDER).thenComparing(Eleve::getPrenom, String.CASE_INSENSITIVE_ORDER).thenComparing(Eleve::getMatricule);
    }

    String nom(Map<UUID, String> connus, UUID utilisateurId) {
        return utilisateurId == null ? null : connus.computeIfAbsent(utilisateurId, contexte::nomComplet);
    }

    static String montant(long valeur) {
        return (valeur < 0 ? "-" : "") + String.format("%,d", Math.abs(valeur)).replaceAll("[^0-9]", " ") + " FCFA";
    }
}
