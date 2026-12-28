package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Salle;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.Ec;
import com.gestionscolaire.universite.model.Formation;
import com.gestionscolaire.universite.model.Groupe;
import com.gestionscolaire.universite.model.Seance;
import com.gestionscolaire.universite.model.SeanceGroupe;
import com.gestionscolaire.universite.model.StatutSeance;
import com.gestionscolaire.universite.repository.AffectationCoursRepository;
import com.gestionscolaire.universite.repository.AppelRepository;
import com.gestionscolaire.universite.repository.GroupeRepository;
import com.gestionscolaire.universite.repository.HeureValideeRepository;
import com.gestionscolaire.universite.repository.SeanceGroupeRepository;
import com.gestionscolaire.universite.repository.SeanceRepository;
import com.gestionscolaire.universite.service.ControlePlanning.Cible;
import com.gestionscolaire.universite.web.PlanningDtos.FiltrePlanningDto;
import com.gestionscolaire.universite.web.PlanningDtos.OccurrenceDto;
import com.gestionscolaire.universite.web.PlanningDtos.PlanningDto;
import com.gestionscolaire.universite.web.PlanningDtos.PublicationDto;
import com.gestionscolaire.universite.web.PlanningDtos.PublicationResultatDto;
import com.gestionscolaire.universite.web.PlanningDtos.RattrapageDto;
import com.gestionscolaire.universite.web.PlanningDtos.RetraitDto;
import com.gestionscolaire.universite.web.PlanningDtos.SeanceDto;
import com.gestionscolaire.universite.web.PlanningDtos.SeanceSaisieDto;
import com.gestionscolaire.universite.web.PlanningDtos.VerificationDto;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Emploi du temps : séances, séries, publication, reports et rattrapages (EF-EDT-01 à 05, 08 et 09). */
@Service
@RequiredArgsConstructor
@Transactional
public class PlanningService {

    private static final int DUREE_MIN_MINUTES = 30;
    private static final int DUREE_MAX_MINUTES = 8 * 60;
    private static final int JOURS_AFFICHES_MAX = 370;

    private final HeureValideeRepository heureValideeRepository;
    private final SeanceRepository seanceRepository;
    private final SeanceGroupeRepository seanceGroupeRepository;
    private final GroupeRepository groupeRepository;
    private final AffectationCoursRepository affectationRepository;
    private final AppelRepository appelRepository;
    private final EnseignantRepository enseignantRepository;
    private final EtablissementRepository etablissementRepository;
    private final AnneeUniversitaireService anneeService;
    private final StructureService structureService;
    private final ReferentielPlanning referentiel;
    private final ControlePlanning controle;
    private final VueSeances vue;
    private final AlertePlanning alerte;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    @Transactional(readOnly = true)
    public PlanningDto lister(FiltrePlanningDto f) {
        List<Seance> seances = seances(f);
        boolean unSemestre = f.formation() != null && f.semestre() != null;
        return new PlanningDto(vue.presenter(seances), vue.joursFeries(f.du(), f.au()),
                unSemestre ? referentiel.periode(f.annee(), f.formation(), f.semestre()) : null,
                unSemestre ? brouillons(f.annee(), f.formation(), f.semestre()).size() : 0);
    }

    private List<Seance> seances(FiltrePlanningDto f) {
        anneeService.annee(f.annee());
        verifierDates(f.du(), f.au());
        List<Seance> seances = seanceRepository.findByAnneeIdAndDebutBetweenOrderByDebutAsc(f.annee(), f.du().atStartOfDay(), f.au().atTime(LocalTime.MAX));
        if (f.enseignant() != null) {
            return seances.stream().filter(s -> s.getEnseignantId().equals(f.enseignant())).toList();
        }
        if (f.salle() != null) {
            return seances.stream().filter(s -> s.getSalleId().equals(f.salle())).toList();
        }
        if (f.formation() == null || f.semestre() == null) {
            return seances;
        }
        // Un étudiant de TD suit aussi le CM de son groupe : on montre les groupes qui ont des étudiants en commun.
        Set<UUID> voulus = groupes(f.annee(), f.formation(), f.semestre()).stream().filter(g -> f.groupe() == null || g.getId().equals(f.groupe()))
                .flatMap(g -> f.groupe() == null ? Stream.of(g.getId()) : referentiel.groupesLies(List.of(g)).stream()).collect(Collectors.toSet());
        Map<UUID, List<Groupe>> groupes = vue.groupes(seances);
        return seances.stream().filter(s -> groupes.getOrDefault(s.getId(), List.of()).stream().anyMatch(g -> voulus.contains(g.getId()))).toList();
    }

    static void verifierDates(LocalDate du, LocalDate au) {
        if (au.isBefore(du) || ChronoUnit.DAYS.between(du, au) > JOURS_AFFICHES_MAX) {
            throw new RegleGestionException("Choisissez une période d'un an au plus, dont la fin suit le début.");
        }
    }

    // --- Saisie ---

    /** Dit, date par date, si la séance peut être placée. */
    @Transactional(readOnly = true)
    public VerificationDto verifier(SeanceSaisieDto dto, UUID seanceId) {
        Cible cible = cible(dto);
        List<OccurrenceDto> occurrences = dto.dates().stream().distinct().sorted().map(d -> new OccurrenceDto(d,
                controle.probleme(cible, d.atTime(dto.heureDebut()), d.atTime(dto.heureFin()), seanceId))).toList();
        long possibles = occurrences.stream().filter(o -> o.probleme() == null).count();
        return new VerificationDto(occurrences, possibles == 0 ? List.of()
                : controle.avertissements(cible, (int) possibles * minutes(dto.heureDebut(), dto.heureFin()), seanceId == null ? List.of() : List.of(seanceId)));
    }

    /** Crée une séance par date, ou aucune si l'une d'elles ne peut pas être placée. */
    public List<SeanceDto> creer(SeanceSaisieDto dto) {
        Cible cible = cible(dto);
        List<LocalDate> dates = dto.dates().stream().distinct().sorted().toList();
        confirmer(dto.confirme(), cible, dates.size() * minutes(dto.heureDebut(), dto.heureFin()), List.of());
        UUID serie = dates.size() > 1 ? UUID.randomUUID() : null;
        List<Seance> seances = new ArrayList<>();
        for (LocalDate date : dates) {
            seances.add(placer(Seance.builder().anneeId(dto.anneeId()).serieId(serie).type(cible.groupes().get(0).getType())
                    .remplacement(remplacement(dto, cible)).build(), cible, date.atTime(dto.heureDebut()), date.atTime(dto.heureFin())));
        }
        contexte.tracer("CREATION_SEANCE", "Seance", seances.get(0).getId(), null, decrire(seances.get(0), cible)
                + (serie == null ? "" : " ; " + seances.size() + " séances jusqu'au " + dates.get(dates.size() - 1).format(ControlePlanning.DATE)));
        return vue.presenter(seances);
    }

    /** suivantes : applique le changement aux séances suivantes de la série ; sinon la séance quitte sa série. */
    public List<SeanceDto> modifier(UUID id, SeanceSaisieDto dto, boolean suivantes) {
        Seance seance = planifiee(id);
        if (!dto.anneeId().equals(seance.getAnneeId())) {
            throw new RegleGestionException("Une séance ne change pas d'année.");
        }
        if (dto.dates().size() != 1) {
            throw new RegleGestionException("Une séance déplacée n'a qu'une date.");
        }
        Cible cible = cible(dto);
        LocalDate avant = seance.getDebut().toLocalDate();
        LocalDate apres = dto.dates().get(0);
        List<Seance> cibles = suivantes ? suite(seance) : List.of(seance);
        if (cibles.size() > 1 && !lundi(avant).equals(lundi(apres))) {
            throw new RegleGestionException("Pour déplacer toute la série, gardez la même semaine : changez le jour ou l'heure.");
        }
        confirmer(dto.confirme(), cible, cibles.size() * minutes(dto.heureDebut(), dto.heureFin()), cibles.stream().map(Seance::getId).toList());
        long decalage = ChronoUnit.DAYS.between(avant, apres);
        Map<UUID, List<Groupe>> anciensGroupes = vue.groupes(cibles);
        String premiere = decrire(seance, anciensGroupes.get(id));
        Set<UUID> concernes = anciensGroupes.values().stream().flatMap(List::stream).map(Groupe::getId).collect(Collectors.toSet());
        concernes.addAll(cible.groupes().stream().map(Groupe::getId).toList());
        Set<UUID> enseignants = cibles.stream().map(Seance::getEnseignantId).collect(Collectors.toSet());
        enseignants.add(dto.enseignantId());
        boolean publiee = cibles.stream().anyMatch(Seance::isPubliee);
        for (Seance s : cibles) {
            LocalDate date = s.getDebut().toLocalDate().plusDays(decalage);
            s.setType(cible.groupes().get(0).getType());
            s.setRemplacement(remplacement(dto, cible));
            if (!suivantes) {
                s.setSerieId(null);
            }
            seanceGroupeRepository.deleteAllInBatch(seanceGroupeRepository.findBySeanceIdIn(List.of(s.getId())));
            placer(s, cible, date.atTime(dto.heureDebut()), date.atTime(dto.heureFin()));
        }
        String nouvelle = decrire(seance, cible);
        contexte.tracer("MODIFICATION_SEANCE", "Seance", id, premiere, nouvelle + (cibles.size() > 1 ? " ; et " + (cibles.size() - 1) + " suivantes" : ""));
        if (publiee) {
            alerte.prevenir(concernes, enseignants, "Emploi du temps modifié", "Séance changée : " + premiere + ". Désormais : " + nouvelle
                    + etSuivantes(cibles.size()) + ".");
        }
        return vue.presenter(cibles);
    }

    /** Une séance jamais publiée disparaît ; une séance publiée reste affichée comme annulée. */
    public void retirer(UUID id, RetraitDto dto) {
        Seance seance = planifiee(id);
        List<Seance> cibles = dto.suivantes() ? suite(seance) : List.of(seance);
        List<Seance> publiees = cibles.stream().filter(Seance::isPubliee).toList();
        Map<UUID, List<Groupe>> groupes = vue.groupes(cibles);
        String description = decrire(seance, groupes.get(id));
        if (!publiees.isEmpty()) {
            String motif = exiger(dto.motif(), "Cette séance est publiée : indiquez le motif de l'annulation.");
            publiees.forEach(s -> {
                s.setStatut(StatutSeance.ANNULEE);
                s.setMotif(motif);
            });
            prevenir(publiees, groupes, "Séance annulée", "Annulée : " + description
                    + etSuivantes(publiees.size()) + ". Motif : " + motif);
        }
        seanceRepository.deleteAll(cibles.stream().filter(s -> !s.isPubliee()).toList());
        contexte.tracer("RETRAIT_SEANCE", "Seance", id, description, cibles.size() + " séance(s), dont " + publiees.size() + " annulée(s)");
    }

    // --- Suivi ---

    public SeanceDto reporter(UUID id, String motif) {
        Seance seance = planifiee(id);
        if (!seance.isPubliee()) {
            throw new RegleGestionException("Cette séance n'est pas encore publiée : déplacez-la simplement.");
        }
        seance.setStatut(StatutSeance.REPORTEE);
        seance.setMotif(motif.trim());
        seanceRepository.saveAndFlush(seance);
        Map<UUID, List<Groupe>> groupes = vue.groupes(List.of(seance));
        String description = decrire(seance, groupes.get(id));
        contexte.tracer("REPORT_SEANCE", "Seance", id, description, motif.trim());
        prevenir(List.of(seance), groupes, "Séance reportée", "Reportée : " + description + ". Motif : " + motif.trim());
        return vue.presenter(seance);
    }

    /** Le rattrapage garde le lien avec la séance reportée ou annulée, et il est publié aussitôt. */
    public SeanceDto rattraper(UUID id, RattrapageDto dto) {
        Seance origine = seance(id);
        anneeService.nonCloturee(origine.getAnneeId());
        if (origine.isOccupe()) {
            throw new RegleGestionException("Seule une séance reportée ou annulée se rattrape.");
        }
        if (seanceRepository.findByOrigineIdIn(List.of(id)).stream().anyMatch(Seance::isOccupe)) {
            throw new RegleGestionException("Cette séance est déjà rattrapée.");
        }
        minutes(dto.heureDebut(), dto.heureFin());
        Cible cible = controle.cible(referentiel.ec(origine.getEcId()), vue.groupes(List.of(origine)).get(id),
                referentiel.enseignantActif(origine.getEnseignantId()), referentiel.salle(dto.salleId()));
        confirmer(dto.confirme(), cible, minutes(dto.heureDebut(), dto.heureFin()), List.of());
        Seance seance = placer(Seance.builder().anneeId(origine.getAnneeId()).type(origine.getType()).remplacement(origine.getRemplacement())
                .origineId(id).publiee(true).build(), cible, dto.date().atTime(dto.heureDebut()), dto.date().atTime(dto.heureFin()));
        String description = decrire(seance, cible);
        contexte.tracer("RATTRAPAGE_SEANCE", "Seance", seance.getId(), decrire(origine, cible.groupes()), description);
        prevenir(List.of(seance), Map.of(seance.getId(), cible.groupes()), "Séance de rattrapage", "Rattrapage de la séance du "
                + origine.getDebut().format(ControlePlanning.DATE) + " : " + description + ".");
        return vue.presenter(seance);
    }

    /** Un enseignant ne déclare que ses propres séances. */
    public SeanceDto declarer(UUID id, boolean faite) {
        Seance seance = seanceAccessible(id);
        anneeService.nonCloturee(seance.getAnneeId());
        if (!seance.isOccupe() || !seance.isPubliee()) {
            throw new RegleGestionException("Seule une séance publiée, ni reportée ni annulée, peut être déclarée faite.");
        }
        if (faite && seance.getFin().isAfter(LocalDateTime.now())) {
            throw new RegleGestionException("Cette séance n'est pas encore terminée.");
        }
        if (!faite) {
            contexte.verrouiller(EtatVacationService.VERROU);
            if (heureValideeRepository.existsById(id)) {
                throw new RegleGestionException("Cette heure est déjà validée : demandez à la direction ou au responsable de la renvoyer.");
            }
        }
        StatutSeance statut = faite ? StatutSeance.FAITE : StatutSeance.PLANIFIEE;
        if (seance.getStatut() != statut) {
            contexte.tracer("DECLARATION_SEANCE", "Seance", id, seance.getStatut().name(), statut.name());
            seance.setStatut(statut);
        }
        return vue.presenter(seance);
    }

    public PublicationResultatDto publier(PublicationDto dto) {
        anneeService.nonCloturee(dto.anneeId());
        Formation formation = structureService.formation(dto.formationId());
        List<Seance> seances = brouillons(dto.anneeId(), dto.formationId(), dto.semestre());
        if (seances.isEmpty()) {
            throw new RegleGestionException("Il n'y a rien de nouveau à publier pour ce semestre.");
        }
        seances.forEach(s -> s.setPubliee(true));
        contexte.tracer("PUBLICATION_PLANNING", "Formation", formation.getId(), null, "semestre " + dto.semestre() + " : " + seances.size() + " séances");
        prevenir(seances, vue.groupes(seances), "Emploi du temps publié", formation.getIntitule() + ", semestre " + dto.semestre()
                + " : " + seances.size() + (seances.size() > 1 ? " séances ajoutées." : " séance ajoutée."));
        return new PublicationResultatDto(seances.size());
    }

    // --- Proposition automatique (EF-EDT-06) ---

    /** Une série au même créneau, à relire avant publication. Chaque date repasse par tous les contrôles. */
    void placerProposition(Groupe groupe, UUID ecId, UUID enseignantId, Salle salle, List<LocalDate> dates, LocalTime debut, LocalTime fin) {
        Cible cible = controle.cible(referentiel.ec(ecId), List.of(groupe), referentiel.enseignantActif(enseignantId), salle);
        UUID serie = dates.size() > 1 ? UUID.randomUUID() : null;
        dates.forEach(date -> placer(Seance.builder().anneeId(groupe.getAnneeId()).serieId(serie).type(groupe.getType()).build(), cible, date.atTime(debut), date.atTime(fin)));
    }

    int effacerBrouillons(UUID anneeId, UUID formationId, int semestre) {
        List<Seance> seances = brouillons(anneeId, formationId, semestre);
        if (seances.isEmpty()) {
            throw new RegleGestionException("Toutes les séances de ce semestre sont publiées : il n'y a rien à effacer.");
        }
        seanceRepository.deleteAll(seances);
        return seances.size();
    }

    // --- Documents (EF-EDT-10) ---

    public record Document(String nom, byte[] contenu) {
    }

    /** Seules les séances publiées sortent de l'application. */
    @Transactional(readOnly = true)
    public Document document(FiltrePlanningDto f, boolean calendrier) {
        List<SeanceDto> seances = vue.presenter(seances(f).stream().filter(Seance::isPubliee).toList());
        return calendrier ? DocumentPlanning.calendrier(seances) : DocumentPlanning.pdf(etablissement(), titre(f, seances), f.du(), f.au(), seances);
    }

    private String titre(FiltrePlanningDto f, List<SeanceDto> seances) {
        if (f.enseignant() != null) {
            return enseignantRepository.findById(f.enseignant()).map(ReferentielPlanning::nom).orElse("");
        }
        if (f.salle() != null) {
            return referentiel.salle(f.salle()).getNom();
        }
        return f.formation() == null ? "Toutes les formations" : structureService.formation(f.formation()).getIntitule()
                + (f.semestre() == null ? "" : ", semestre " + f.semestre())
                + (f.groupe() == null ? "" : ", groupe " + groupeRepository.findById(f.groupe()).map(Groupe::getCode).orElse(""));
    }

    Etablissement etablissement() {
        return etablissementRepository.findById(TenantContext.get()).orElseThrow();
    }

    // --- Outils ---

    private Cible cible(SeanceSaisieDto dto) {
        anneeService.nonCloturee(dto.anneeId());
        minutes(dto.heureDebut(), dto.heureFin());
        Ec ec = referentiel.ec(dto.ecId());
        List<Groupe> groupes = referentiel.groupes(dto.groupeIds(), ec);
        if (!groupes.get(0).getAnneeId().equals(dto.anneeId())) {
            throw new RegleGestionException("Ces groupes ne sont pas de l'année choisie.");
        }
        if (groupes.stream().map(Groupe::getType).distinct().count() > 1) {
            throw new RegleGestionException("Une séance réunit des groupes du même type : CM, TD ou TP.");
        }
        Cible cible = controle.cible(ec, groupes, referentiel.enseignantActif(dto.enseignantId()), referentiel.salle(dto.salleId()));
        if (!affecte(dto, groupes) && (dto.remplacement() == null || dto.remplacement().isBlank())) {
            throw new RegleGestionException(ReferentielPlanning.nom(cible.enseignant()) + " n'est pas affecté à « " + ec.getIntitule()
                    + " » pour ce groupe. Affectez cet enseignant, ou indiquez le motif du remplacement.");
        }
        return cible;
    }

    private boolean affecte(SeanceSaisieDto dto, List<Groupe> groupes) {
        return affectationRepository.findByEcIdAndGroupeIdIn(dto.ecId(), groupes.stream().map(Groupe::getId).toList()).stream()
                .anyMatch(a -> a.getEnseignantId().equals(dto.enseignantId()));
    }

    /** Le remplacement n'est gardé que s'il en est un. */
    private String remplacement(SeanceSaisieDto dto, Cible cible) {
        return affecte(dto, cible.groupes()) ? null : dto.remplacement().trim();
    }

    private void confirmer(boolean confirme, Cible cible, int minutes, List<UUID> remplacees) {
        List<String> avertissements = confirme ? List.of() : controle.avertissements(cible, minutes, remplacees);
        if (!avertissements.isEmpty()) {
            throw new RegleGestionException("À confirmer avant d'enregistrer. " + String.join(" ", avertissements));
        }
    }

    private Seance placer(Seance seance, Cible cible, LocalDateTime debut, LocalDateTime fin) {
        String probleme = controle.probleme(cible, debut, fin, seance.getId());
        if (probleme != null) {
            throw new RegleGestionException("Le " + debut.format(ControlePlanning.DATE) + " : " + probleme);
        }
        seance.setEcId(cible.ec().getId());
        seance.setEnseignantId(cible.enseignant().getId());
        seance.setSalleId(cible.salle().getId());
        seance.setDebut(debut);
        seance.setFin(fin);
        try {
            Seance enregistree = seanceRepository.saveAndFlush(seance);
            seanceGroupeRepository.saveAllAndFlush(cible.groupes().stream().map(g -> SeanceGroupe.builder().seanceId(enregistree.getId())
                    .groupeId(g.getId()).debut(debut).fin(fin).occupe(true).build()).toList());
            return enregistree;
        } catch (DataIntegrityViolationException e) {
            throw new RegleGestionException("Le créneau du " + debut.format(ControlePlanning.DATE) + " vient d'être pris par une autre séance. Actualisez l'emploi du temps.");
        }
    }

    private void prevenir(List<Seance> seances, Map<UUID, List<Groupe>> groupes, String titre, String message) {
        alerte.prevenir(seances.stream().flatMap(s -> groupes.get(s.getId()).stream()).map(Groupe::getId).collect(Collectors.toSet()),
                seances.stream().map(Seance::getEnseignantId).collect(Collectors.toSet()), titre, message);
    }

    private List<Seance> brouillons(UUID anneeId, UUID formationId, int semestre) {
        List<UUID> groupes = groupes(anneeId, formationId, semestre).stream().map(Groupe::getId).toList();
        return seanceRepository.findAllById(seanceGroupeRepository.findByGroupeIdIn(groupes).stream().map(SeanceGroupe::getSeanceId).distinct().toList())
                .stream().filter(s -> !s.isPubliee()).toList();
    }

    private List<Groupe> groupes(UUID anneeId, UUID formationId, int semestre) {
        return groupeRepository.findByAnneeIdOrderByFormationIdAscSemestreAscTypeAscCodeAsc(anneeId).stream()
                .filter(g -> g.getFormationId().equals(formationId) && g.getSemestre() == semestre).toList();
    }

    private List<Seance> suite(Seance seance) {
        return seance.getSerieId() == null ? List.of(seance)
                : seanceRepository.findBySerieIdAndDebutGreaterThanEqualOrderByDebutAsc(seance.getSerieId(), seance.getDebut()).stream()
                        .filter(s -> s.getStatut() == StatutSeance.PLANIFIEE && !appelRepository.existsById(s.getId())).toList();
    }

    private Seance seance(UUID id) {
        Seance seance = seanceRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Séance", id));
        securityService.verifierMemeEtablissement(seance.getEtablissementId());
        return seance;
    }

    /** Un enseignant n'accède qu'à ses propres séances ; le personnel, à toutes. */
    Seance seanceAccessible(UUID id) {
        Seance seance = seance(id);
        Utilisateur utilisateur = contexte.utilisateur();
        if (utilisateur != null && utilisateur.getRole() == Role.ENSEIGNANT && enseignantRepository.findByUtilisateurId(utilisateur.getId())
                .map(Enseignant::getId).filter(seance.getEnseignantId()::equals).isEmpty()) {
            throw new ResourceNotFoundException("Séance", id);
        }
        return seance;
    }

    private Seance planifiee(UUID id) {
        Seance seance = seance(id);
        anneeService.nonCloturee(seance.getAnneeId());
        if (seance.getStatut() != StatutSeance.PLANIFIEE) {
            throw new RegleGestionException("Cette séance est déjà faite, reportée ou annulée : elle ne change plus.");
        }
        if (appelRepository.existsById(id)) {
            throw new RegleGestionException("L'appel de cette séance est déjà fait : elle ne change plus. S'il a été fait par erreur, effacez-le d'abord.");
        }
        return seance;
    }

    private static int minutes(LocalTime debut, LocalTime fin) {
        long minutes = Duration.between(debut, fin).toMinutes();
        if (minutes < DUREE_MIN_MINUTES || minutes > DUREE_MAX_MINUTES) {
            throw new RegleGestionException(minutes <= 0 ? "La séance doit se terminer après son début." : "Une séance dure entre 30 minutes et 8 heures.");
        }
        return (int) minutes;
    }

    private static LocalDate lundi(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private static String etSuivantes(int seances) {
        return switch (seances) {
            case 1 -> "";
            case 2 -> ", et la séance suivante";
            default -> ", et les " + (seances - 1) + " séances suivantes";
        };
    }

    private static String exiger(String texte, String message) {
        if (texte == null || texte.isBlank()) {
            throw new RegleGestionException(message);
        }
        return texte.trim();
    }

    private String decrire(Seance s, Cible cible) {
        return decrire(s, cible.groupes());
    }

    private String decrire(Seance s, List<Groupe> groupes) {
        return "« " + referentiel.ec(s.getEcId()).getIntitule() + " » (" + ReferentielPlanning.nommer(s.getType(), groupes.stream().map(Groupe::getCode).toList())
                + "), le " + s.getDebut().format(ControlePlanning.DATE) + " de " + s.getDebut().format(ControlePlanning.HEURE) + " à "
                + s.getFin().format(ControlePlanning.HEURE) + ", " + ReferentielPlanning.nommer(referentiel.salle(s.getSalleId()));
    }
}
