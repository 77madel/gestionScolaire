package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.NatureDemande;
import com.gestionscolaire.universite.model.ReglageDemande;
import com.gestionscolaire.universite.model.ServiceDemande;
import com.gestionscolaire.universite.model.TypeDemande;
import com.gestionscolaire.universite.repository.DemandeEtudiantRepository;
import com.gestionscolaire.universite.repository.ReglageDemandeRepository;
import com.gestionscolaire.universite.repository.TypeDemandeRepository;
import com.gestionscolaire.universite.web.DemandeDtos.ReglageDemandeDto;
import com.gestionscolaire.universite.web.DemandeDtos.TypeDemandeDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.gestionscolaire.universite.model.ServiceDemande.DIRECTION;
import static com.gestionscolaire.universite.model.ServiceDemande.ENSEIGNANT;
import static com.gestionscolaire.universite.model.ServiceDemande.PEDAGOGIE;
import static com.gestionscolaire.universite.model.ServiceDemande.SCOLARITE;

/** Demandes acceptées en ligne, délais et circuits, choisis par chaque université. */
@Service
@RequiredArgsConstructor
@Transactional
public class ReglageDemandeService {

    private final ReglageDemandeRepository reglageRepository;
    private final TypeDemandeRepository typeRepository;
    private final DemandeEtudiantRepository demandeRepository;
    private final ContexteUniversite contexte;

    ReglageDemande reglage() {
        UUID id = TenantContext.get();
        return reglageRepository.findById(id).orElseGet(() -> ReglageDemande.builder().etablissementId(id).build());
    }

    /** Les types de l'université ; la première fois, ceux que le cahier des charges prévoit. */
    List<TypeDemande> types() {
        List<TypeDemande> types = typeRepository.findByEtablissementIdOrderByPosition(TenantContext.get());
        if (!types.isEmpty()) {
            return types;
        }
        contexte.verrouiller("types-demande");
        types = typeRepository.findByEtablissementIdOrderByPosition(TenantContext.get());
        if (!types.isEmpty()) {
            return types;
        }
        return typeRepository.saveAllAndFlush(List.of(
                depart(0, "Attestation d'inscription", NatureDemande.SIMPLE, 3, null, SCOLARITE),
                depart(1, "Attestation de réussite", NatureDemande.SIMPLE, 5, null, SCOLARITE),
                depart(2, "Relevé de notes", NatureDemande.SIMPLE, 5, null, SCOLARITE),
                depart(3, "Duplicata d'un document", NatureDemande.SIMPLE, 7, "Déclaration de perte", SCOLARITE),
                depart(4, "Contestation d'une note", NatureDemande.CONTESTATION, 10, null, ENSEIGNANT, PEDAGOGIE),
                depart(5, "Changement de filière", NatureDemande.CHANGEMENT_FILIERE, 15, null, PEDAGOGIE, SCOLARITE, DIRECTION),
                depart(6, "Transfert vers un autre établissement", NatureDemande.TRANSFERT, 15, null, SCOLARITE, DIRECTION),
                depart(7, "Mes données personnelles (consultation, correction, opposition)", NatureDemande.SIMPLE, 30, null, SCOLARITE, DIRECTION)));
    }

    private static TypeDemande depart(int position, String intitule, NatureDemande nature, int delai, String piece, ServiceDemande... circuit) {
        return TypeDemande.builder().position(position).intitule(intitule).nature(nature).delaiJours(delai).circuit(ServiceDemande.ecrire(List.of(circuit)))
                .piece(piece).actif(true).build();
    }

    /** Écrit les types de départ si besoin : pas en lecture seule. */
    public ReglageDemandeDto lire() {
        ReglageDemande r = reglage();
        return new ReglageDemandeDto(r.getContestationJours(), r.getRemonteeJours(), types().stream().map(this::toDto).toList());
    }

    /** Les demandes déjà déposées gardent leur délai et leur circuit. */
    public ReglageDemandeDto regler(ReglageDemandeDto dto) {
        String avant = decrire();
        Map<UUID, TypeDemande> anciens = types().stream().collect(Collectors.toMap(TypeDemande::getId, Function.identity()));
        Set<String> intitules = new HashSet<>();
        for (TypeDemandeDto t : dto.types()) {
            verifier(t);
            if (!intitules.add(propre(t.intitule()).toLowerCase(Locale.ROOT))) {
                throw new RegleGestionException("Deux demandes s'appellent « " + propre(t.intitule()) + " ».");
            }
            if (t.id() != null && !anciens.containsKey(t.id())) {
                throw new ResourceNotFoundException("Type de demande", t.id());
            }
        }
        if (dto.types().stream().noneMatch(TypeDemandeDto::actif)) {
            throw new RegleGestionException("Gardez au moins une demande ouverte aux étudiants.");
        }
        Set<UUID> gardes = dto.types().stream().map(TypeDemandeDto::id).collect(Collectors.toSet());
        List<TypeDemande> retires = anciens.values().stream().filter(t -> !gardes.contains(t.getId())).toList();
        for (TypeDemande t : retires) {
            if (demandeRepository.existsByTypeId(t.getId())) {
                throw new RegleGestionException("Des étudiants ont déjà déposé « " + t.getIntitule() + " » : fermez-la au lieu de la retirer.");
            }
        }
        typeRepository.deleteAllInBatch(retires);
        List<TypeDemande> types = new ArrayList<>();
        for (TypeDemandeDto d : dto.types()) {
            TypeDemande t = d.id() == null ? TypeDemande.builder().nature(d.nature()).build() : anciens.get(d.id());
            t.setPosition(types.size());
            t.setIntitule(propre(d.intitule()));
            t.setDelaiJours(d.delaiJours());
            t.setCircuit(ServiceDemande.ecrire(d.circuit()));
            t.setPiece(AdmissionService.vide(d.piece()));
            t.setActif(d.actif());
            types.add(t);
        }
        typeRepository.saveAllAndFlush(types);
        ReglageDemande r = reglage();
        r.setContestationJours(dto.contestationJours());
        r.setRemonteeJours(dto.remonteeJours());
        reglageRepository.saveAndFlush(r);
        contexte.tracer("REGLAGE_DEMANDES", "Etablissement", r.getEtablissementId(), avant, decrire());
        return lire();
    }

    private static void verifier(TypeDemandeDto t) {
        if (new HashSet<>(t.circuit()).size() < t.circuit().size()) {
            throw new RegleGestionException("« " + propre(t.intitule()) + " » : un service ne figure qu'une fois dans le circuit.");
        }
        if (t.circuit().contains(ENSEIGNANT) && t.nature() != NatureDemande.CONTESTATION) {
            throw new RegleGestionException("« " + propre(t.intitule()) + " » : l'enseignant ne donne son avis que sur la contestation d'une note.");
        }
        if (t.circuit().get(t.circuit().size() - 1) == ENSEIGNANT) {
            throw new RegleGestionException("« " + propre(t.intitule()) + " » : l'enseignant donne un avis, un autre service décide après lui.");
        }
    }

    private static String propre(String intitule) {
        return intitule.replaceAll("\\s+", " ").trim();
    }

    TypeDemandeDto toDto(TypeDemande t) {
        return new TypeDemandeDto(t.getId(), t.getIntitule(), t.getNature(), t.getDelaiJours(), t.services(), t.getPiece(), t.isActif(), demandeRepository.existsByTypeId(t.getId()));
    }

    private String decrire() {
        ReglageDemande r = reglage();
        return "Contestation : " + r.getContestationJours() + " jours, remontée : " + r.getRemonteeJours() + " jours ; "
                + types().stream().map(t -> t.getIntitule() + " (" + t.getDelaiJours() + " jours, " + t.getCircuit() + (t.isActif() ? ")" : ", fermée)")).collect(Collectors.joining(" ; "));
    }
}
