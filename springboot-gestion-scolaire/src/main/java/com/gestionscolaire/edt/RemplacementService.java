package com.gestionscolaire.edt;

import com.gestionscolaire.absences.JoursNonTravaillesService;
import com.gestionscolaire.dto.EdtDtos.AbsenceEnseignantDto;
import com.gestionscolaire.dto.EdtDtos.CandidatDto;
import com.gestionscolaire.dto.EdtDtos.ChoixDto;
import com.gestionscolaire.dto.EdtDtos.CoursTouchesDto;
import com.gestionscolaire.dto.EdtDtos.DeplacementDto;
import com.gestionscolaire.dto.EdtDtos.ModificationDto;
import com.gestionscolaire.edt.DisponibiliteService.Disponibilites;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.frais.Francs;
import com.gestionscolaire.model.AbsencePersonnel;
import com.gestionscolaire.model.enums.MotifAbsencePersonnel;
import com.gestionscolaire.model.enums.StatutAbsencePersonnel;
import com.gestionscolaire.repository.AbsencePersonnelRepository;
import com.gestionscolaire.model.Absence;
import com.gestionscolaire.model.AffectationEnseignant;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.CreneauEdt;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.PlageHoraire;
import com.gestionscolaire.model.Salle;
import com.gestionscolaire.model.enums.JourSemaine;
import com.gestionscolaire.model.enums.StatutCompte;
import com.gestionscolaire.model.enums.TypeAbsence;
import com.gestionscolaire.repository.AbsenceRepository;
import com.gestionscolaire.repository.AffectationEnseignantRepository;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.repository.CreneauEdtRepository;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.SalleRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Ce qui change un jour précis : enseignant absent, remplacé, cours déplacé (EDT-06, EDT-10). */
@Service
@RequiredArgsConstructor
@Transactional
public class RemplacementService {

    private static final int JOURS_MAX = 31;

    private final AbsenceRepository repository;
    private final CreneauEdtRepository coursRepository;
    private final EnseignantRepository enseignantRepository;
    private final AffectationEnseignantRepository affectationRepository;
    private final AnneeScolaireRepository anneeRepository;
    private final SalleRepository salleRepository;
    private final DisponibiliteService disponibilites;
    private final JoursNonTravaillesService calendrier;
    private final AbsencePersonnelRepository congesRepository;
    private final AnnonceEdt annonces;
    private final AuteurCourant auteur;

    /** Un cours tel qu'il a vraiment lieu ce jour-là. */
    public record Occupation(CreneauEdt creneau, PlageHoraire heure, Enseignant enseignant, Salle salle) {
    }

    /** Cours de l'école ce jour-là, remplacements et déplacements compris, sans ceux qui n'ont pas lieu. */
    @Transactional(readOnly = true)
    public List<Occupation> occupations(LocalDate date) {
        List<Occupation> cours = new ArrayList<>();
        JourSemaine jour = HoraireService.jour(date);
        AnneeScolaire annee = annee(date);
        if (jour == null || annee == null || calendrier.ferme(date).isPresent()) {
            return cours;
        }
        Map<UUID, Absence> partis = new LinkedHashMap<>();
        for (Absence a : repository.findModifications(TenantContext.get(), date, date)) {
            if (a.getDate().equals(date)) {
                partis.put(a.getCreneau().getId(), a);
            }
            if (a.getType() == TypeAbsence.DEPLACEMENT && date.equals(a.getNouvelleDate())) {
                cours.add(new Occupation(a.getCreneau(), new PlageHoraire(jour, a.getNouvelHeureDebut(), a.getNouvelHeureFin()), a.getCreneau().getEnseignant(), a.getNouvelleSalle()));
            }
        }
        for (CreneauEdt c : coursRepository.findEnVigueur(annee.getId(), TenantContext.get(), date)) {
            Absence a = partis.get(c.getId());
            if (c.getJourSemaine() == jour && (a == null || a.getType() == TypeAbsence.REMPLACEMENT)) {
                cours.add(new Occupation(c, c.plage(), a == null ? c.getEnseignant() : a.getEnseignantRemplacant(), c.getSalle()));
            }
        }
        cours.sort(Comparator.comparing(o -> o.heure().debut()));
        return cours;
    }

    @Transactional(readOnly = true)
    public List<Occupation> duJour(UUID enseignantId, LocalDate date) {
        return occupations(date).stream().filter(o -> o.enseignant().getId().equals(enseignantId)).toList();
    }

    /** Cours de l'enseignant sur ces jours, et ceux qui peuvent le remplacer à chaque fois. */
    @Transactional(readOnly = true)
    public List<CoursTouchesDto> coursTouches(UUID enseignantId, LocalDate debut, LocalDate fin) {
        verifierJours(debut, fin);
        List<Enseignant> actifs = enseignantRepository.findByEtablissementId(TenantContext.get()).stream().filter(e -> e.getStatut() == StatutCompte.ACTIF && !e.getId().equals(enseignantId)).toList();
        Map<UUID, List<AffectationEnseignant>> affectations = new LinkedHashMap<>();
        Disponibilites peuvent = null;
        AnneeScolaire connue = null;
        List<CoursTouchesDto> touches = new ArrayList<>();
        for (LocalDate jour = debut; !jour.isAfter(fin); jour = jour.plusDays(1)) {
            AnneeScolaire annee = annee(jour);
            if (annee == null || calendrier.ferme(jour).isPresent()) {
                continue;
            }
            if (connue == null || !connue.getId().equals(annee.getId())) {
                connue = annee;
                peuvent = disponibilites.pour(annee.getId());
                affectations = affectationRepository.findByAnneeScolaireIdAndEtablissementId(annee.getId(), TenantContext.get()).stream().collect(Collectors.groupingBy(a -> a.getEnseignant().getId()));
            }
            List<Occupation> occupations = occupations(jour);
            Map<UUID, Absence> deja = modifications(jour).stream().filter(a -> a.getEnseignant() != null).collect(Collectors.toMap(a -> a.getCreneau().getId(), a -> a, (a, b) -> a));
            Set<UUID> absents = deja.values().stream().map(a -> a.getEnseignant().getId()).collect(Collectors.toSet());
            absents.addAll(enConge(jour));
            for (List<CreneauEdt> cours : coursDe(enseignantId, annee, jour, deja)) {
                CreneauEdt c = cours.get(0);
                List<CandidatDto> candidats = new ArrayList<>();
                for (Enseignant e : actifs) {
                    UUID actuel = remplacant(deja.get(c.getId()));
                    boolean pris = occupations.stream().anyMatch(o -> o.enseignant().getId().equals(e.getId()) && !o.creneau().getId().equals(c.getId())
                            && !(c.getCodeRegroupement() != null && c.getCodeRegroupement().equals(o.creneau().getCodeRegroupement())) && o.heure().chevauche(c.plage()));
                    if (!e.getId().equals(actuel) && (pris || absents.contains(e.getId()) || !peuvent.peut(e.getId(), c.plage()))) {
                        continue;
                    }
                    List<AffectationEnseignant> siennes = affectations.getOrDefault(e.getId(), List.of());
                    candidats.add(new CandidatDto(e.getId(), ControleEdt.nom(e),
                            c.getMatiere().getLibelle().equalsIgnoreCase(e.getSpecialite()) || siennes.stream().anyMatch(a -> a.getMatiere().getId().equals(c.getMatiere().getId())),
                            siennes.stream().anyMatch(a -> a.getClasse().getId().equals(c.getClasse().getId())),
                            (int) occupations.stream().filter(o -> o.enseignant().getId().equals(e.getId())).count()));
                }
                candidats.sort(Comparator.comparing(CandidatDto::competent).thenComparing(CandidatDto::connaitLaClasse).reversed().thenComparing(CandidatDto::coursCeJour).thenComparing(CandidatDto::enseignant));
                touches.add(new CoursTouchesDto(c.getId(), jour, classes(cours), c.getMatiere().getLibelle(), c.getHeureDebut(), c.getHeureFin(), c.getSalle().getNom(), remplacant(deja.get(c.getId())), candidats));
            }
        }
        return touches;
    }

    /** Cours de son emploi du temps ce jour-là, même s'il est déjà noté absent ; les classes réunies ensemble. */
    private List<List<CreneauEdt>> coursDe(UUID enseignantId, AnneeScolaire annee, LocalDate jour, Map<UUID, Absence> deja) {
        Set<UUID> deplaces = modifications(jour).stream().filter(a -> a.getType() == TypeAbsence.DEPLACEMENT && a.getDate().equals(jour)).map(a -> a.getCreneau().getId()).collect(Collectors.toSet());
        return List.copyOf(coursRepository.findEnVigueur(annee.getId(), TenantContext.get(), jour).stream()
                .filter(c -> c.getEnseignant().getId().equals(enseignantId) && c.getJourSemaine() == HoraireService.jour(jour) && !deplaces.contains(c.getId()))
                .collect(Collectors.groupingBy(c -> c.getCodeRegroupement() == null ? c.getId().toString() : c.getCodeRegroupement(), LinkedHashMap::new, Collectors.toList())).values());
    }

    public List<ModificationDto> noterAbsence(AbsenceEnseignantDto dto) {
        verifierJours(dto.debut(), dto.fin());
        Enseignant absent = enseignant(dto.enseignantId());
        Set<UUID> classes = new HashSet<>(), avecRemplacant = new HashSet<>();
        Map<UUID, List<String>> remplacements = new LinkedHashMap<>();
        Map<UUID, Enseignant> remplacants = new LinkedHashMap<>();
        for (ChoixDto choix : dto.cours()) {
            if (choix.date().isBefore(dto.debut()) || choix.date().isAfter(dto.fin())) {
                throw new RegleGestionException("Le " + Francs.DATE.format(choix.date()) + " n'est pas dans la période d'absence.");
            }
            List<CreneauEdt> cours = coursDuJour(choix.creneauId(), choix.date());
            CreneauEdt c = cours.get(0);
            if (!c.getEnseignant().getId().equals(absent.getId())) {
                throw new RegleGestionException("Ce cours n'est pas donné par " + ControleEdt.nom(absent) + ".");
            }
            Enseignant remplacant = choix.remplacantId() == null ? null : enseignant(choix.remplacantId());
            retirerModifications(cours, choix.date());
            if (remplacant != null) {
                verifierLibre(remplacant, choix.date(), c.plage(), cours);
            }
            for (CreneauEdt k : cours) {
                repository.save(modification(remplacant == null ? TypeAbsence.ABSENCE_ENSEIGNANT : TypeAbsence.REMPLACEMENT, k, choix.date(), dto.motif()).enseignant(absent).enseignantRemplacant(remplacant).build());
            }
            repository.flush();
            if (!choix.date().isBefore(LocalDate.now())) {
                cours.forEach(k -> (remplacant == null ? classes : avecRemplacant).add(k.getClasse().getId()));
                if (remplacant != null) {
                    remplacants.put(remplacant.getId(), remplacant);
                    remplacements.computeIfAbsent(remplacant.getId(), k -> new ArrayList<>()).add(classes(cours) + ", " + c.getMatiere().getLibelle() + ", " + occurrence(choix.date(), c.plage()));
                }
            }
        }
        // Notée ici sans avoir été déclarée : elle rejoint quand même les absences du personnel.
        if (congesRepository.entre(TenantContext.get(), dto.debut(), dto.fin()).stream().noneMatch(a -> a.getEnseignant().getId().equals(absent.getId()) && a.getStatut() != StatutAbsencePersonnel.REFUSEE)) {
            congesRepository.save(AbsencePersonnel.builder().enseignant(absent).dateDebut(dto.debut()).dateFin(dto.fin()).motif(MotifAbsencePersonnel.AUTRE).detail(dto.motif() == null || dto.motif().isBlank() ? null : dto.motif().trim())
                    .statut(StatutAbsencePersonnel.ACCEPTEE).declareeLe(LocalDateTime.now()).decideePar(auteur.utilisateur()).build());
        }
        String quand = dto.debut().equals(dto.fin()) ? "le " + Francs.DATE.format(dto.debut()) : "du " + Francs.DATE.format(dto.debut()) + " au " + Francs.DATE.format(dto.fin());
        avecRemplacant.removeAll(classes);
        annonces.familles(classes, "Des cours n'ont pas lieu", "Classe {classe} : des cours changent " + quand + ". Voyez l'emploi du temps.");
        annonces.familles(avecRemplacant, "Un enseignant est remplacé", "Classe {classe} : un autre enseignant fait cours " + quand + ".");
        remplacements.forEach((id, liste) -> annonces.enseignant(remplacants.get(id), "Vous remplacez " + ControleEdt.nom(absent), String.join(" ; ", liste) + "."));
        annonces.enseignant(absent, "Votre absence est notée", "Vos cours sont réorganisés " + quand + ".");
        auteur.tracer("ABSENCE_ENSEIGNANT", "Enseignant", absent.getId(), null, quand + ", " + dto.cours().size() + " cours");
        return lister(dto.debut(), dto.fin());
    }

    public List<ModificationDto> deplacer(DeplacementDto dto) {
        if (!dto.fin().isAfter(dto.debut())) {
            throw new RegleGestionException("L'heure de fin doit être après l'heure de début.");
        }
        if (dto.nouvelleDate().isBefore(LocalDate.now())) {
            throw new RegleGestionException("Le cours doit être déplacé à aujourd'hui ou plus tard.");
        }
        JourSemaine jour = HoraireService.jour(dto.nouvelleDate());
        if (jour == null) {
            throw new RegleGestionException("Il n'y a pas cours le dimanche.");
        }
        List<CreneauEdt> cours = coursDuJour(dto.creneauId(), dto.date());
        CreneauEdt c = cours.get(0);
        AnneeScolaire annee = annee(dto.nouvelleDate());
        if (annee == null || !annee.getId().equals(c.getAnneeScolaire().getId())) {
            throw new RegleGestionException("La nouvelle date doit rester dans l'année scolaire.");
        }
        Salle salle = salleRepository.findById(dto.salleId()).orElseThrow(() -> new ResourceNotFoundException("Salle", dto.salleId()));
        PlageHoraire heure = new PlageHoraire(jour, dto.debut(), dto.fin());
        retirerModifications(cours, dto.date());
        verifierLibre(c.getEnseignant(), dto.nouvelleDate(), heure, cours);
        for (Occupation o : autres(dto.nouvelleDate(), heure, cours, dto.nouvelleDate().equals(dto.date()))) {
            if (cours.stream().anyMatch(k -> k.getClasse().getId().equals(o.creneau().getClasse().getId()))) {
                throw new RegleGestionException("La classe " + o.creneau().getClasse().getNom() + " a déjà " + o.creneau().getMatiere().getLibelle() + " à cette heure.");
            }
            if (o.salle().getId().equals(salle.getId())) {
                throw new RegleGestionException("La salle " + salle.getNom() + " est déjà prise par " + o.creneau().getClasse().getNom() + " à cette heure.");
            }
        }
        for (CreneauEdt k : cours) {
            repository.save(modification(TypeAbsence.DEPLACEMENT, k, dto.date(), dto.motif()).nouvelleDate(dto.nouvelleDate()).nouvelHeureDebut(dto.debut()).nouvelHeureFin(dto.fin()).nouvelleSalle(salle).build());
        }
        repository.flush();
        String message = c.getMatiere().getLibelle() + ", " + occurrence(dto.date(), c.plage()) + ", est déplacé " + occurrence(dto.nouvelleDate(), heure) + ", salle " + salle.getNom() + ".";
        annonces.familles(cours.stream().map(k -> k.getClasse().getId()).toList(), "Un cours est déplacé", "Classe {classe} : " + message);
        annonces.enseignant(c.getEnseignant(), "Un cours est déplacé", classes(cours) + ", " + message);
        auteur.tracer("COURS_DEPLACE", "CreneauEdt", c.getId(), occurrence(dto.date(), c.plage()), occurrence(dto.nouvelleDate(), heure));
        return lister(dto.date().isBefore(dto.nouvelleDate()) ? dto.date() : dto.nouvelleDate(), dto.date().isBefore(dto.nouvelleDate()) ? dto.nouvelleDate() : dto.date());
    }

    /** Le cours redevient normal. */
    public void annuler(UUID id) {
        Absence a = repository.findById(id).filter(x -> x.getEleve() == null).orElseThrow(() -> new ResourceNotFoundException("Changement", id));
        CreneauEdt c = a.getCreneau();
        List<CreneauEdt> cours = memeCours(c);
        LocalDate date = a.getDate();
        Enseignant remplacant = a.getEnseignantRemplacant();
        retirerModifications(cours, date);
        if (!date.isBefore(LocalDate.now())) {
            // Entre-temps, l'enseignant, la classe ou la salle ont pu être pris à cette heure.
            for (Occupation o : autres(date, c.plage(), cours, true)) {
                if (o.enseignant().getId().equals(c.getEnseignant().getId()) || o.salle().getId().equals(c.getSalle().getId())
                        || cours.stream().anyMatch(k -> k.getClasse().getId().equals(o.creneau().getClasse().getId()))) {
                    throw new RegleGestionException("Un autre cours a pris cette place : " + o.creneau().getClasse().getNom() + ", " + o.creneau().getMatiere().getLibelle() + ". Annulez-le d'abord.");
                }
            }
            String message = c.getMatiere().getLibelle() + ", " + occurrence(date, c.plage()) + ", a lieu normalement.";
            annonces.familles(cours.stream().map(k -> k.getClasse().getId()).toList(), "Le cours a lieu normalement", "Classe {classe} : " + message);
            annonces.enseignant(c.getEnseignant(), "Le cours a lieu normalement", classes(cours) + ", " + message);
            if (remplacant != null) {
                annonces.enseignant(remplacant, "Remplacement annulé", classes(cours) + ", " + message);
            }
        }
        auteur.tracer("CHANGEMENT_EDT_ANNULE", "CreneauEdt", c.getId(), a.getType() + " " + occurrence(date, c.plage()), null);
    }

    @Transactional(readOnly = true)
    public List<ModificationDto> lister(LocalDate debut, LocalDate fin) {
        return presenter(repository.findModifications(TenantContext.get(), debut, fin), true);
    }

    /** Pour l'emploi du temps d'une classe ou d'un enseignant, sans le motif de l'absence. */
    @Transactional(readOnly = true)
    public List<ModificationDto> pourLaClasse(UUID classeId, LocalDate debut, LocalDate fin) {
        return presenter(repository.findModifications(TenantContext.get(), debut, fin).stream().filter(a -> a.getCreneau().getClasse().getId().equals(classeId)).toList(), false);
    }

    @Transactional(readOnly = true)
    public List<ModificationDto> pourLEnseignant(UUID enseignantId, LocalDate debut, LocalDate fin) {
        return presenter(repository.findModifications(TenantContext.get(), debut, fin).stream()
                .filter(a -> a.getCreneau().getEnseignant().getId().equals(enseignantId) || enseignantId.equals(remplacant(a))).toList(), false);
    }

    private static List<ModificationDto> presenter(List<Absence> absences, boolean avecMotif) {
        Map<String, List<Absence>> cours = absences.stream().collect(Collectors.groupingBy(a -> a.getDate() + "/" + (a.getCreneau().getCodeRegroupement() == null ? a.getCreneau().getId() : a.getCreneau().getCodeRegroupement()),
                LinkedHashMap::new, Collectors.toList()));
        return cours.values().stream().map(groupe -> {
            Absence a = groupe.get(0);
            CreneauEdt c = a.getCreneau();
            return new ModificationDto(a.getId(), a.getType(), c.getId(), a.getDate(), classes(groupe.stream().map(Absence::getCreneau).toList()), c.getMatiere().getLibelle(), c.getHeureDebut(), c.getHeureFin(),
                    ControleEdt.nom(c.getEnseignant()), a.getEnseignantRemplacant() == null ? null : ControleEdt.nom(a.getEnseignantRemplacant()), a.getNouvelleDate(), a.getNouvelHeureDebut(), a.getNouvelHeureFin(),
                    a.getNouvelleSalle() == null ? null : a.getNouvelleSalle().getNom(), avecMotif ? a.getMotif() : null);
        }).toList();
    }

    private Absence.AbsenceBuilder modification(TypeAbsence type, CreneauEdt cours, LocalDate date, String motif) {
        return Absence.builder().type(type).creneau(cours).date(date).motif(motif == null || motif.isBlank() ? null : motif.trim()).saisiPar(auteur.utilisateur()).dateSaisie(LocalDateTime.now());
    }

    private void verifierLibre(Enseignant enseignant, LocalDate date, PlageHoraire heure, List<CreneauEdt> cours) {
        if (enseignant.getStatut() != StatutCompte.ACTIF) {
            throw new RegleGestionException(ControleEdt.nom(enseignant) + " n'est plus en activité.");
        }
        if (enConge(date).contains(enseignant.getId()) || modifications(date).stream().anyMatch(a -> a.getEnseignant() != null && a.getEnseignant().getId().equals(enseignant.getId()))) {
            throw new RegleGestionException(ControleEdt.nom(enseignant) + " est noté absent ce jour-là.");
        }
        if (!disponibilites.pour(cours.get(0).getAnneeScolaire().getId()).peut(enseignant.getId(), heure)) {
            throw new RegleGestionException(ControleEdt.nom(enseignant) + " n'est pas disponible " + ControleEdt.quand(heure) + ".");
        }
        autres(date, heure, cours, true).stream().filter(o -> o.enseignant().getId().equals(enseignant.getId())).findFirst().ifPresent(o -> {
            throw new RegleGestionException(ControleEdt.nom(enseignant) + " a déjà cours en " + o.creneau().getClasse().getNom() + " à cette heure.");
        });
    }

    /** Ce qui occupe cette heure ce jour-là. sansLui : le cours lui-même ne compte pas. */
    private List<Occupation> autres(LocalDate date, PlageHoraire heure, List<CreneauEdt> cours, boolean sansLui) {
        Set<UUID> lui = sansLui ? cours.stream().map(CreneauEdt::getId).collect(Collectors.toSet()) : Set.of();
        return occupations(date).stream().filter(o -> !lui.contains(o.creneau().getId()) && o.heure().chevauche(heure)).toList();
    }

    /** Enseignants dont l'absence est acceptée ce jour-là. */
    private Set<UUID> enConge(LocalDate jour) {
        return congesRepository.entre(TenantContext.get(), jour, jour).stream().filter(a -> a.getStatut() == StatutAbsencePersonnel.ACCEPTEE).map(a -> a.getEnseignant().getId()).collect(Collectors.toSet());
    }

    private void retirerModifications(List<CreneauEdt> cours, LocalDate date) {
        Set<UUID> ids = cours.stream().map(CreneauEdt::getId).collect(Collectors.toSet());
        repository.deleteAll(modifications(date).stream().filter(a -> a.getDate().equals(date) && ids.contains(a.getCreneau().getId())).toList());
        repository.flush();
    }

    private List<Absence> modifications(LocalDate date) {
        return repository.findModifications(TenantContext.get(), date, date).stream().filter(a -> a.getDate().equals(date)).toList();
    }

    /** Le cours et ses classes réunies, s'il a bien lieu ce jour-là selon l'emploi du temps. */
    private List<CreneauEdt> coursDuJour(UUID creneauId, LocalDate date) {
        CreneauEdt c = coursRepository.findById(creneauId).orElseThrow(() -> new ResourceNotFoundException("Cours", creneauId));
        boolean prevu = c.getJourSemaine() == HoraireService.jour(date)
                && coursRepository.findEnVigueur(c.getAnneeScolaire().getId(), TenantContext.get(), date).stream().anyMatch(k -> k.getId().equals(creneauId));
        if (!prevu) {
            throw new RegleGestionException("Ce cours n'est pas prévu le " + Francs.DATE.format(date) + ".");
        }
        return memeCours(c);
    }

    private List<CreneauEdt> memeCours(CreneauEdt c) {
        return c.getCodeRegroupement() == null ? List.of(c)
                : coursRepository.findByEmploiDuTempsIdOrderByHeureDebut(c.getEmploiDuTemps().getId()).stream().filter(k -> c.getCodeRegroupement().equals(k.getCodeRegroupement())).toList();
    }

    private static UUID remplacant(Absence a) {
        return a == null || a.getEnseignantRemplacant() == null ? null : a.getEnseignantRemplacant().getId();
    }

    private static String classes(List<CreneauEdt> cours) {
        return cours.stream().map(c -> c.getClasse().getNom()).distinct().sorted().collect(Collectors.joining(" + "));
    }

    private static String occurrence(LocalDate date, PlageHoraire heure) {
        return "le " + Francs.DATE.format(date) + " de " + ControleEdt.heure(heure.debut()) + " à " + ControleEdt.heure(heure.fin());
    }

    private static void verifierJours(LocalDate debut, LocalDate fin) {
        if (fin.isBefore(debut)) {
            throw new RegleGestionException("La fin de l'absence doit être après son début.");
        }
        if (ChronoUnit.DAYS.between(debut, fin) >= JOURS_MAX) {
            throw new RegleGestionException("Au-delà de " + JOURS_MAX + " jours, confiez plutôt ses classes à un autre enseignant dans « Affectations ».");
        }
    }

    private Enseignant enseignant(UUID id) {
        return enseignantRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Enseignant", id));
    }

    private AnneeScolaire annee(LocalDate jour) {
        return anneeRepository.findByEtablissementId(TenantContext.get()).stream().filter(a -> !jour.isBefore(a.getDateDebut()) && !jour.isAfter(a.getDateFin()))
                .min(Comparator.comparing(a -> !Objects.equals(a.getStatut(), com.gestionscolaire.model.enums.StatutAnneeScolaire.ACTIVE))).orElse(null);
    }
}
