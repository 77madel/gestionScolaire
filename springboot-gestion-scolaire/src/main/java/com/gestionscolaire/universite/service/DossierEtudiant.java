package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.EleveService;
import com.gestionscolaire.universite.model.ReglageDossier;
import com.gestionscolaire.universite.repository.ReglageDossierRepository;
import com.gestionscolaire.universite.web.DossierDtos.ReglageDossierDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.Locale;
import java.util.UUID;

/** Ce que les services du dossier de l'étudiant partagent : le retrouver, et les règles de l'université. */
@Component
@RequiredArgsConstructor
class DossierEtudiant {

    private final EleveService eleveService;
    private final EleveRepository eleveRepository;
    private final ReglageDossierRepository reglageRepository;
    private final SituationService situationService;
    private final ContexteUniversite contexte;

    Eleve lire(UUID id) {
        return eleveService.findById(id);
    }

    /** Un dossier archivé ne change plus. */
    Eleve modifiable(UUID id) {
        Eleve eleve = lire(id);
        situationService.exigerNonArchive(eleve);
        return eleve;
    }

    Eleve parMatricule(String matricule) {
        Eleve eleve = eleveRepository.findByMatricule(matricule.trim()).filter(e -> e.getEtablissementId().equals(TenantContext.get()))
                .orElseThrow(() -> new RegleGestionException("Aucun étudiant ne porte le matricule " + matricule.trim() + "."));
        contexte.exigerVisible(eleve);
        return eleve;
    }

    ReglageDossier reglage() {
        UUID etablissement = TenantContext.get();
        return reglageRepository.findById(etablissement).orElseGet(() -> ReglageDossier.builder().etablissementId(etablissement).build());
    }

    ReglageDossierDto regler(ReglageDossierDto dto) {
        ReglageDossier r = reglage();
        ReglageDossierDto avant = presenter(r);
        r.setPieceIdentite(dto.pieceIdentite());
        r.setAlerteJours(dto.alerteJours());
        r.setConservationAnnees(dto.conservationAnnees());
        r.setResponsableDonnees(AdmissionService.vide(dto.responsableDonnees()));
        r.setContactDonnees(AdmissionService.vide(dto.contactDonnees()));
        r.setRecepisseApdp(AdmissionService.vide(dto.recepisseApdp()));
        r.setComplementDonnees(AdmissionService.vide(dto.complementDonnees()));
        reglageRepository.save(r);
        contexte.tracer("REGLAGE_DOSSIERS", "Etablissement", r.getEtablissementId(), avant.toString(), dto.toString());
        return dto;
    }

    static ReglageDossierDto presenter(ReglageDossier r) {
        return new ReglageDossierDto(r.isPieceIdentite(), r.getAlerteJours(), r.getConservationAnnees(), r.getResponsableDonnees(), r.getContactDonnees(),
                r.getRecepisseApdp(), r.getComplementDonnees());
    }

    static String nom(Eleve e) {
        return e.getPrenom() + " " + e.getNom();
    }

    /** Texte sans accents, ponctuation ni majuscules, pour comparer deux saisies. */
    static String cle(String texte) {
        return texte == null ? "" : Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("[^\\p{L}\\p{N}]", "").toLowerCase(Locale.ROOT);
    }
}
