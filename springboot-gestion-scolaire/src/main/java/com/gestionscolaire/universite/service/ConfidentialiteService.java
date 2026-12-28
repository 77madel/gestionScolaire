package com.gestionscolaire.universite.service;

import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.ReglageDossier;
import com.gestionscolaire.universite.web.DossierDtos.ConfidentialiteDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Ce que l'université dit de ses données personnelles ; à défaut, les coordonnées de l'université (ENF-DCP-02). */
@Service
@RequiredArgsConstructor
public class ConfidentialiteService {

    private final EtablissementRepository etablissementRepository;
    private final DossierEtudiant dossiers;

    @Transactional(readOnly = true)
    public ConfidentialiteDto lire() {
        Etablissement e = etablissementRepository.findById(TenantContext.get()).orElseThrow();
        ReglageDossier r = dossiers.reglage();
        String contact = r.getContactDonnees();
        if (contact == null) {
            contact = AdmissionService.vide(e.getEmail()) != null ? e.getEmail() : AdmissionService.vide(e.getTelephone());
        }
        return new ConfidentialiteDto(e.getNom(), r.getResponsableDonnees(), contact, r.getRecepisseApdp(), r.getConservationAnnees(), r.getComplementDonnees());
    }
}
