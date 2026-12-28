package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.universite.model.Ec;
import com.gestionscolaire.universite.model.GroupeMembre;
import com.gestionscolaire.universite.model.InscriptionUe;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.NatureUe;
import com.gestionscolaire.universite.model.Seance;
import com.gestionscolaire.universite.model.SeanceGroupe;
import com.gestionscolaire.universite.model.Situation;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.Ue;
import com.gestionscolaire.universite.repository.EcRepository;
import com.gestionscolaire.universite.repository.GroupeMembreRepository;
import com.gestionscolaire.universite.repository.InscriptionUeRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.SeanceGroupeRepository;
import com.gestionscolaire.universite.repository.SeanceRepository;
import com.gestionscolaire.universite.repository.UeRepository;
import com.gestionscolaire.universite.web.PlanningDtos.PlanningDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Séances publiées qui concernent l'étudiant ou l'enseignant connecté. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MonPlanningService {

    private final SeanceRepository seanceRepository;
    private final SeanceGroupeRepository seanceGroupeRepository;
    private final GroupeMembreRepository membreRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final InscriptionUeRepository inscriptionUeRepository;
    private final EcRepository ecRepository;
    private final UeRepository ueRepository;
    private final EleveRepository eleveRepository;
    private final EnseignantRepository enseignantRepository;
    private final SituationService situationService;
    private final UeReconnues ueReconnues;
    private final PlanningService planningService;
    private final VueSeances vue;
    private final ContexteUniversite contexte;

    public PlanningDto lister(LocalDate du, LocalDate au) {
        return new PlanningDto(vue.presenter(seances(du, au)), vue.joursFeries(du, au), null, 0);
    }

    public PlanningService.Document document(LocalDate du, LocalDate au, boolean calendrier) {
        var seances = vue.presenter(seances(du, au));
        Utilisateur utilisateur = contexte.utilisateur();
        return calendrier ? DocumentPlanning.calendrier(seances) : DocumentPlanning.pdf(planningService.etablissement(),
                utilisateur.getPrenom() + " " + utilisateur.getNom(), du, au, seances);
    }

    private List<Seance> seances(LocalDate du, LocalDate au) {
        PlanningService.verifierDates(du, au);
        LocalDateTime debut = du.atStartOfDay();
        LocalDateTime fin = au.atTime(LocalTime.MAX);
        Utilisateur utilisateur = contexte.utilisateur();
        if (utilisateur.getRole() == Role.ENSEIGNANT) {
            UUID enseignantId = enseignantRepository.findByUtilisateurId(utilisateur.getId())
                    .orElseThrow(() -> new RegleGestionException("Ce compte n'est rattaché à aucune fiche d'enseignant.")).getId();
            return seanceRepository.findByEnseignantIdAndDebutBetweenOrderByDebutAsc(enseignantId, debut, fin).stream().filter(Seance::isPubliee).toList();
        }
        Eleve eleve = eleveRepository.findByUtilisateurId(utilisateur.getId())
                .orElseThrow(() -> new RegleGestionException("Ce compte n'est rattaché à aucun dossier d'étudiant."));
        if (situationService.situation(eleve) != Situation.PRESENT) {
            return List.of();
        }
        return inscriptionRepository.findByEleveId(eleve.getId()).stream().filter(i -> i.getStatut() == StatutInscription.VALIDEE)
                .flatMap(i -> seances(i, debut, fin).stream()).sorted(Comparator.comparing(Seance::getDebut)).toList();
    }

    /** Séances des groupes de l'étudiant, sans celles d'une UE optionnelle qu'il n'a pas choisie, ou d'une UE qui lui est reconnue. */
    private List<Seance> seances(InscriptionUniversitaire inscription, LocalDateTime debut, LocalDateTime fin) {
        List<UUID> groupes = membreRepository.findByInscriptionId(inscription.getId()).stream().map(GroupeMembre::getGroupeId).toList();
        List<Seance> seances = seanceRepository.findAllById(seanceGroupeRepository.findByGroupeIdIn(groupes).stream()
                        .filter(l -> !l.getDebut().isBefore(debut) && !l.getDebut().isAfter(fin)).map(SeanceGroupe::getSeanceId).distinct().toList())
                .stream().filter(Seance::isPubliee).toList();
        Map<UUID, UUID> ues = ecRepository.findAllById(seances.stream().map(Seance::getEcId).distinct().toList()).stream()
                .collect(Collectors.toMap(Ec::getId, Ec::getUeId));
        Set<String> choisies = ueRepository.findAllById(inscriptionUeRepository.findByInscriptionId(inscription.getId()).stream()
                .map(InscriptionUe::getUeId).toList()).stream().map(Ue::getCode).collect(Collectors.toSet());
        Map<UUID, Set<String>> dispenses = ueReconnues.dispenses(List.of(inscription.getId()));
        Set<UUID> nonSuivies = ueRepository.findAllById(ues.values()).stream()
                .filter(ue -> ue.getNature() == NatureUe.OPTIONNELLE && !choisies.contains(ue.getCode()) || UeReconnues.dispense(dispenses, inscription.getId(), ue.getCode())).map(Ue::getId).collect(Collectors.toSet());
        return seances.stream().filter(s -> !nonSuivies.contains(ues.get(s.getEcId()))).toList();
    }
}
