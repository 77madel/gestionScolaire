package com.gestionscolaire.service;

import com.gestionscolaire.dto.DossierDtos.PieceDemandeeDto;
import com.gestionscolaire.dto.DossierDtos.ReglageInscriptionDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.ReglageInscription;
import com.gestionscolaire.model.enums.TypePieceJustificative;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.repository.ReglageInscriptionRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.classes.RepartitionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.stream.Collectors;

/** Ce que chaque école choisit pour ses inscriptions. */
@Service
@RequiredArgsConstructor
@Transactional
public class ReglageInscriptionService {

    private final ReglageInscriptionRepository repository;
    private final AdressePublique adresse;
    private final AuteurCourant auteur;
    private final RepartitionService repartition;

    /** Les universités ont leur propre inscription. */
    static boolean estEcole(Etablissement e) {
        return !e.getProfil().moduleActif(Module.LMD);
    }

    /** Réglage de l'école de la requête, ou les valeurs de départ. */
    @Transactional(readOnly = true)
    public ReglageInscription courant() {
        return repository.findById(TenantContext.get()).orElseGet(() -> ReglageInscription.builder().etablissementId(TenantContext.get()).build());
    }

    @Transactional(readOnly = true)
    public ReglageInscriptionDto lire() {
        ReglageInscription r = courant();
        return new ReglageInscriptionDto(r.piecesDemandees().entrySet().stream().map(p -> new PieceDemandeeDto(p.getKey(), p.getValue())).toList(), r.isRelancesActives(),
                r.getPremiereRelanceJours(), r.getIntervalleJours(), r.getRelancesMax(), r.getRappelValidationHeures(), r.getDureeProvisoireJours(), r.isPreinscriptionOuverte(),
                r.getPreinscriptionMessage(), adresse.identifiant(ReglageInscriptionService::estEcole));
    }

    public ReglageInscriptionDto enregistrer(ReglageInscriptionDto dto) {
        if (dto.pieces().stream().map(PieceDemandeeDto::type).distinct().count() < dto.pieces().size()) {
            throw new RegleGestionException("Une même pièce est demandée deux fois.");
        }
        if (dto.pieces().stream().anyMatch(p -> p.type() == TypePieceJustificative.AUTRE || p.type() == TypePieceJustificative.JUGEMENT_SUPPLETIF)) {
            throw new RegleGestionException("Le jugement supplétif tient lieu d'extrait de naissance, et « autre » ne désigne aucune pièce : retirez-les de la liste.");
        }
        boolean fermeture = courant().isPreinscriptionOuverte() && !dto.preinscriptionOuverte();
        repository.save(ReglageInscription.builder().etablissementId(TenantContext.get())
                .pieces(dto.pieces().stream().map(p -> p.type() + ":" + p.cas()).collect(Collectors.joining(","))).relancesActives(dto.relancesActives())
                .premiereRelanceJours(dto.premiereRelanceJours()).intervalleJours(dto.intervalleJours()).relancesMax(dto.relancesMax())
                .rappelValidationHeures(dto.rappelValidationHeures()).dureeProvisoireJours(dto.dureeProvisoireJours()).preinscriptionOuverte(dto.preinscriptionOuverte())
                .preinscriptionMessage(dto.preinscriptionMessage() == null || dto.preinscriptionMessage().isBlank() ? null : dto.preinscriptionMessage().trim()).build());
        auteur.tracer("REGLAGE_INSCRIPTIONS", "Etablissement", TenantContext.get(), null,
                "Rappels " + (dto.relancesActives() ? "ouverts" : "fermés") + ", préinscription " + (dto.preinscriptionOuverte() ? "ouverte" : "fermée"));
        if (fermeture) {
            repartition.annoncerLaFermeture();
        }
        return lire();
    }
}
