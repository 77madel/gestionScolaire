package com.gestionscolaire.donnees;

import com.gestionscolaire.dto.DonneesEcoleDtos.*;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.ReglageDonnees;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.ReglageDonneesRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Ce que l'école dit aux familles sur leurs données (DCP-02). */
@Service
@RequiredArgsConstructor
@Transactional
public class InformationDonnees {

    private final ReglageDonneesRepository repository;
    private final EtablissementRepository etablissementRepository;
    private final ConservationDonnees conservation;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public PageDonneesDto page() {
        Etablissement ecole = etablissementRepository.findById(TenantContext.get()).orElseThrow();
        InfoDonneesDto r = lire();
        String contact = r.contact() != null ? r.contact() : Stream.of(ecole.getTelephone(), ecole.getEmail()).filter(Objects::nonNull).filter(c -> !c.isBlank()).collect(Collectors.joining(" ou "));
        return new PageDonneesDto(ecole.getNom(), r.responsable(), contact.isEmpty() ? null : contact, r.recepisse(), r.complement(), conservation.actives());
    }

    @Transactional(readOnly = true)
    public InfoDonneesDto lire() {
        return repository.findById(TenantContext.get()).map(r -> new InfoDonneesDto(r.getResponsable(), r.getContact(), r.getRecepisse(), r.getComplement())).orElse(new InfoDonneesDto(null, null, null, null));
    }

    public void regler(InfoDonneesDto dto) {
        UUID ecole = TenantContext.get();
        repository.save(new ReglageDonnees(ecole, vide(dto.responsable()), vide(dto.contact()), vide(dto.recepisse()), vide(dto.complement())));
        auteur.tracer("INFORMATION_DONNEES", "Etablissement", ecole, null, "Page des familles modifiée");
    }

    private static String vide(String texte) {
        return texte == null || texte.isBlank() ? null : texte.trim();
    }
}
