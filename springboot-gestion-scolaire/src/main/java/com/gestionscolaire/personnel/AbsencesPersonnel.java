package com.gestionscolaire.personnel;

import com.gestionscolaire.acces.DetenteursDroit;
import com.gestionscolaire.acces.DroitEcole;
import com.gestionscolaire.dto.PersonnelDtos.AbsencePersonnelDto;
import com.gestionscolaire.dto.PersonnelDtos.AbsencePersonnelSaisieDto;
import com.gestionscolaire.dto.PersonnelDtos.ReponseAbsenceDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.frais.Francs;
import com.gestionscolaire.model.AbsencePersonnel;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.enums.StatutAbsencePersonnel;
import com.gestionscolaire.repository.AbsencePersonnelRepository;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.service.NotificationInterneService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

/** Absences et permissions des enseignants (PER-04) ; le remplacement de leurs cours se fait dans l'emploi du temps. */
@Service
@RequiredArgsConstructor
@Transactional
public class AbsencesPersonnel {

    private final AbsencePersonnelRepository repository;
    private final EnseignantRepository enseignantRepository;
    private final NotificationInterneService notifications;
    private final DetenteursDroit personnel;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public List<AbsencePersonnelDto> entre(LocalDate du, LocalDate au) {
        if (au.isBefore(du) || du.plusYears(1).isBefore(au)) {
            throw new RegleGestionException("Choisissez une période d'un an au plus.");
        }
        return repository.entre(TenantContext.get(), du, au).stream().map(AbsencesPersonnel::presenter).toList();
    }

    @Transactional(readOnly = true)
    public List<AbsencePersonnelDto> de(UUID enseignantId) {
        return repository.findByEnseignantIdOrderByDateDebutDesc(enseignantId).stream().map(AbsencesPersonnel::presenter).toList();
    }

    /** Déclarée par l'enseignant : elle attend une réponse. */
    public void declarer(UUID enseignantId, AbsencePersonnelSaisieDto dto) {
        AbsencePersonnel a = enregistrer(enseignantId, dto, StatutAbsencePersonnel.DECLAREE);
        personnel.prevenir(DroitEcole.ENSEIGNANTS_ABSENCES, "Absence déclarée", ContratsPersonnel.nom(a.getEnseignant()) + " sera absent(e) " + quand(a) + ". Répondez dans « Heures et absences ».", "/ecole/personnel/absences");
    }

    /** Notée par l'école : elle est acceptée. */
    public void noter(AbsencePersonnelSaisieDto dto) {
        if (dto.enseignantId() == null) {
            throw new RegleGestionException("Choisissez un enseignant.");
        }
        AbsencePersonnel a = enregistrer(dto.enseignantId(), dto, StatutAbsencePersonnel.ACCEPTEE);
        a.setDecideePar(auteur.utilisateur());
        auteur.tracer("ABSENCE_PERSONNEL", "Enseignant", a.getEnseignant().getId(), null, quand(a));
    }

    private AbsencePersonnel enregistrer(UUID enseignantId, AbsencePersonnelSaisieDto dto, StatutAbsencePersonnel statut) {
        if (dto.dateFin().isBefore(dto.dateDebut())) {
            throw new RegleGestionException("La fin de l'absence doit être après son début.");
        }
        if (ChronoUnit.DAYS.between(dto.dateDebut(), dto.dateFin()) > 366 || dto.dateDebut().isBefore(LocalDate.now().minusYears(1)) || dto.dateFin().isAfter(LocalDate.now().plusYears(2))) {
            throw new RegleGestionException("Vérifiez les dates : une absence dure un an au plus.");
        }
        Enseignant e = enseignantRepository.findById(enseignantId).orElseThrow(() -> new ResourceNotFoundException("Enseignant", enseignantId));
        if (repository.entre(TenantContext.get(), dto.dateDebut(), dto.dateFin()).stream().anyMatch(a -> a.getEnseignant().getId().equals(e.getId()) && a.getStatut() != StatutAbsencePersonnel.REFUSEE)) {
            throw new RegleGestionException("Une absence est déjà notée sur ces jours.");
        }
        return repository.save(AbsencePersonnel.builder().enseignant(e).dateDebut(dto.dateDebut()).dateFin(dto.dateFin()).motif(dto.motif()).detail(dto.detail() == null || dto.detail().isBlank() ? null : dto.detail().trim())
                .statut(statut).declareeLe(LocalDateTime.now()).build());
    }

    public void repondre(UUID id, ReponseAbsenceDto dto) {
        AbsencePersonnel a = absence(id);
        a.setStatut(dto.accepter() ? StatutAbsencePersonnel.ACCEPTEE : StatutAbsencePersonnel.REFUSEE);
        a.setReponse(dto.reponse() == null || dto.reponse().isBlank() ? null : dto.reponse().trim());
        if (!dto.accepter() && a.getReponse() == null) {
            throw new RegleGestionException("Écrivez pourquoi l'absence est refusée.");
        }
        a.setDecideePar(auteur.utilisateur());
        auteur.tracer("ABSENCE_PERSONNEL", "Enseignant", a.getEnseignant().getId(), null, a.getStatut() + ", " + quand(a));
        if (a.getEnseignant().getUtilisateur() != null) {
            notifications.signaler(a.getEnseignant().getUtilisateur(), dto.accepter() ? "Votre absence est acceptée" : "Votre absence est refusée", "Absence " + quand(a) + (a.getReponse() == null ? "." : " : " + a.getReponse()), "/ecole/mon-dossier", null);
        }
    }

    /** enseignantId : l'enseignant retire sa propre demande, tant qu'elle est sans réponse. */
    public void supprimer(UUID id, UUID enseignantId) {
        AbsencePersonnel a = absence(id);
        if (enseignantId != null) {
            if (!a.getEnseignant().getId().equals(enseignantId)) {
                throw new ResourceNotFoundException("Absence", id);
            }
            if (a.getStatut() != StatutAbsencePersonnel.DECLAREE) {
                throw new RegleGestionException("L'école a déjà répondu. Voyez la direction pour changer cette absence.");
            }
        }
        repository.delete(a);
        auteur.tracer("ABSENCE_PERSONNEL_RETIREE", "Enseignant", a.getEnseignant().getId(), a.getStatut() + ", " + quand(a), null);
    }

    private static String quand(AbsencePersonnel a) {
        return a.getDateDebut().equals(a.getDateFin()) ? "le " + Francs.DATE.format(a.getDateDebut()) : "du " + Francs.DATE.format(a.getDateDebut()) + " au " + Francs.DATE.format(a.getDateFin());
    }

    private static AbsencePersonnelDto presenter(AbsencePersonnel a) {
        return new AbsencePersonnelDto(a.getId(), a.getEnseignant().getId(), ContratsPersonnel.nom(a.getEnseignant()), a.getDateDebut(), a.getDateFin(), a.getMotif(), a.getDetail(), a.getStatut(), a.getReponse());
    }

    private AbsencePersonnel absence(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Absence", id));
    }
}
