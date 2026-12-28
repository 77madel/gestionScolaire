package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Salle;
import com.gestionscolaire.model.enums.StatutCompte;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.SalleRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.universite.model.Ec;
import com.gestionscolaire.universite.model.Groupe;
import com.gestionscolaire.universite.model.GroupeMembre;
import com.gestionscolaire.universite.model.PeriodeUniversitaire;
import com.gestionscolaire.universite.model.TypeGroupe;
import com.gestionscolaire.universite.model.TypePeriode;
import com.gestionscolaire.universite.model.Ue;
import com.gestionscolaire.universite.repository.EcRepository;
import com.gestionscolaire.universite.repository.GroupeMembreRepository;
import com.gestionscolaire.universite.repository.GroupeRepository;
import com.gestionscolaire.universite.repository.MaquetteRepository;
import com.gestionscolaire.universite.repository.PeriodeUniversitaireRepository;
import com.gestionscolaire.universite.repository.UeRepository;
import com.gestionscolaire.universite.web.PlanningDtos.PeriodeCoursDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Lit et contrôle ce dont une séance est faite : EC, groupes, enseignant, salle et période de cours. */
@Component
@RequiredArgsConstructor
class ReferentielPlanning {

    private final EcRepository ecRepository;
    private final UeRepository ueRepository;
    private final MaquetteRepository maquetteRepository;
    private final GroupeRepository groupeRepository;
    private final GroupeMembreRepository membreRepository;
    private final PeriodeUniversitaireRepository periodeRepository;
    private final EnseignantRepository enseignantRepository;
    private final SalleRepository salleRepository;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    Ec ec(UUID id) {
        Ec ec = ecRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("EC", id));
        securityService.verifierMemeEtablissement(ec.getEtablissementId());
        return ec;
    }

    Enseignant enseignantActif(UUID id) {
        Enseignant enseignant = enseignantRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Enseignant", id));
        securityService.verifierMemeEtablissement(enseignant.getEtablissementId());
        if (enseignant.getStatut() != StatutCompte.ACTIF) {
            throw new RegleGestionException(nom(enseignant) + " n'est plus en activité.");
        }
        return enseignant;
    }

    /** Fiche de l'enseignant connecté. */
    Enseignant moi() {
        return enseignantRepository.findByUtilisateurId(contexte.utilisateurId())
                .orElseThrow(() -> new RegleGestionException("Ce compte n'est rattaché à aucune fiche d'enseignant. Demandez à la direction de faire le lien."));
    }

    Salle salle(UUID id) {
        Salle salle = salleRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Salle", id));
        securityService.verifierMemeEtablissement(salle.getEtablissementId());
        return salle;
    }

    /** Groupes réunis pour un même EC : même année, même formation, même semestre. */
    List<Groupe> groupes(Collection<UUID> ids, Ec ec) {
        List<Groupe> groupes = groupeRepository.findAllById(new HashSet<>(ids));
        if (groupes.isEmpty() || groupes.size() < new HashSet<>(ids).size()) {
            throw new ResourceNotFoundException("Groupe introuvable.");
        }
        groupes.forEach(g -> securityService.verifierMemeEtablissement(g.getEtablissementId()));
        Groupe premier = groupes.get(0);
        if (groupes.stream().anyMatch(g -> !g.getAnneeId().equals(premier.getAnneeId()) || !g.getFormationId().equals(premier.getFormationId())
                || g.getSemestre() != premier.getSemestre())) {
            throw new RegleGestionException("Les groupes réunis doivent être de la même formation et du même semestre.");
        }
        Ue ue = ueRepository.findById(ec.getUeId()).orElseThrow();
        UUID formationId = maquetteRepository.findById(ec.getMaquetteId()).orElseThrow().getFormationId();
        if (ue.getSemestre() != premier.getSemestre() || !formationId.equals(premier.getFormationId())) {
            throw new RegleGestionException("« " + ec.getIntitule() + " » n'est pas au programme de ce groupe pour ce semestre.");
        }
        return groupes;
    }

    /** Dates de cours d'un semestre : le calendrier de la formation s'il existe, sinon le calendrier commun. */
    PeriodeCoursDto periode(UUID anneeId, UUID formationId, int semestre) {
        return periode(anneeId, formationId, semestre, TypePeriode.COURS);
    }

    PeriodeCoursDto periode(UUID anneeId, UUID formationId, int semestre, TypePeriode type) {
        List<PeriodeUniversitaire> toutes = periodeRepository.findByAnneeId(anneeId);
        UUID calendrier = toutes.stream().anyMatch(p -> formationId.equals(p.getFormationId())) ? formationId : null;
        int parite = semestre % 2 == 1 ? 1 : 2;
        return toutes.stream().filter(p -> Objects.equals(p.getFormationId(), calendrier) && p.getSemestre() == parite && p.getType() == type)
                .findFirst().map(p -> new PeriodeCoursDto(p.getDebut(), p.getFin())).orElse(null);
    }

    /**
     * Ces groupes et ceux qui ont des étudiants en commun avec eux. Un type d'enseignement qui n'a qu'un groupe
     * dans le semestre réunit tout le monde, même avant la répartition des étudiants.
     */
    Set<UUID> groupesLies(List<Groupe> groupes) {
        Groupe premier = groupes.get(0);
        Set<UUID> choisis = groupes.stream().map(Groupe::getId).collect(Collectors.toSet());
        List<Groupe> formation = groupeRepository.findByAnneeIdOrderByFormationIdAscSemestreAscTypeAscCodeAsc(premier.getAnneeId()).stream()
                .filter(g -> g.getFormationId().equals(premier.getFormationId())).toList();
        List<GroupeMembre> membres = membreRepository.findByGroupeIdIn(formation.stream().map(Groupe::getId).toList());
        Set<UUID> etudiants = membres.stream().filter(m -> choisis.contains(m.getGroupeId())).map(GroupeMembre::getInscriptionId)
                .collect(Collectors.toSet());
        Set<UUID> lies = new HashSet<>(choisis);
        membres.stream().filter(m -> etudiants.contains(m.getInscriptionId())).forEach(m -> lies.add(m.getGroupeId()));
        List<Groupe> semestre = formation.stream().filter(g -> g.getSemestre() == premier.getSemestre()).toList();
        for (Groupe choisi : groupes) {
            semestre.stream().filter(g -> g.getType() != choisi.getType() && (seul(semestre, g.getType()) || seul(semestre, choisi.getType())))
                    .forEach(g -> lies.add(g.getId()));
        }
        return lies;
    }

    private static boolean seul(List<Groupe> groupes, TypeGroupe type) {
        return groupes.stream().filter(g -> g.getType() == type).count() == 1;
    }

    static int heuresPrevues(Ec ec, TypeGroupe type) {
        return switch (type) {
            case CM -> ec.getHeuresCm();
            case TD -> ec.getHeuresTd();
            case TP -> ec.getHeuresTp();
        };
    }

    /** « TD A, B », mais « TD1, TD2 » quand le nom du groupe dit déjà son type. */
    static String nommer(TypeGroupe type, List<String> codes) {
        return (codes.stream().allMatch(c -> c.toUpperCase().startsWith(type.name())) ? "" : type + " ") + String.join(", ", codes);
    }

    /** « salle A1 », mais « Salle 12 » quand le nom le dit déjà. */
    static String nommer(Salle salle) {
        return salle.getNom().toLowerCase().startsWith("salle") ? salle.getNom() : "salle " + salle.getNom();
    }

    static String nom(Enseignant enseignant) {
        return enseignant.getPrenom() + " " + enseignant.getNom();
    }
}
