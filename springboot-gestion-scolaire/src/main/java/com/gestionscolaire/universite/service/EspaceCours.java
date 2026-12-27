package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.AffectationCours;
import com.gestionscolaire.universite.model.ContenuCours;
import com.gestionscolaire.universite.model.Ec;
import com.gestionscolaire.universite.model.Groupe;
import com.gestionscolaire.universite.model.GroupeMembre;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.NatureUe;
import com.gestionscolaire.universite.model.Seance;
import com.gestionscolaire.universite.model.SeanceGroupe;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.Situation;
import com.gestionscolaire.universite.model.Ue;
import com.gestionscolaire.universite.repository.AffectationCoursRepository;
import com.gestionscolaire.universite.repository.EcRepository;
import com.gestionscolaire.universite.repository.GroupeMembreRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.SeanceGroupeRepository;
import com.gestionscolaire.universite.repository.SeanceRepository;
import com.gestionscolaire.universite.repository.UeRepository;
import com.gestionscolaire.universite.service.ReferentielNotes.Cours;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Qui entre dans un cours, et à qui s'adresse ce qu'on y dépose (EF-CRS-02). */
@Component
@RequiredArgsConstructor
class EspaceCours {

    private final ReferentielNotes referentielNotes;
    private final AffectationCoursRepository affectationRepository;
    private final EcRepository ecRepository;
    private final UeRepository ueRepository;
    private final SeanceRepository seanceRepository;
    private final SeanceGroupeRepository seanceGroupeRepository;
    private final GroupeMembreRepository membreRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final AnneeUniversitaireService anneeService;
    private final JustificatifService justificatifService;
    private final SituationService situationService;
    private final ListeAppel listeAppel;
    private final UeReconnues ueReconnues;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    /** inscription : celle de l'étudiant connecté, absente pour le personnel. groupes : ceux dont il est membre. */
    record Acces(Cours cours, InscriptionUniversitaire inscription, Set<UUID> groupes) {

        boolean etudiant() {
            return inscription != null;
        }
    }

    // --- Personnel ---

    Acces enseignement(UUID anneeId, UUID ecId) {
        return new Acces(referentielNotes.accessible(anneeId, ecId), null, Set.of());
    }

    Acces enseignement(ContenuCours contenu) {
        return enseignement(contenu.getAnneeId(), ec(contenu).getId());
    }

    /** L'enseignant corrige ce qu'il a écrit ; ce qu'a laissé un collègue parti du cours revient à ses successeurs. */
    boolean modifiable(Cours cours, ContenuCours contenu, Utilisateur utilisateur) {
        if (!referentielNotes.estEnseignant() || anneeService.estCloturee(cours.annee().getId())) {
            return false;
        }
        return utilisateur.getId().equals(contenu.getAuteurId()) || referentielNotes.enseignants(cours).stream().map(Enseignant::getUtilisateur)
                .filter(Objects::nonNull).noneMatch(u -> u.getId().equals(contenu.getAuteurId()));
    }

    /** Cours d'un contenu que la personne connectée peut changer. */
    Cours modifiable(ContenuCours contenu) {
        Cours cours = enseignement(contenu).cours();
        anneeService.nonCloturee(cours.annee().getId());
        if (!modifiable(cours, contenu, contexte.utilisateur())) {
            throw new RegleGestionException("Seul l'enseignant qui l'a ajouté peut le modifier.");
        }
        return cours;
    }

    /** Groupes de l'enseignant connecté dans ce cours. */
    List<Groupe> siens(Cours cours) {
        Set<UUID> siens = referentielNotes.siennes(cours).stream().map(AffectationCours::getGroupeId).collect(Collectors.toSet());
        return cours.groupes().stream().filter(g -> siens.contains(g.getId())).toList();
    }

    /** Séances publiées et maintenues du cours, dans l'ordre. */
    List<Seance> seances(Cours cours) {
        List<UUID> ecs = ecRepository.findByEtablissementIdAndCodeIgnoreCase(TenantContext.get(), cours.code()).stream().map(Ec::getId).toList();
        return seanceRepository.findByAnneeIdAndEcIdInAndPublieeTrueAndOccupeTrueOrderByDebutAsc(cours.annee().getId(), ecs);
    }

    /** Séances données par l'enseignant connecté. */
    List<Seance> sesSeances(Cours cours) {
        Set<UUID> moi = referentielNotes.siennes(cours).stream().map(AffectationCours::getEnseignantId).collect(Collectors.toSet());
        return seances(cours).stream().filter(s -> moi.contains(s.getEnseignantId())).toList();
    }

    /**
     * Refuse un groupe ou une séance qui ne sont pas à l'enseignant connecté. Rend la séance choisie, sauf si rien ne change :
     * on corrige un titre même si la séance a été reportée depuis.
     */
    Seance verifierCible(Cours cours, ContenuCours contenu, UUID groupeId, UUID seanceId) {
        if (contenu.getId() != null && Objects.equals(contenu.getGroupeId(), groupeId) && Objects.equals(contenu.getSeanceId(), seanceId)) {
            return null;
        }
        if (groupeId != null && seanceId != null) {
            throw new RegleGestionException("Choisissez une séance ou un groupe, pas les deux.");
        }
        if (groupeId != null && siens(cours).stream().noneMatch(g -> g.getId().equals(groupeId))) {
            throw new RegleGestionException("Ce groupe ne vous est pas confié pour ce cours.");
        }
        return seanceId == null ? null : sesSeances(cours).stream().filter(s -> s.getId().equals(seanceId)).findFirst()
                .orElseThrow(() -> new RegleGestionException("Cette séance n'est pas l'une des vôtres pour ce cours."));
    }

    // --- Étudiant ---

    /** Cours de l'étudiant connecté, pour les années qui ne sont pas clôturées. */
    List<Acces> suivis() {
        return suivis(null, null);
    }

    Acces suivi(UUID anneeId, String code) {
        return suivis(anneeId, code.toUpperCase()).stream().findFirst().orElseThrow(() -> new ResourceNotFoundException("Cours introuvable."));
    }

    Acces suivi(UUID anneeId, UUID ecId) {
        Ec ec = ecRepository.findById(ecId).orElseThrow(() -> new ResourceNotFoundException("EC", ecId));
        securityService.verifierMemeEtablissement(ec.getEtablissementId());
        return suivi(anneeId, ReferentielNotes.code(ec));
    }

    /** Le cours d'un contenu qui s'adresse à l'étudiant connecté. */
    Acces suivi(ContenuCours contenu) {
        securityService.verifierMemeEtablissement(contenu.getEtablissementId());
        Acces acces = suivi(contenu.getAnneeId(), contenu.getEcCode());
        if (!concerne(contenu, acces.groupes(), groupesDesSeances(List.of(contenu)))) {
            throw new ResourceNotFoundException("Cours introuvable.");
        }
        return acces;
    }

    /** Une année et un code choisis, ou tous. */
    private List<Acces> suivis(UUID anneeId, String code) {
        Eleve eleve = justificatifService.etudiantConnecte();
        if (situationService.situation(eleve) != Situation.PRESENT) {
            return List.of();
        }
        Map<String, Acces> acces = new LinkedHashMap<>();
        for (InscriptionUniversitaire i : inscriptionRepository.findByEleveId(eleve.getId())) {
            if (i.getStatut() != StatutInscription.VALIDEE || anneeId != null && !anneeId.equals(i.getAnneeId()) || anneeService.estCloturee(i.getAnneeId())) {
                continue;
            }
            AnneeScolaire annee = anneeService.annee(i.getAnneeId());
            Set<UUID> groupes = membreRepository.findByInscriptionId(i.getId()).stream().map(GroupeMembre::getGroupeId).collect(Collectors.toSet());
            ecs(i, groupes).forEach((c, ec) -> {
                if (code == null || code.equals(c)) {
                    acces.computeIfAbsent(annee.getId() + c, cle -> new Acces(referentielNotes.cours(annee, ec), i, groupes));
                }
            });
        }
        return acces.values().stream().sorted(Comparator.comparing((Acces a) -> a.cours().annee().getDateDebut()).reversed()
                .thenComparing(a -> a.cours().ue().getSemestre()).thenComparing(a -> a.cours().ec().getCode())).toList();
    }

    /** EC de l'année d'études de l'étudiant, et ceux des groupes d'une autre année où il a été placé ; sans les options qu'il n'a pas choisies ni les UE qui lui sont reconnues. */
    private Map<String, Ec> ecs(InscriptionUniversitaire i, Set<UUID> groupes) {
        Map<String, Ec> ecs = new LinkedHashMap<>();
        Set<UUID> ues = ueRepository.findByMaquetteIdOrderBySemestreAscCodeAsc(i.getMaquetteId()).stream()
                .filter(ue -> (ue.getSemestre() + 1) / 2 == i.getNiveau()).map(Ue::getId).collect(Collectors.toSet());
        ecRepository.findByMaquetteIdOrderByCodeAsc(i.getMaquetteId()).stream().filter(ec -> ues.contains(ec.getUeId())).forEach(ec -> ecs.put(ReferentielNotes.code(ec), ec));
        ecRepository.findAllById(affectationRepository.findByGroupeIdIn(groupes).stream().map(AffectationCours::getEcId).distinct().toList())
                .forEach(ec -> ecs.putIfAbsent(ReferentielNotes.code(ec), ec));
        Set<String> choix = listeAppel.choix(List.of(i.getId())).getOrDefault(i.getId(), Set.of());
        Map<UUID, Set<String>> dispenses = ueReconnues.dispenses(List.of(i.getId()));
        Set<UUID> ecartees = ueRepository.findAllById(ecs.values().stream().map(Ec::getUeId).distinct().toList()).stream()
                .filter(ue -> ue.getNature() == NatureUe.OPTIONNELLE && !choix.contains(ue.getCode()) || UeReconnues.dispense(dispenses, i.getId(), ue.getCode())).map(Ue::getId).collect(Collectors.toSet());
        ecs.values().removeIf(ec -> ecartees.contains(ec.getUeId()));
        return ecs;
    }

    // --- Destinataires ---

    Map<UUID, Set<UUID>> groupesDesSeances(Collection<? extends ContenuCours> contenus) {
        return groupesDe(contenus.stream().map(ContenuCours::getSeanceId).filter(Objects::nonNull).toList());
    }

    Map<UUID, Set<UUID>> groupesDe(Collection<UUID> seances) {
        return seances.isEmpty() ? Map.of() : seanceGroupeRepository.findBySeanceIdIn(new HashSet<>(seances)).stream()
                .collect(Collectors.groupingBy(SeanceGroupe::getSeanceId, Collectors.mapping(SeanceGroupe::getGroupeId, Collectors.toSet())));
    }

    static boolean concerne(ContenuCours c, Set<UUID> groupes, Map<UUID, Set<UUID>> seances) {
        if (c.getSeanceId() != null) {
            return !Collections.disjoint(seances.getOrDefault(c.getSeanceId(), Set.of()), groupes);
        }
        return c.getGroupeId() == null || groupes.contains(c.getGroupeId());
    }

    /** Étudiants du cours à qui ce contenu s'adresse. */
    List<ReferentielNotes.Etudiant> destinataires(Cours cours, ContenuCours contenu) {
        Map<UUID, Set<UUID>> seances = groupesDesSeances(List.of(contenu));
        return referentielNotes.etudiants(cours).stream()
                .filter(e -> concerne(contenu, e.groupes().stream().map(Groupe::getId).collect(Collectors.toSet()), seances)).toList();
    }

    /** « Tout le cours », « TD1 » ou « CM1, séance du 12/01/2027 ». */
    Function<ContenuCours, String> cibles(Cours cours, Collection<? extends ContenuCours> contenus) {
        Map<UUID, Set<UUID>> seances = groupesDesSeances(contenus);
        Map<UUID, Seance> dates = seanceRepository.findAllById(seances.keySet()).stream().collect(Collectors.toMap(Seance::getId, Function.identity()));
        return c -> {
            if (c.getSeanceId() != null) {
                return nommer(cours, seances.getOrDefault(c.getSeanceId(), Set.of())) + ", séance du " + dates.get(c.getSeanceId()).getDebut().format(ControlePlanning.DATE);
            }
            return c.getGroupeId() == null ? "Tout le cours" : nommer(cours, Set.of(c.getGroupeId()));
        };
    }

    static String nommer(Cours cours, Set<UUID> groupes) {
        List<String> noms = ReferentielNotes.noms(cours.groupes().stream().filter(g -> groupes.contains(g.getId())).toList());
        return noms.isEmpty() ? "Un groupe" : String.join(", ", noms);
    }

    private Ec ec(ContenuCours contenu) {
        securityService.verifierMemeEtablissement(contenu.getEtablissementId());
        return ecRepository.findByEtablissementIdAndCodeIgnoreCase(TenantContext.get(), contenu.getEcCode()).stream().filter(referentielNotes::valide).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Cours introuvable."));
    }
}
