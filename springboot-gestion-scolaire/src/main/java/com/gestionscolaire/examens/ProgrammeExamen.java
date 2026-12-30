package com.gestionscolaire.examens;

import com.gestionscolaire.absences.JoursNonTravaillesService;
import com.gestionscolaire.dto.ExamensDtos.*;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.frais.Francs;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.StatutCompte;
import com.gestionscolaire.model.enums.TypeSessionExamen;
import com.gestionscolaire.regles.CreneauxSurPlage;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.service.NotificationInterneService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Épreuves, salles et surveillants d'un examen blanc ou des compositions, sans conflit (EXA-04, EDT-11). */
@Service
@RequiredArgsConstructor
@Transactional
public class ProgrammeExamen {

    /** Sans les lettres et les chiffres qui se confondent. */
    private static final String SIGNES = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom HASARD = new SecureRandom();

    private final SessionExamenRepository sessionRepository;
    private final EpreuveExamenRepository repository;
    private final CandidatureExamenRepository candidatureRepository;
    private final SurveillanceExamenRepository surveillanceRepository;
    private final NoteExamenRepository noteRepository;
    private final MatiereRepository matiereRepository;
    private final MatiereNiveauRepository matiereNiveauRepository;
    private final NiveauRepository niveauRepository;
    private final FiliereRepository filiereRepository;
    private final ClasseRepository classeRepository;
    private final SalleRepository salleRepository;
    private final EnseignantRepository enseignantRepository;
    private final AffectationEnseignantRepository affectationRepository;
    private final CreneauEdtRepository creneauRepository;
    private final InscriptionRepository inscriptionRepository;
    private final JoursNonTravaillesService joursFermes;
    private final NotificationInterneService notifications;
    private final AuteurCourant auteur;

    /** Tout ce qui est prévu pour une session, lu une fois. */
    record Etat(SessionExamen session, List<EpreuveExamen> epreuves, List<CandidatureExamen> candidats, List<SurveillanceExamen> surveillances) {

        Map<Salle, List<CandidatureExamen>> salles(EpreuveExamen e) {
            Map<UUID, Salle> salles = new HashMap<>();
            Map<Salle, List<CandidatureExamen>> parSalle = new TreeMap<>(Comparator.comparing(Salle::getNom).thenComparing(Salle::getId));
            candidats.stream().filter(c -> c.getSalle() != null && e.concerne(c.getClasse())).forEach(c -> parSalle.computeIfAbsent(salles.computeIfAbsent(c.getSalle().getId(), x -> c.getSalle()), x -> new ArrayList<>()).add(c));
            return parSalle;
        }
    }

    Etat etat(UUID id) {
        return new Etat(session(id), repository.deLaSession(id), candidatureRepository.deLaSession(id), surveillanceRepository.findByEpreuveSessionId(id));
    }

    @Transactional(readOnly = true)
    public ProgrammeDto lire(UUID id) {
        Etat etat = etat(id);
        Map<UUID, Long> notes = noteRepository.findByEpreuveSessionId(id).stream().collect(Collectors.groupingBy(n -> n.getEpreuve().getId(), Collectors.counting()));
        List<EpreuveDto> epreuves = etat.epreuves().stream().map(e -> {
            List<SalleEpreuveDto> salles = etat.salles(e).entrySet().stream().map(s -> new SalleEpreuveDto(s.getKey().getId(), s.getKey().getNom(), s.getValue().size(), etat.surveillances().stream()
                    .filter(v -> v.getEpreuve().getId().equals(e.getId()) && v.getSalle().getId().equals(s.getKey().getId())).map(v -> new SurveillantDto(s.getKey().getId(), v.getEnseignant().getId(), nom(v.getEnseignant()))).toList())).toList();
            return new EpreuveDto(e.getId(), e.getMatiere().getId(), e.getMatiere().getLibelle(), id(e.getNiveau(), Niveau::getId), id(e.getFiliere(), Filiere::getId), pour(e), e.getJour(), e.getHeureDebut(), e.getHeureFin(), e.getCoefficient(),
                    e.getBareme(), id(e.getCorrecteur(), Enseignant::getId), e.getCorrecteur() == null ? null : nom(e.getCorrecteur()), (int) etat.candidats().stream().filter(c -> e.concerne(c.getClasse())).count(),
                    notes.getOrDefault(e.getId(), 0L).intValue(), e.getNotesRenduesLe(), salles);
        }).toList();
        return new ProgrammeDto(SessionsExamen.presenter(etat.session(), etat.candidats().size()), epreuves, (int) etat.candidats().stream().filter(c -> c.getSalle() != null).count(), etat.candidats().size(), conflits(etat), manques(etat));
    }

    private static <T> UUID id(T t, Function<T, UUID> lire) {
        return t == null ? null : lire.apply(t);
    }

    /** « 9e année, Sciences », ou vide si toute la session passe l'épreuve. */
    static String pour(EpreuveExamen e) {
        return e.getNiveau() == null && e.getFiliere() == null ? null : (e.getNiveau() == null ? "" : e.getNiveau().getLibelle()) + (e.getFiliere() == null ? "" : (e.getNiveau() == null ? "" : ", ") + e.getFiliere().getLibelle());
    }

    static String nom(Enseignant e) {
        return e.getPrenom() + " " + e.getNom();
    }

    private static String quand(EpreuveExamen e) {
        return "le " + Francs.DATE.format(e.getJour()) + " à " + Francs.HEURE.format(e.getHeureDebut());
    }

    private static String quoi(EpreuveExamen e) {
        return e.getMatiere().getLibelle() + (pour(e) == null ? "" : " (" + pour(e) + ")");
    }

    // --- Conflits ---

    private List<String> conflits(Etat etat) {
        SessionExamen s = etat.session();
        Set<String> conflits = new LinkedHashSet<>();
        if (etat.epreuves().isEmpty()) {
            return List.of();
        }
        LocalDate debut = etat.epreuves().get(0).getJour(), fin = etat.epreuves().get(etat.epreuves().size() - 1).getJour();
        Set<LocalDate> fermes = joursFermes.jours(debut, fin);
        List<EpreuveExamen> ailleurs = repository.entre(TenantContext.get(), debut, fin).stream().filter(e -> !e.getSession().getId().equals(s.getId())).toList();
        Map<UUID, Set<UUID>> sallesAilleurs = new HashMap<>();
        candidatureRepository.sallesDesAutres(TenantContext.get(), s.getId()).forEach(l -> sallesAilleurs.computeIfAbsent((UUID) l[0], x -> new HashSet<>()).add((UUID) l[1]));
        for (int i = 0; i < etat.epreuves().size(); i++) {
            EpreuveExamen e = etat.epreuves().get(i);
            if (fermes.contains(e.getJour()) || e.getJour().getDayOfWeek() == DayOfWeek.SUNDAY) {
                conflits.add(quoi(e) + " tombe un jour sans école, le " + Francs.DATE.format(e.getJour()) + ".");
            }
            if (s.getDateDebut() != null && e.getJour().isBefore(s.getDateDebut()) || s.getDateFin() != null && e.getJour().isAfter(s.getDateFin())) {
                conflits.add(quoi(e) + " est hors des dates de l'examen, " + quand(e) + ".");
            }
            for (EpreuveExamen autre : etat.epreuves().subList(i + 1, etat.epreuves().size())) {
                if (e.chevauche(autre)) {
                    etat.candidats().stream().map(CandidatureExamen::getClasse).filter(c -> e.concerne(c) && autre.concerne(c)).map(Classe::getNom).distinct().sorted()
                            .forEach(c -> conflits.add(c + " a deux épreuves en même temps : " + quoi(e) + " et " + quoi(autre) + ", " + quand(e) + "."));
                }
            }
            for (EpreuveExamen autre : ailleurs) {
                if (e.chevauche(autre)) {
                    etat.salles(e).keySet().stream().filter(x -> sallesAilleurs.getOrDefault(autre.getSession().getId(), Set.of()).contains(x.getId()))
                            .forEach(x -> conflits.add("La salle " + x.getNom() + " sert aussi à « " + autre.getSession().getLibelle() + " » " + quand(e) + "."));
                }
            }
        }
        List<SurveillanceExamen> toutes = surveillanceRepository.entre(TenantContext.get(), debut, fin);
        Map<LocalDate, List<CreneauEdt>> cours = cours(s, etat.epreuves());
        for (SurveillanceExamen v : etat.surveillances()) {
            EpreuveExamen e = v.getEpreuve();
            toutes.stream().filter(a -> !a.getId().equals(v.getId()) && a.getEnseignant().getId().equals(v.getEnseignant().getId()) && !a.getSalle().getId().equals(v.getSalle().getId()) && a.getEpreuve().chevauche(e))
                    .forEach(a -> conflits.add(nom(v.getEnseignant()) + " surveille deux salles en même temps, " + quand(e.getHeureDebut().isAfter(a.getEpreuve().getHeureDebut()) ? e : a.getEpreuve()) + "."));
            cours.getOrDefault(e.getJour(), List.of()).stream().filter(c -> c.getEnseignant().getId().equals(v.getEnseignant().getId()) && enCours(c, e))
                    .forEach(c -> conflits.add(nom(v.getEnseignant()) + " a cours en " + c.getClasse().getNom() + " " + quand(e) + "."));
        }
        return List.copyOf(conflits);
    }

    private static boolean enCours(CreneauEdt c, EpreuveExamen e) {
        return c.getHeureDebut().isBefore(e.getHeureFin()) && e.getHeureDebut().isBefore(c.getHeureFin());
    }

    /** Cours des classes qui ne sont pas en examen ces jours-là. */
    private Map<LocalDate, List<CreneauEdt>> cours(SessionExamen s, List<EpreuveExamen> epreuves) {
        return epreuves.stream().map(EpreuveExamen::getJour).distinct().collect(Collectors.toMap(j -> j, j -> creneauRepository.findEnVigueur(s.getAnneeScolaire().getId(), TenantContext.get(), j).stream()
                .filter(c -> CreneauxSurPlage.versDayOfWeek(c.getJourSemaine()) == j.getDayOfWeek() && !s.getClasses().contains(c.getClasse().getId())).toList()));
    }

    private List<String> manques(Etat etat) {
        List<String> manques = new ArrayList<>();
        long sansPlace = etat.candidats().stream().filter(c -> c.getSalle() == null).count();
        if (sansPlace > 0) {
            manques.add(sansPlace + " élève(s) sans salle.");
        }
        Map<String, List<String>> sansSurveillant = new LinkedHashMap<>();
        for (EpreuveExamen e : etat.epreuves()) {
            etat.salles(e).keySet().stream().filter(s -> etat.surveillances().stream().noneMatch(v -> v.getSalle().getId().equals(s.getId()) && (v.getEpreuve().getId().equals(e.getId()) || v.getEpreuve().chevauche(e))))
                    .forEach(s -> sansSurveillant.computeIfAbsent(quoi(e) + ", " + quand(e), x -> new ArrayList<>()).add(s.getNom()));
        }
        sansSurveillant.forEach((e, salles) -> manques.add("Pas de surveillant pour " + e + " : " + String.join(", ", salles) + "."));
        etat.candidats().stream().map(CandidatureExamen::getClasse).filter(c -> etat.epreuves().stream().noneMatch(e -> e.concerne(c))).map(Classe::getNom).distinct().sorted().forEach(c -> manques.add("Aucune épreuve pour " + c + "."));
        return manques;
    }

    // --- Épreuves ---

    public void ajouter(UUID session, EpreuveSaisieDto dto) {
        SessionExamen s = organisee(session);
        EpreuveExamen e = EpreuveExamen.builder().session(s).build();
        remplir(e, dto);
        repository.save(e);
    }

    public void modifier(UUID id, EpreuveSaisieDto dto) {
        EpreuveExamen e = epreuve(id);
        organisee(e.getSession().getId());
        List<NoteExamen> notes = noteRepository.findByEpreuveId(id);
        if (!notes.isEmpty() && (!e.getMatiere().getId().equals(dto.matiereId()) || !Objects.equals(id(e.getNiveau(), Niveau::getId), dto.niveauId()) || !Objects.equals(id(e.getFiliere(), Filiere::getId), dto.filiereId())
                || notes.stream().anyMatch(n -> n.getValeur() != null && n.getValeur().compareTo(dto.bareme()) > 0))) {
            throw new RegleGestionException("Cette épreuve a déjà des notes : sa matière, ses classes et sa note maximale ne changent plus.");
        }
        remplir(e, dto);
    }

    private void remplir(EpreuveExamen e, EpreuveSaisieDto dto) {
        if (!dto.heureFin().isAfter(dto.heureDebut())) {
            throw new RegleGestionException("La fin de l'épreuve vient avant son début.");
        }
        e.setMatiere(matiereRepository.findById(dto.matiereId()).orElseThrow(() -> new ResourceNotFoundException("Matière", dto.matiereId())));
        e.setNiveau(dto.niveauId() == null ? null : niveauRepository.findById(dto.niveauId()).orElseThrow(() -> new ResourceNotFoundException("Niveau", dto.niveauId())));
        e.setFiliere(dto.filiereId() == null ? null : filiereRepository.findById(dto.filiereId()).orElseThrow(() -> new ResourceNotFoundException("Filière", dto.filiereId())));
        if (classes(e.getSession()).stream().noneMatch(e::concerne)) {
            throw new RegleGestionException("Aucune classe de cet examen ne passerait cette épreuve.");
        }
        e.setCorrecteur(dto.correcteurId() == null ? null : enseignant(dto.correcteurId()));
        e.setJour(dto.jour());
        e.setHeureDebut(dto.heureDebut());
        e.setHeureFin(dto.heureFin());
        e.setCoefficient(dto.coefficient());
        e.setBareme(dto.bareme());
    }

    public void supprimer(UUID id) {
        EpreuveExamen e = epreuve(id);
        organisee(e.getSession().getId());
        if (!noteRepository.findByEpreuveId(id).isEmpty()) {
            throw new RegleGestionException("Cette épreuve a déjà des notes : elle ne se supprime plus.");
        }
        repository.delete(e);
    }

    /** Place les matières qui manquent dans les plages libres, les plus gros coefficients d'abord. Ce qui est déjà prévu ne bouge pas. */
    public void proposer(UUID session, ProgrammeAutoDto dto) {
        SessionExamen s = organisee(session);
        List<PlageDto> plages = dto.plages().stream().sorted(Comparator.comparing(PlageDto::debut)).toList();
        for (int i = 0; i < plages.size(); i++) {
            if (!plages.get(i).fin().isAfter(plages.get(i).debut()) || i > 0 && plages.get(i).debut().isBefore(plages.get(i - 1).fin())) {
                throw new RegleGestionException("Les heures d'épreuve se chevauchent, ou une fin vient avant son début.");
            }
        }
        LocalDate fin = s.getDateFin() == null ? dto.premierJour().plusDays(60) : s.getDateFin();
        if (dto.premierJour().isAfter(fin)) {
            throw new RegleGestionException("Le premier jour vient après la fin de l'examen.");
        }
        Set<LocalDate> fermes = joursFermes.jours(dto.premierJour(), fin);
        List<EpreuveExamen> prevues = new ArrayList<>(repository.deLaSession(session));
        List<MatiereNiveau> programme = matiereNiveauRepository.findByEtablissementId(TenantContext.get());
        List<Classe> classes = classes(s);
        List<AffectationEnseignant> affectations = s.getType() != TypeSessionExamen.BLANC ? List.of() : affectationRepository.findByAnneeScolaireIdAndEtablissementId(s.getAnneeScolaire().getId(), TenantContext.get()).stream()
                .filter(a -> s.getClasses().contains(a.getClasse().getId()) && a.getEnseignant().getStatut() == StatutCompte.ACTIF).toList();
        // Un groupe par niveau et filière : ses élèves passent les mêmes matières.
        Map<String, Classe> groupes = classes.stream().collect(Collectors.toMap(c -> c.getNiveau().getId() + "/" + id(c.getFiliere(), Filiere::getId), c -> c, (a, b) -> a, LinkedHashMap::new));
        int ajoutees = 0;
        for (Classe groupe : groupes.values()) {
            List<MatiereNiveau> matieres = programme.stream().filter(m -> m.getNiveau().getId().equals(groupe.getNiveau().getId()) && (m.getFiliere() == null || Objects.equals(m.getFiliere().getId(), id(groupe.getFiliere(), Filiere::getId))))
                    .sorted(Comparator.comparing(MatiereNiveau::getCoefficient, Comparator.nullsLast(Comparator.reverseOrder())).thenComparing(m -> m.getMatiere().getLibelle())).toList();
            for (MatiereNiveau m : matieres) {
                if (prevues.stream().anyMatch(e -> e.getMatiere().getId().equals(m.getMatiere().getId()) && e.concerne(groupe))) {
                    continue;
                }
                EpreuveExamen e = EpreuveExamen.builder().session(s).matiere(m.getMatiere()).niveau(groupe.getNiveau()).filiere(m.getFiliere() == null ? null : groupe.getFiliere())
                        .coefficient(m.getCoefficient() == null || m.getCoefficient().signum() <= 0 ? BigDecimal.ONE : m.getCoefficient()).bareme(BigDecimal.valueOf(20))
                        .correcteur(affectations.stream().filter(a -> a.getMatiere().getId().equals(m.getMatiere().getId()) && a.getClasse().getNiveau().getId().equals(groupe.getNiveau().getId())).map(AffectationEnseignant::getEnseignant).findFirst().orElse(null)).build();
                boolean place = false;
                for (LocalDate jour = dto.premierJour(); !place && !jour.isAfter(fin); jour = jour.plusDays(1)) {
                    if (jour.getDayOfWeek() == DayOfWeek.SUNDAY || fermes.contains(jour)) {
                        continue;
                    }
                    for (PlageDto p : plages) {
                        e.setJour(jour);
                        e.setHeureDebut(p.debut());
                        e.setHeureFin(p.fin());
                        if (prevues.stream().noneMatch(a -> a.chevauche(e) && classes.stream().anyMatch(c -> a.concerne(c) && e.concerne(c)))) {
                            place = true;
                            break;
                        }
                    }
                }
                if (!place) {
                    throw new RegleGestionException("Il n'y a pas assez de place avant le " + Francs.DATE.format(fin) + " pour toutes les matières de " + groupe.getNiveau().getLibelle() + ". Ajoutez des heures, ou allongez l'examen.");
                }
                prevues.add(repository.save(e));
                ajoutees++;
            }
        }
        if (ajoutees == 0) {
            throw new RegleGestionException("Rien à ajouter : toutes les matières de ces classes ont déjà leur épreuve, ou le programme des matières est vide.");
        }
    }

    private List<Classe> classes(SessionExamen s) {
        return classeRepository.findCompletes(s.getAnneeScolaire().getId(), TenantContext.get()).stream().filter(c -> s.getClasses().contains(c.getId())).toList();
    }

    // --- Salles ---

    /** Une place pour chaque élève, pour tout l'examen ; en examen blanc, un code qui remplace son nom sur les copies. */
    public void placer(UUID session, PlacementDto dto) {
        SessionExamen s = organisee(session);
        List<Salle> salles = new LinkedHashSet<>(dto.salles()).stream().map(x -> salleRepository.findById(x).orElseThrow(() -> new ResourceNotFoundException("Salle", x))).toList();
        List<CandidatureExamen> candidats = candidatureRepository.deLaSession(session);
        int places = salles.stream().mapToInt(Salle::getCapacite).sum();
        if (candidats.isEmpty()) {
            throw new RegleGestionException("Aucun candidat à placer.");
        }
        if (places < candidats.size()) {
            throw new RegleGestionException("Il manque " + (candidats.size() - places) + " place(s) : " + candidats.size() + " élèves pour " + places + " places.");
        }
        Iterator<CandidatureExamen> suite = (dto.melanger() ? melanger(candidats) : candidats.stream().sorted(Comparator.comparing(c -> c.getClasse().getNom())).toList()).iterator();
        for (Salle salle : salles) {
            for (int place = 1; place <= salle.getCapacite() && suite.hasNext(); place++) {
                CandidatureExamen c = suite.next();
                c.setSalle(salle);
                c.setPlace(place);
            }
        }
        coder(s, candidats);
        // Un surveillant prévu dans une salle qui ne sert plus est libéré.
        candidatureRepository.flush();
        Etat etat = etat(session);
        Map<UUID, EpreuveExamen> epreuves = etat.epreuves().stream().collect(Collectors.toMap(EpreuveExamen::getId, e -> e));
        surveillanceRepository.deleteAll(etat.surveillances().stream().filter(v -> etat.salles(epreuves.get(v.getEpreuve().getId())).keySet().stream().noneMatch(x -> x.getId().equals(v.getSalle().getId()))).toList());
        auteur.tracer("EXAMEN_SALLES", "SessionExamen", session, null, candidats.size() + " élève(s) dans " + salles.size() + " salle(s)");
    }

    /** Un élève de chaque classe à tour de rôle : deux voisins ne sont pas de la même classe. */
    private static List<CandidatureExamen> melanger(List<CandidatureExamen> candidats) {
        List<Deque<CandidatureExamen>> classes = candidats.stream().collect(Collectors.groupingBy(c -> c.getClasse().getId(), LinkedHashMap::new, Collectors.toCollection(ArrayDeque::new))).values().stream().map(d -> (Deque<CandidatureExamen>) d).toList();
        List<CandidatureExamen> suite = new ArrayList<>();
        while (suite.size() < candidats.size()) {
            classes.stream().filter(d -> !d.isEmpty()).sorted(Comparator.comparingInt(d -> -d.size())).toList().forEach(d -> suite.add(d.poll()));
        }
        return suite;
    }

    static void coder(SessionExamen s, List<CandidatureExamen> candidats) {
        if (s.getType() != TypeSessionExamen.BLANC) {
            return;
        }
        Set<String> pris = candidats.stream().map(CandidatureExamen::getCodeAnonymat).filter(Objects::nonNull).collect(Collectors.toSet());
        for (CandidatureExamen c : candidats) {
            while (c.getCodeAnonymat() == null) {
                String code = HASARD.ints(4, 0, SIGNES.length()).mapToObj(i -> String.valueOf(SIGNES.charAt(i))).collect(Collectors.joining());
                if (pris.add(code)) {
                    c.setCodeAnonymat(code);
                }
            }
        }
    }

    // --- Surveillants ---

    public void choisirSurveillants(UUID id, SurveillantsSaisieDto dto) {
        EpreuveExamen e = epreuve(id);
        Etat etat = etat(organisee(e.getSession().getId()).getId());
        Set<UUID> salles = etat.salles(e).keySet().stream().map(Salle::getId).collect(Collectors.toSet());
        if (dto.surveillants().stream().anyMatch(v -> !salles.contains(v.salleId()))) {
            throw new RegleGestionException("Une de ces salles ne sert pas à cette épreuve.");
        }
        if (dto.surveillants().stream().map(SurveillantDto::enseignantId).distinct().count() < dto.surveillants().size()) {
            throw new RegleGestionException("Un même enseignant est prévu dans deux salles.");
        }
        surveillanceRepository.deleteAll(etat.surveillances().stream().filter(v -> v.getEpreuve().getId().equals(id)).toList());
        surveillanceRepository.flush();
        dto.surveillants().forEach(v -> surveillanceRepository.save(SurveillanceExamen.builder().epreuve(e).salle(salleRepository.findById(v.salleId()).orElseThrow()).enseignant(enseignant(v.enseignantId())).build()));
    }

    /** Complète chaque salle avec les enseignants libres qui ont surveillé le moins longtemps ; de préférence pas dans leur matière. */
    public void proposerSurveillants(UUID session, int parSalle) {
        Etat etat = etat(organisee(session).getId());
        if (etat.epreuves().isEmpty() || etat.candidats().stream().allMatch(c -> c.getSalle() == null)) {
            throw new RegleGestionException("Prévoyez d'abord les épreuves et les salles.");
        }
        List<SurveillanceExamen> toutes = new ArrayList<>(surveillanceRepository.entre(TenantContext.get(), etat.epreuves().get(0).getJour(), etat.epreuves().get(etat.epreuves().size() - 1).getJour()));
        Map<LocalDate, List<CreneauEdt>> cours = cours(etat.session(), etat.epreuves());
        Map<UUID, Set<UUID>> matieres = affectationRepository.findByAnneeScolaireIdAndEtablissementId(etat.session().getAnneeScolaire().getId(), TenantContext.get()).stream()
                .collect(Collectors.groupingBy(a -> a.getEnseignant().getId(), Collectors.mapping(a -> a.getMatiere().getId(), Collectors.toSet())));
        List<Enseignant> actifs = enseignantRepository.findByEtablissementId(TenantContext.get()).stream().filter(e -> e.getStatut() == StatutCompte.ACTIF).sorted(Comparator.comparing(Enseignant::getNom).thenComparing(Enseignant::getPrenom)).toList();
        Map<UUID, Long> minutes = new HashMap<>();
        etat.surveillances().forEach(v -> minutes.merge(v.getEnseignant().getId(), duree(v.getEpreuve()), Long::sum));
        for (EpreuveExamen e : etat.epreuves()) {
            for (Salle salle : etat.salles(e).keySet()) {
                long deja = toutes.stream().filter(v -> v.getEpreuve().getId().equals(e.getId()) && v.getSalle().getId().equals(salle.getId())).count();
                // Deux classes composent dans la même salle à la même heure : le même surveillant suffit.
                List<Enseignant> surPlace = toutes.stream().filter(v -> !v.getEpreuve().getId().equals(e.getId()) && v.getSalle().getId().equals(salle.getId()) && v.getEpreuve().chevauche(e)).map(SurveillanceExamen::getEnseignant)
                        .filter(x -> toutes.stream().noneMatch(v -> v.getEpreuve().getId().equals(e.getId()) && v.getEnseignant().getId().equals(x.getId()))).distinct().limit(Math.max(0, parSalle - deja)).toList();
                for (Enseignant x : surPlace) {
                    toutes.add(surveillanceRepository.save(SurveillanceExamen.builder().epreuve(e).salle(salle).enseignant(x).build()));
                    deja++;
                }
                for (; deja < parSalle; deja++) {
                    Optional<Enseignant> libre = actifs.stream().filter(x -> toutes.stream().noneMatch(v -> v.getEnseignant().getId().equals(x.getId()) && v.getEpreuve().chevauche(e))
                                    && cours.getOrDefault(e.getJour(), List.of()).stream().noneMatch(c -> c.getEnseignant().getId().equals(x.getId()) && enCours(c, e)))
                            .min(Comparator.comparing((Enseignant x) -> matieres.getOrDefault(x.getId(), Set.of()).contains(e.getMatiere().getId())).thenComparing(x -> minutes.getOrDefault(x.getId(), 0L)));
                    if (libre.isEmpty()) {
                        break;
                    }
                    toutes.add(surveillanceRepository.save(SurveillanceExamen.builder().epreuve(e).salle(salle).enseignant(libre.get()).build()));
                    minutes.merge(libre.get().getId(), duree(e), Long::sum);
                }
            }
        }
    }

    private static long duree(EpreuveExamen e) {
        return Duration.between(e.getHeureDebut(), e.getHeureFin()).toMinutes();
    }

    // --- Annonce ---

    /** Familles, surveillants et correcteurs sont prévenus dans l'application. Refaite, l'annonce dit que le programme a changé. */
    public void publier(UUID id) {
        Etat etat = etat(organisee(id).getId());
        SessionExamen s = etat.session();
        if (etat.epreuves().isEmpty()) {
            throw new RegleGestionException("Aucune épreuve n'est prévue.");
        }
        List<String> conflits = conflits(etat);
        if (!conflits.isEmpty()) {
            throw new RegleGestionException("Réglez d'abord ce conflit : " + conflits.get(0));
        }
        boolean change = s.getPublieeLe() != null;
        s.setPublieeLe(LocalDateTime.now());
        String titre = (change ? "Programme modifié : " : "Programme : ") + s.getLibelle(), dates = "Du " + Francs.DATE.format(etat.epreuves().get(0).getJour()) + " au " + Francs.DATE.format(etat.epreuves().get(etat.epreuves().size() - 1).getJour()) + ". ";
        inscriptionRepository.comptesDesFamilles(s.getClasses()).stream().map(l -> (Utilisateur) l[0]).distinct().forEach(u -> notifications.signaler(u, titre, dates + "Les heures, la salle et la place sont dans votre espace.", "/espace-eleve/examens", null));
        java.util.stream.Stream.concat(etat.surveillances().stream().map(SurveillanceExamen::getEnseignant), etat.epreuves().stream().map(EpreuveExamen::getCorrecteur).filter(Objects::nonNull))
                .map(Enseignant::getUtilisateur).filter(Objects::nonNull).distinct().forEach(u -> notifications.signaler(u, titre, dates + "Vos surveillances et vos copies à corriger sont dans « Mes examens ».", "/ecole/mes-examens", null));
        auteur.tracer("EXAMEN_ANNONCE", "SessionExamen", id, null, s.getLibelle());
    }

    /** Un examen que l'école organise elle-même, et dont les notes ne sont pas encore révélées. */
    private SessionExamen organisee(UUID id) {
        SessionExamen s = session(id);
        if (s.getType().examen() != null) {
            throw new RegleGestionException("Les épreuves et les salles d'un examen national sont fixées par le centre des examens.");
        }
        if (s.getAnonymatLeveLe() != null) {
            throw new RegleGestionException("Les résultats de cet examen sont déjà connus : il ne change plus.");
        }
        return s;
    }

    private SessionExamen session(UUID id) {
        return sessionRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Examen", id));
    }

    EpreuveExamen epreuve(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Épreuve", id));
    }

    private Enseignant enseignant(UUID id) {
        return enseignantRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Enseignant", id));
    }
}
