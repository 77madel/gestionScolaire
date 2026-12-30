package com.gestionscolaire.viescolaire;

import com.gestionscolaire.dto.VieScolaireDtos.PersonneDto;
import com.gestionscolaire.dto.VieScolaireDtos.ReglageVieScolaireDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.ReglageVieScolaire;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.ReglageVieScolaireRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Ce que l'école choisit pour la discipline, les signalements et les contrats. */
@Service
@RequiredArgsConstructor
@Transactional
public class ReglagesVieScolaire {

    private static final Set<Role> FAMILLES = EnumSet.of(Role.ELEVE, Role.PARENT);

    private final ReglageVieScolaireRepository repository;
    private final UtilisateurRepository utilisateurRepository;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public ReglageVieScolaire courant() {
        UUID ecole = TenantContext.get();
        return repository.findById(ecole).orElseGet(() -> ReglageVieScolaire.builder().etablissementId(ecole).build());
    }

    /** Personne à qui les signalements arrivent, si son compte est encore ouvert. */
    @Transactional(readOnly = true)
    public Optional<Utilisateur> referent() {
        UUID id = courant().getReferentId();
        return id == null ? Optional.empty() : personnel().stream().filter(u -> u.getId().equals(id)).findFirst();
    }

    private List<Utilisateur> personnel() {
        return utilisateurRepository.findByEtablissementId(TenantContext.get()).stream().filter(u -> !FAMILLES.contains(u.getRole()) && Boolean.TRUE.equals(u.getStatutActif())).toList();
    }

    @Transactional(readOnly = true)
    public ReglageVieScolaireDto lire() {
        ReglageVieScolaire r = courant();
        return new ReglageVieScolaireDto(r.getReferentId(), r.getIncidentsConseil(), r.isSanctionsParDirection(), r.getAlerteContratJours(),
                personnel().stream().map(u -> new PersonneDto(u.getId(), u.getPrenom() + " " + u.getNom())).sorted(Comparator.comparing(PersonneDto::nom, String.CASE_INSENSITIVE_ORDER)).toList());
    }

    public ReglageVieScolaireDto modifier(ReglageVieScolaireDto dto) {
        if (dto.referentId() != null && personnel().stream().noneMatch(u -> u.getId().equals(dto.referentId()))) {
            throw new RegleGestionException("Choisissez une personne de l'école dont le compte est ouvert.");
        }
        ReglageVieScolaire r = courant();
        r.setReferentId(dto.referentId());
        r.setIncidentsConseil(dto.incidentsConseil());
        r.setSanctionsParDirection(dto.sanctionsParDirection());
        r.setAlerteContratJours(dto.alerteContratJours());
        repository.save(r);
        auteur.tracer("REGLAGE_VIE_SCOLAIRE", "ReglageVieScolaire", TenantContext.get(), null, "conseil à partir de " + dto.incidentsConseil() + " incidents");
        return lire();
    }
}
