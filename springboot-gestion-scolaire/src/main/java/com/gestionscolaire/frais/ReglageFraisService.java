package com.gestionscolaire.frais;

import com.gestionscolaire.dto.FraisDtos.ReglageFraisDto;
import com.gestionscolaire.gateway.SmsGateway;
import com.gestionscolaire.model.ReglageFrais;
import com.gestionscolaire.repository.ReglageFraisRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Ce que chaque école choisit pour ses frais. */
@Service
@RequiredArgsConstructor
@Transactional
public class ReglageFraisService {

    private final ReglageFraisRepository repository;
    private final SmsGateway smsGateway;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public ReglageFrais courant() {
        return repository.findById(TenantContext.get()).orElseGet(() -> ReglageFrais.builder().etablissementId(TenantContext.get()).build());
    }

    @Transactional(readOnly = true)
    public ReglageFraisDto lire() {
        ReglageFrais r = courant();
        return new ReglageFraisDto(r.isRappelsActifs(), r.getRappelAvantJours(), r.getRappelApresJours(), r.isConfirmerPaiement(), r.isComptageExige(), r.getFratriePourcentage(), r.isCaisseSansInternet(), smsGateway.estConfiguree());
    }

    public ReglageFraisDto enregistrer(ReglageFraisDto dto) {
        repository.save(ReglageFrais.builder().etablissementId(TenantContext.get()).rappelsActifs(dto.rappelsActifs()).rappelAvantJours(dto.rappelAvantJours())
                .rappelApresJours(dto.rappelApresJours()).confirmerPaiement(dto.confirmerPaiement()).comptageExige(dto.comptageExige()).fratriePourcentage(dto.fratriePourcentage())
                .caisseSansInternet(dto.caisseSansInternet()).build());
        auteur.tracer("REGLAGE_FRAIS", "Etablissement", TenantContext.get(), null, "Rappels " + (dto.rappelsActifs() ? "ouverts" : "fermés") + ", messages de paiement "
                + (dto.confirmerPaiement() ? "ouverts" : "fermés") + ", comptage quotidien " + (dto.comptageExige() ? "exigé" : "conseillé") + ", fratrie " + dto.fratriePourcentage() + " %, caisse sans internet " + (dto.caisseSansInternet() ? "ouverte" : "fermée"));
        return lire();
    }
}
