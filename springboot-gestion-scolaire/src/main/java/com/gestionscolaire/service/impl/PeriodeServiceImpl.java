package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Periode;
import com.gestionscolaire.model.enums.StatutAnneeScolaire;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.PeriodeRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.service.PeriodeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class PeriodeServiceImpl implements PeriodeService {

    private final PeriodeRepository periodeRepository;
    private final SecurityService securityService;
    private final EtablissementRepository etablissementRepository;

    @Override
    public Periode create(Periode periode) {
        validerCoherence(periode, true);
        verifierChevauchement(periode, null);
        return periodeRepository.save(periode);
    }

    @Override
    public Periode update(UUID id, Periode periode) {
        findById(id);
        validerCoherence(periode, false);
        verifierChevauchement(periode, id);
        periode.setId(id);
        return periodeRepository.save(periode);
    }

    /**
     * Une période ne peut être créée que pour l'année scolaire active (les années archivées sont
     * closes), et ses dates (dont la date limite de saisie des notes) doivent rester comprises dans
     * celles de son année scolaire - sans ça un "Trimestre 1" pouvait déborder sur l'année suivante
     * de plusieurs mois (cf. signalement utilisateur).
     */
    private void validerCoherence(Periode periode, boolean creation) {
        AnneeScolaire anneeScolaire = periode.getAnneeScolaire();
        if (anneeScolaire == null) {
            throw new RegleGestionException("L'année scolaire de la période est obligatoire.");
        }
        if (creation && anneeScolaire.getStatut() != StatutAnneeScolaire.ACTIVE) {
            throw new RegleGestionException("Une période ne peut être créée que pour l'année scolaire active.");
        }
        if (periode.getDateDebut() == null || periode.getDateFin() == null || periode.getDateLimiteSaisieNotes() == null) {
            return; // @NotNull côté PeriodeDto couvre déjà ce cas.
        }
        if (!periode.getDateFin().isAfter(periode.getDateDebut())) {
            throw new RegleGestionException("La date de fin de la période doit être postérieure à la date de début.");
        }
        if (periode.getDateDebut().isBefore(anneeScolaire.getDateDebut()) || periode.getDateFin().isAfter(anneeScolaire.getDateFin())) {
            throw new RegleGestionException("Les dates de la période doivent être comprises dans celles de l'année scolaire (du "
                    + anneeScolaire.getDateDebut() + " au " + anneeScolaire.getDateFin() + ").");
        }
        // La saisie des notes se termine souvent après la fin de la période (copies à corriger) :
        // la date limite peut dépasser la fin de période, mais pas l'année scolaire.
        if (periode.getDateLimiteSaisieNotes().isBefore(periode.getDateDebut())) {
            throw new RegleGestionException("La date limite de saisie des notes ne peut pas précéder le début de la période.");
        }
        if (periode.getDateLimiteSaisieNotes().isAfter(anneeScolaire.getDateFin())) {
            throw new RegleGestionException("La date limite de saisie des notes doit rester dans l'année scolaire (au plus tard le "
                    + anneeScolaire.getDateFin() + ").");
        }
    }

    /**
     * Deux périodes d'une même année ne peuvent pas se chevaucher, sauf si l'établissement l'a
     * autorisé (paramétrage des périodes). Les bornes sont incluses : une période qui finit le 31/12
     * et la suivante qui commence le 01/01 ne se chevauchent pas, mais deux périodes qui partagent
     * le même jour, si.
     */
    private void verifierChevauchement(Periode periode, UUID idExclu) {
        if (periode.getAnneeScolaire() == null || periode.getDateDebut() == null || periode.getDateFin() == null) {
            return;
        }
        if (getParametrage().chevauchementAutorise()) {
            return;
        }
        periodeRepository.findByAnneeScolaireIdOrderByDateDebutAsc(periode.getAnneeScolaire().getId()).stream()
                .filter(autre -> idExclu == null || !autre.getId().equals(idExclu))
                .filter(autre -> !periode.getDateDebut().isAfter(autre.getDateFin())
                        && !autre.getDateDebut().isAfter(periode.getDateFin()))
                .findFirst()
                .ifPresent(autre -> {
                    throw new RegleGestionException("Cette période chevauche « " + autre.getLibelle() + " » (du "
                            + autre.getDateDebut().format(FORMAT_DATE) + " au " + autre.getDateFin().format(FORMAT_DATE)
                            + "). Modifiez les dates, ou autorisez le chevauchement dans le paramétrage des périodes.");
                });
    }

    private static final java.time.format.DateTimeFormatter FORMAT_DATE = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @Override
    @Transactional(readOnly = true)
    public com.gestionscolaire.dto.ParametragePeriodesDto getParametrage() {
        UUID etablissementId = TenantContext.get();
        boolean autorise = etablissementId != null && etablissementRepository.findById(etablissementId)
                .map(e -> e.isPeriodesChevauchementAutorise())
                .orElse(false);
        return new com.gestionscolaire.dto.ParametragePeriodesDto(autorise);
    }

    @Override
    public com.gestionscolaire.dto.ParametragePeriodesDto modifierParametrage(com.gestionscolaire.dto.ParametragePeriodesDto dto) {
        UUID etablissementId = TenantContext.get();
        var etablissement = etablissementRepository.findById(etablissementId)
                .orElseThrow(() -> new ResourceNotFoundException("Établissement", etablissementId));
        etablissement.setPeriodesChevauchementAutorise(dto.chevauchementAutorise());
        etablissementRepository.save(etablissement);
        return new com.gestionscolaire.dto.ParametragePeriodesDto(etablissement.isPeriodesChevauchementAutorise());
    }

    @Override
    @Transactional(readOnly = true)
    public Periode findById(UUID id) {
        Periode periode = periodeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Période", id));
        securityService.verifierMemeEtablissement(periode.getEtablissementId());
        return periode;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Periode> findByAnneeScolaire(UUID anneeScolaireId) {
        return periodeRepository.findByAnneeScolaireIdOrderByDateDebutAsc(anneeScolaireId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean saisieEncoreOuverte(UUID periodeId) {
        Periode periode = findById(periodeId);
        return !LocalDate.now().isAfter(periode.getDateLimiteSaisieNotes());
    }

    @Override
    public Periode marquerFinale(UUID id) {
        Periode nouvelle = findById(id);

        periodeRepository.findByAnneeScolaireIdAndPeriodeFinaleTrue(nouvelle.getAnneeScolaire().getId())
                .filter(actuelle -> !actuelle.getId().equals(id))
                .ifPresent(actuelle -> {
                    actuelle.setPeriodeFinale(false);
                    periodeRepository.save(actuelle);
                });

        nouvelle.setPeriodeFinale(true);
        return periodeRepository.save(nouvelle);
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        periodeRepository.deleteById(id);
    }
}
