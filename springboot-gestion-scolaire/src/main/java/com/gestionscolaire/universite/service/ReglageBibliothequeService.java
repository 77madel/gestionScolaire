package com.gestionscolaire.universite.service;

import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.ReglageBibliotheque;
import com.gestionscolaire.universite.repository.ReglageBibliothequeRepository;
import com.gestionscolaire.universite.web.BibliothequeDtos.ReglageBibliothequeDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Quotas, durées et rappels choisis par chaque université (EF-BIB-03). Un nouveau réglage vaut pour les prochains prêts. */
@Service
@RequiredArgsConstructor
@Transactional
public class ReglageBibliothequeService {

    private final ReglageBibliothequeRepository repository;
    private final ContexteUniversite contexte;

    ReglageBibliotheque reglage() {
        UUID id = TenantContext.get();
        return repository.findById(id).orElseGet(() -> ReglageBibliotheque.builder().etablissementId(id).build());
    }

    @Transactional(readOnly = true)
    public ReglageBibliothequeDto lire() {
        return toDto(reglage());
    }

    public ReglageBibliothequeDto regler(ReglageBibliothequeDto dto) {
        String avant = toDto(reglage()).toString();
        repository.saveAndFlush(ReglageBibliotheque.builder().etablissementId(TenantContext.get()).quotaEtudiant(dto.quotaEtudiant()).dureeEtudiant(dto.dureeEtudiant())
                .prolongationsEtudiant(dto.prolongationsEtudiant()).quotaEnseignant(dto.quotaEnseignant()).dureeEnseignant(dto.dureeEnseignant())
                .prolongationsEnseignant(dto.prolongationsEnseignant()).reservations(dto.reservations()).miseDeCoteJours(dto.miseDeCoteJours())
                .rappelAvantJours(dto.rappelAvantJours()).relanceJours(dto.relanceJours()).retardBloque(dto.retardBloque()).build());
        contexte.tracer("REGLAGE_BIBLIOTHEQUE", "Etablissement", TenantContext.get(), avant, dto.toString());
        return lire();
    }

    private static ReglageBibliothequeDto toDto(ReglageBibliotheque r) {
        return new ReglageBibliothequeDto(r.getQuotaEtudiant(), r.getDureeEtudiant(), r.getProlongationsEtudiant(), r.getQuotaEnseignant(), r.getDureeEnseignant(),
                r.getProlongationsEnseignant(), r.getReservations(), r.getMiseDeCoteJours(), r.getRappelAvantJours(), r.getRelanceJours(), r.isRetardBloque());
    }
}
