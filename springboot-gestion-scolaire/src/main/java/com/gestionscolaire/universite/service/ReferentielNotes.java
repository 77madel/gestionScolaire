package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.AffectationCours;
import com.gestionscolaire.universite.model.ControleNotes;
import com.gestionscolaire.universite.model.Ec;
import com.gestionscolaire.universite.model.Formation;
import com.gestionscolaire.universite.model.Groupe;
import com.gestionscolaire.universite.model.GroupeMembre;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.Maquette;
import com.gestionscolaire.universite.model.NatureUe;
import com.gestionscolaire.universite.model.ReglesEvaluation;
import com.gestionscolaire.universite.model.StatutControle;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.StatutMaquette;
import com.gestionscolaire.universite.model.Ue;
import com.gestionscolaire.universite.repository.AffectationCoursRepository;
import com.gestionscolaire.universite.repository.ControleNotesRepository;
import com.gestionscolaire.universite.repository.EcRepository;
import com.gestionscolaire.universite.repository.GroupeMembreRepository;
import com.gestionscolaire.universite.repository.GroupeRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.MaquetteRepository;
import com.gestionscolaire.universite.repository.UeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Un cours noté est un EC pour une année. Son code le désigne : il ne change pas d'une version de maquette à l'autre,
 * alors que des étudiants de versions différentes peuvent suivre ensemble le même EC.
 */
@Component
@RequiredArgsConstructor
class ReferentielNotes {

    private final EcRepository ecRepository;
    private final UeRepository ueRepository;
    private final MaquetteRepository maquetteRepository;
    private final AffectationCoursRepository affectationRepository;
    private final GroupeRepository groupeRepository;
    private final GroupeMembreRepository membreRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final EleveRepository eleveRepository;
    private final EnseignantRepository enseignantRepository;
    private final ControleNotesRepository controleRepository;
    private final ReferentielPlanning referentiel;
    private final AnneeUniversitaireService anneeService;
    private final StructureService structureService;
    private final ListeAppel listeAppel;
    private final UeReconnues ueReconnues;
    private final ContexteUniversite contexte;

    /** groupes : ceux où un enseignant est chargé de cet EC. */
    record Cours(AnneeScolaire annee, Ec ec, Ue ue, Maquette maquette, Formation formation, Set<UUID> maquettes,
                 List<AffectationCours> affectations, List<Groupe> groupes) {

        String code() {
            return ReferentielNotes.code(ec);
        }

        int poidsControleContinu() {
            return ReferentielNotes.poidsControleContinu(ec, maquette);
        }
    }

    /** groupes : ceux du cours dont l'étudiant est membre. */
    record Etudiant(InscriptionUniversitaire inscription, Eleve eleve, List<Groupe> groupes) {

        UUID id() {
            return inscription.getId();
        }
    }

    static String code(Ec ec) {
        return ec.getCode().toUpperCase(Locale.ROOT);
    }

    static int poidsControleContinu(Ec ec, Maquette maquette) {
        return poidsControleContinu(ec, maquette.getRegles());
    }

    static int poidsControleContinu(Ec ec, ReglesEvaluation regles) {
        return ec.getPoidsControleContinu() == null ? regles.getPoidsControleContinu() : ec.getPoidsControleContinu();
    }

    // --- Cours ---

    /** Le cours, si la personne connectée y a accès : un enseignant n'atteint que les siens. */
    Cours accessible(UUID anneeId, UUID ecId) {
        Cours cours = cours(anneeService.annee(anneeId), referentiel.ec(ecId));
        if (estEnseignant() && siennes(cours).isEmpty()) {
            throw new ResourceNotFoundException("EC", ecId);
        }
        return cours;
    }

    Cours cours(AnneeScolaire annee, Ec ec) {
        Maquette maquette = maquetteRepository.findById(ec.getMaquetteId()).orElseThrow();
        if (!validee(maquette)) {
            throw new RegleGestionException("La maquette de cet EC n'est pas encore validée.");
        }
        Map<UUID, Ec> versions = ecRepository.findByEtablissementIdAndCodeIgnoreCase(TenantContext.get(), ec.getCode()).stream()
                .collect(Collectors.toMap(Ec::getId, Function.identity()));
        List<AffectationCours> affectations = affectationRepository.findByEcIdIn(versions.keySet());
        List<Groupe> groupes = groupeRepository.findAllById(affectations.stream().map(AffectationCours::getGroupeId).distinct().toList()).stream()
                .filter(g -> g.getAnneeId().equals(annee.getId())).sorted(Comparator.comparing(Groupe::getType).thenComparing(Groupe::getCode)).toList();
        Set<UUID> groupeIds = groupes.stream().map(Groupe::getId).collect(Collectors.toSet());
        return new Cours(annee, ec, ueRepository.findById(ec.getUeId()).orElseThrow(), maquette, structureService.formation(maquette.getFormationId()),
                versions.values().stream().map(Ec::getMaquetteId).collect(Collectors.toSet()),
                affectations.stream().filter(a -> groupeIds.contains(a.getGroupeId())).toList(), groupes);
    }

    boolean valide(Ec ec) {
        return validee(maquetteRepository.findById(ec.getMaquetteId()).orElseThrow());
    }

    private static boolean validee(Maquette maquette) {
        return maquette.getStatut() == StatutMaquette.VALIDEE || maquette.getStatut() == StatutMaquette.ARCHIVEE;
    }

    /** Cours suivis par les inscrits d'un semestre, et ceux confiés à un enseignant. La version la plus récente représente les autres. */
    List<Cours> semestre(UUID anneeId, UUID formationId, int semestre) {
        AnneeScolaire annee = anneeService.annee(anneeId);
        structureService.formation(formationId);
        List<InscriptionUniversitaire> inscrits = inscrits(anneeId, formationId, semestre);
        Set<UUID> maquettes = inscrits.stream().map(InscriptionUniversitaire::getMaquetteId).collect(Collectors.toSet());
        List<UUID> groupes = groupeRepository.findByAnneeIdOrderByFormationIdAscSemestreAscTypeAscCodeAsc(anneeId).stream()
                .filter(g -> g.getFormationId().equals(formationId) && g.getSemestre() == semestre).map(Groupe::getId).toList();
        Set<UUID> confies = affectationRepository.findByGroupeIdIn(groupes).stream().map(AffectationCours::getEcId).collect(Collectors.toSet());
        Map<String, Ec> ecs = new LinkedHashMap<>();
        for (Maquette m : maquetteRepository.findByFormationIdOrderByVersionDesc(formationId)) {
            Set<UUID> ues = ueRepository.findByMaquetteIdOrderBySemestreAscCodeAsc(m.getId()).stream().filter(ue -> ue.getSemestre() == semestre)
                    .map(Ue::getId).collect(Collectors.toSet());
            ecRepository.findByMaquetteIdOrderByCodeAsc(m.getId()).stream()
                    .filter(ec -> ues.contains(ec.getUeId()) && (maquettes.contains(m.getId()) || confies.contains(ec.getId())))
                    .forEach(ec -> ecs.putIfAbsent(code(ec), ec));
        }
        return ecs.values().stream().map(ec -> cours(annee, ec))
                .sorted(Comparator.comparing((Cours c) -> c.ue().getCode()).thenComparing(c -> c.ec().getCode())).toList();
    }

    /** Cours de l'enseignant connecté, pour les années qui ne sont pas clôturées. */
    List<Cours> miens() {
        UUID enseignantId = enseignantConnecte();
        List<AffectationCours> affectations = enseignantId == null ? List.of() : affectationRepository.findByEnseignantId(enseignantId);
        Map<UUID, Groupe> groupes = groupeRepository.findAllById(affectations.stream().map(AffectationCours::getGroupeId).distinct().toList()).stream()
                .filter(g -> !anneeService.estCloturee(g.getAnneeId())).collect(Collectors.toMap(Groupe::getId, Function.identity()));
        Map<String, Cours> cours = new LinkedHashMap<>();
        for (AffectationCours a : affectations) {
            Groupe g = groupes.get(a.getGroupeId());
            Ec ec = g == null ? null : ecRepository.findById(a.getEcId()).orElseThrow();
            if (ec != null && !cours.containsKey(g.getAnneeId() + code(ec))) {
                cours.put(g.getAnneeId() + code(ec), cours(anneeService.annee(g.getAnneeId()), ec));
            }
        }
        return cours.values().stream().sorted(Comparator.comparing((Cours c) -> c.annee().getDateDebut()).reversed()
                .thenComparing(c -> c.ue().getSemestre()).thenComparing(c -> c.ec().getCode())).toList();
    }

    // --- Étudiants ---

    /** Étudiants présents qui suivent ce cours : inscrits de l'année d'études, et membres venus d'une autre année, sans ceux à qui l'UE est reconnue. */
    List<Etudiant> etudiants(Cours cours) {
        Map<UUID, List<UUID>> groupes = membreRepository.findByGroupeIdIn(cours.groupes().stream().map(Groupe::getId).toList()).stream()
                .collect(Collectors.groupingBy(GroupeMembre::getInscriptionId, Collectors.mapping(GroupeMembre::getGroupeId, Collectors.toList())));
        Set<UUID> ids = new HashSet<>(groupes.keySet());
        inscrits(cours.annee().getId(), cours.formation().getId(), cours.ue().getSemestre()).stream()
                .filter(i -> cours.maquettes().contains(i.getMaquetteId())).forEach(i -> ids.add(i.getId()));
        Set<UUID> actives = listeAppel.actives(ids);
        if (cours.ue().getNature() == NatureUe.OPTIONNELLE) {
            Map<UUID, Set<String>> choix = listeAppel.choix(actives);
            actives = actives.stream().filter(i -> choix.getOrDefault(i, Set.of()).contains(cours.ue().getCode())).collect(Collectors.toSet());
        }
        Map<UUID, Set<String>> dispenses = ueReconnues.dispenses(actives);
        List<InscriptionUniversitaire> inscriptions = inscriptionRepository.findAllById(actives).stream()
                .filter(i -> !UeReconnues.dispense(dispenses, i.getId(), cours.ue().getCode())).toList();
        Map<UUID, Eleve> eleves = eleves(inscriptions);
        return inscriptions.stream().map(i -> {
            List<UUID> siens = groupes.getOrDefault(i.getId(), List.of());
            return new Etudiant(i, eleves.get(i.getEleveId()), cours.groupes().stream().filter(g -> siens.contains(g.getId())).toList());
        }).sorted(Comparator.comparing((Etudiant e) -> e.eleve().getNom(), String.CASE_INSENSITIVE_ORDER)
                .thenComparing(e -> e.eleve().getPrenom(), String.CASE_INSENSITIVE_ORDER).thenComparing(e -> e.eleve().getMatricule())).toList();
    }

    /** Ceux que la personne connectée peut noter : un enseignant voit ses groupes, et les étudiants qui n'en ont aucun. */
    List<Etudiant> visibles(Cours cours, List<Etudiant> etudiants) {
        if (!estEnseignant()) {
            return etudiants;
        }
        Set<UUID> siens = siennes(cours).stream().map(AffectationCours::getGroupeId).collect(Collectors.toSet());
        return etudiants.stream().filter(e -> e.groupes().isEmpty() || e.groupes().stream().anyMatch(g -> siens.contains(g.getId()))).toList();
    }

    Map<UUID, Eleve> eleves(Collection<InscriptionUniversitaire> inscriptions) {
        return eleveRepository.findAllById(inscriptions.stream().map(InscriptionUniversitaire::getEleveId).distinct().toList()).stream()
                .collect(Collectors.toMap(Eleve::getId, Function.identity()));
    }

    private List<InscriptionUniversitaire> inscrits(UUID anneeId, UUID formationId, int semestre) {
        return inscriptionRepository.findByAnneeIdAndFormationIdAndNiveauAndStatut(anneeId, formationId, (semestre + 1) / 2, StatutInscription.VALIDEE);
    }

    // --- Enseignants et contrôle ---

    boolean estEnseignant() {
        Utilisateur utilisateur = contexte.utilisateur();
        return utilisateur != null && utilisateur.getRole() == Role.ENSEIGNANT;
    }

    List<Enseignant> enseignants(Cours cours) {
        return enseignantRepository.findAllById(cours.affectations().stream().map(AffectationCours::getEnseignantId).distinct().toList()).stream()
                .sorted(Comparator.comparing(ReferentielPlanning::nom)).toList();
    }

    List<AffectationCours> siennes(Cours cours) {
        UUID enseignantId = enseignantConnecte();
        return cours.affectations().stream().filter(a -> a.getEnseignantId().equals(enseignantId)).toList();
    }

    UUID enseignantConnecte() {
        UUID utilisateurId = contexte.utilisateurId();
        return utilisateurId == null ? null : enseignantRepository.findByUtilisateurId(utilisateurId).map(Enseignant::getId).orElse(null);
    }

    /** Sans ligne en base, la saisie est en cours. */
    ControleNotes controle(Cours cours, int session) {
        return controleRepository.findByAnneeIdAndEcCodeAndSession(cours.annee().getId(), cours.code(), session)
                .orElseGet(() -> ControleNotes.builder().anneeId(cours.annee().getId()).ecCode(cours.code()).session(session).build());
    }

    boolean saisieOuverte(Cours cours, int session) {
        return controle(cours, session).getStatut() == StatutControle.SAISIE;
    }

    static List<String> noms(Collection<Groupe> groupes) {
        List<String> noms = new ArrayList<>();
        groupes.forEach(g -> noms.add(ReferentielPlanning.nommer(g.getType(), List.of(g.getCode()))));
        return noms;
    }
}
