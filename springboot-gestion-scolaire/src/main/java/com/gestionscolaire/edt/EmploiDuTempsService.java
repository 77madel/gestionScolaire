package com.gestionscolaire.edt;

import com.gestionscolaire.dto.EdtDtos.ControleDto;
import com.gestionscolaire.dto.EdtDtos.CoursDto;
import com.gestionscolaire.dto.EdtDtos.CoursSaisieDto;
import com.gestionscolaire.dto.EdtDtos.GenerationDto;
import com.gestionscolaire.dto.EdtDtos.PublicationDto;
import com.gestionscolaire.dto.EdtDtos.ResultatGenerationDto;
import com.gestionscolaire.dto.EdtDtos.VersionDto;
import com.gestionscolaire.edt.ProgrammeService.Demande;
import com.gestionscolaire.edt.ProgrammeService.Programme;
import com.gestionscolaire.frais.Francs;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.AppelClasse;
import com.gestionscolaire.model.AffectationEnseignant;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.CreneauEdt;
import com.gestionscolaire.model.EmploiDuTemps;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Matiere;
import com.gestionscolaire.model.PlageHoraire;
import com.gestionscolaire.model.Salle;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.StatutEmploiDuTemps;
import com.gestionscolaire.repository.AppelClasseRepository;
import com.gestionscolaire.repository.AffectationEnseignantRepository;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.repository.CreneauEdtRepository;
import com.gestionscolaire.repository.EmploiDuTempsRepository;
import com.gestionscolaire.repository.SalleRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.model.Absence;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.repository.AbsenceRepository;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.pdf.EmploiDuTempsPdfGenerator;
import com.gestionscolaire.pdf.EmploiDuTempsPdfGenerator.PointDeVue;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Versions de l'emploi du temps : un projet se compose sans rien changer pour l'école, puis se publie avec une date d'effet (EDT-01, 03, 05). */
@Service
@RequiredArgsConstructor
@Transactional
public class EmploiDuTempsService {

    private static final long DUREE_MAX_MILLIS = 6000;

    private final EmploiDuTempsRepository repository;
    private final CreneauEdtRepository coursRepository;
    private final AnneeScolaireRepository anneeRepository;
    private final AffectationEnseignantRepository affectationRepository;
    private final SalleRepository salleRepository;
    private final ClasseRepository classeRepository;
    private final EnseignantRepository enseignantRepository;
    private final EtablissementRepository etablissementRepository;
    private final AbsenceRepository absenceRepository;
    private final AppelClasseRepository appelRepository;
    private final ProgrammeService programmes;
    private final AnnonceEdt annonces;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public List<VersionDto> versions(UUID anneeId) {
        LocalDate jour = jourDeReference(anneeId);
        return repository.findByAnneeScolaireIdAndEtablissementIdOrderByVersionDesc(anneeId, TenantContext.get()).stream().map(v -> presenter(v, jour)).toList();
    }

    /** Aujourd'hui, ou le premier jour de cours si l'année n'a pas commencé. */
    @Transactional(readOnly = true)
    public LocalDate jourDeReference(UUID anneeId) {
        LocalDate premier = coursRepository.premierJour(anneeId), aujourdhui = LocalDate.now();
        return premier != null && premier.isAfter(aujourdhui) ? premier : aujourdhui;
    }

    /** Cours de toute l'école, dans la version qui s'applique. */
    @Transactional(readOnly = true)
    public List<CreneauEdt> enVigueur(UUID anneeId) {
        return coursRepository.findEnVigueur(anneeId, TenantContext.get(), jourDeReference(anneeId));
    }

    @Transactional(readOnly = true)
    public byte[] pdf(PointDeVue vue, UUID id, UUID anneeId) {
        String titre = switch (vue) {
            case CLASSE -> classeRepository.findById(id).map(Classe::getNom).orElseThrow(() -> new ResourceNotFoundException("Classe", id));
            case ENSEIGNANT -> enseignantRepository.findById(id).map(ControleEdt::nom).orElseThrow(() -> new ResourceNotFoundException("Enseignant", id));
            case SALLE -> "Salle " + salleRepository.findById(id).map(Salle::getNom).orElseThrow(() -> new ResourceNotFoundException("Salle", id));
        };
        List<CreneauEdt> cours = enVigueur(anneeId).stream().filter(c -> id.equals(switch (vue) {
            case CLASSE -> c.getClasse().getId();
            case ENSEIGNANT -> c.getEnseignant().getId();
            case SALLE -> c.getSalle().getId();
        })).toList();
        String version = cours.isEmpty() ? "" : ", version " + cours.get(0).getEmploiDuTemps().getVersion() + " appliquée depuis le " + Francs.DATE.format(cours.get(0).getEmploiDuTemps().getDateEffet());
        return EmploiDuTempsPdfGenerator.generer(etablissementRepository.findById(TenantContext.get()).map(Etablissement::getNom).orElse(""), "Emploi du temps : " + titre,
                "Année " + annee(anneeId).getLibelle() + version, cours, vue);
    }

    /** Nouveau projet, copié de la version donnée ou de celle qui s'applique. */
    public VersionDto preparer(UUID anneeId, UUID origineId) {
        if (projet(anneeId) != null) {
            throw new RegleGestionException("Un projet est déjà en préparation. Terminez-le ou supprimez-le d'abord.");
        }
        List<CreneauEdt> origine = origineId == null ? enVigueur(anneeId)
                : coursRepository.findByEmploiDuTempsIdOrderByHeureDebut(version(origineId).getId());
        EmploiDuTemps projet = nouvelle(annee(anneeId), StatutEmploiDuTemps.PROJET);
        copier(origine, projet);
        auteur.tracer("EDT_PROJET", "EmploiDuTemps", projet.getId(), null, "Version " + projet.getVersion());
        return presenter(projet, null);
    }

    public void supprimer(UUID id) {
        EmploiDuTemps projet = projetOuRefus(id);
        coursRepository.deleteAllInBatch(coursRepository.findByEmploiDuTempsIdOrderByHeureDebut(id));
        repository.delete(projet);
        auteur.tracer("EDT_PROJET_SUPPRIME", "EmploiDuTemps", id, "Version " + projet.getVersion(), null);
    }

    @Transactional(readOnly = true)
    public List<CoursDto> cours(UUID id) {
        version(id);
        return coursRepository.findByEmploiDuTempsIdOrderByHeureDebut(id).stream().map(EmploiDuTempsService::presenter).toList();
    }

    @Transactional(readOnly = true)
    public ControleDto controler(UUID id) {
        return ControleEdt.controler(programmes.lire(version(id).getAnneeScolaire().getId()), coursRepository.findByEmploiDuTempsIdOrderByHeureDebut(id));
    }

    public ResultatGenerationDto generer(UUID id, GenerationDto dto) {
        EmploiDuTemps projet = projetOuRefus(id);
        Programme programme = programmes.lire(projet.getAnneeScolaire().getId());
        Set<UUID> choisies = dto.classeIds() == null || dto.classeIds().isEmpty() ? programme.classes().stream().map(Classe::getId).collect(Collectors.toSet()) : new HashSet<>(dto.classeIds());
        List<CreneauEdt> cours = new ArrayList<>(coursRepository.findByEmploiDuTempsIdOrderByHeureDebut(id));
        if (dto.recommencer()) {
            Set<String> groupes = cours.stream().filter(c -> choisies.contains(c.getClasse().getId())).map(CreneauEdt::getCodeRegroupement).filter(Objects::nonNull).collect(Collectors.toSet());
            List<CreneauEdt> refaits = cours.stream().filter(c -> choisies.contains(c.getClasse().getId()) || groupes.contains(c.getCodeRegroupement())).toList();
            choisies.addAll(refaits.stream().map(c -> c.getClasse().getId()).toList());
            coursRepository.deleteAllInBatch(refaits);
            cours.removeAll(refaits);
        }
        List<Demande> aPlacer = new ArrayList<>();
        List<GenerateurEdt.Seance> seances = new ArrayList<>();
        for (Demande d : programme.demandes()) {
            if (d.enseignant() == null || d.classes().stream().noneMatch(c -> choisies.contains(c.getId()))) {
                continue;
            }
            int reste = d.nombre() - ControleEdt.places(programme, d, cours);
            if (reste > 0) {
                GenerateurEdt.Seance seance = new GenerateurEdt.Seance(d.classes().stream().map(Classe::getId).toList(), d.matiere().getId(), d.enseignant().getId(), programme.heures(d), programme.salles(d));
                for (int i = 0; i < reste; i++) {
                    aPlacer.add(d);
                    seances.add(seance);
                }
            }
        }
        List<GenerateurEdt.Fixe> fixes = grouper(cours).stream().map(g -> new GenerateurEdt.Fixe(g.stream().map(c -> c.getClasse().getId()).toList(), g.get(0).getMatiere().getId(),
                g.get(0).getEnseignant().getId(), g.get(0).getSalle().getId(), g.get(0).plage())).toList();
        GenerateurEdt.Place[] places = new GenerateurEdt(seances, fixes, DUREE_MAX_MILLIS).placer();
        Map<UUID, Salle> salles = programme.salles().stream().collect(Collectors.toMap(Salle::getId, Function.identity()));
        int reussis = 0;
        for (int i = 0; i < places.length; i++) {
            if (places[i] != null) {
                Demande d = aPlacer.get(i);
                cours.addAll(poser(projet, d, salles.get(places[i].salle()), places[i].heure()));
                reussis++;
            }
        }
        coursRepository.flush();
        auteur.tracer("EDT_GENERE", "EmploiDuTemps", id, null, reussis + " cours placés sur " + seances.size());
        return new ResultatGenerationDto(seances.size(), reussis, ControleEdt.controler(programme, cours));
    }

    public List<CoursDto> ajouter(UUID id, CoursSaisieDto dto) {
        return placer(projetOuRefus(id), dto, null);
    }

    /** Un cours commun à plusieurs classes bouge pour toutes. */
    public List<CoursDto> modifier(UUID id, UUID coursId, CoursSaisieDto dto) {
        return placer(projetOuRefus(id), dto, coursId);
    }

    public void retirer(UUID id, UUID coursId) {
        projetOuRefus(id);
        coursRepository.deleteAllInBatch(memeCours(coursRepository.findByEmploiDuTempsIdOrderByHeureDebut(id), coursId));
    }

    private List<CoursDto> placer(EmploiDuTemps projet, CoursSaisieDto dto, UUID remplaceId) {
        UUID anneeId = projet.getAnneeScolaire().getId();
        if (!dto.fin().isAfter(dto.debut())) {
            throw new RegleGestionException("L'heure de fin doit être après l'heure de début.");
        }
        List<AffectationEnseignant> affectations = affectationRepository.findByAnneeScolaireIdAndEtablissementId(anneeId, TenantContext.get()).stream()
                .filter(a -> a.getMatiere().getId().equals(dto.matiereId()) && a.getEnseignant().getId().equals(dto.enseignantId())).toList();
        AffectationEnseignant sienne = affectations.stream().filter(a -> a.getClasse().getId().equals(dto.classeId())).findFirst()
                .orElseThrow(() -> new RegleGestionException("Cet enseignant n'est pas affecté à cette matière dans cette classe. Faites-le d'abord dans « Affectations »."));
        List<Classe> classes = sienne.getCodeRegroupement() == null ? List.of(sienne.getClasse())
                : affectations.stream().filter(a -> sienne.getCodeRegroupement().equals(a.getCodeRegroupement())).map(AffectationEnseignant::getClasse).toList();
        Salle salle = salleRepository.findById(dto.salleId()).orElseThrow(() -> new ResourceNotFoundException("Salle", dto.salleId()));
        PlageHoraire heure = new PlageHoraire(dto.jour(), dto.debut(), dto.fin());
        if (!programmes.lireDisponibilites(anneeId).peut(dto.enseignantId(), heure)) {
            throw new RegleGestionException(ControleEdt.nom(sienne.getEnseignant()) + " n'est pas disponible " + ControleEdt.quand(heure) + ".");
        }
        List<CreneauEdt> cours = new ArrayList<>(coursRepository.findByEmploiDuTempsIdOrderByHeureDebut(projet.getId()));
        List<CreneauEdt> anciens = remplaceId == null ? List.of() : memeCours(cours, remplaceId);
        cours.removeAll(anciens);
        String code = code(classes);
        List<CreneauEdt> nouveaux = classes.stream().map(c -> creer(projet, c, sienne.getMatiere(), sienne.getEnseignant(), salle, heure, code)).toList();
        List<String> conflits = nouveaux.stream().flatMap(n -> ControleEdt.conflits(n, cours).stream()).distinct().toList();
        if (!conflits.isEmpty()) {
            throw new RegleGestionException("Impossible : " + String.join(" ; ", conflits) + ".");
        }
        coursRepository.deleteAllInBatch(anciens);
        return coursRepository.saveAll(nouveaux).stream().map(EmploiDuTempsService::presenter).toList();
    }

    public VersionDto publier(UUID id, PublicationDto dto) {
        EmploiDuTemps projet = projetOuRefus(id);
        AnneeScolaire annee = projet.getAnneeScolaire();
        LocalDate effet = dto.dateEffet();
        boolean premiere = coursRepository.premierJour(annee.getId()) == null;
        if (effet.isBefore(annee.getDateDebut()) || effet.isAfter(annee.getDateFin())) {
            throw new RegleGestionException("La date doit être dans l'année scolaire, du " + Francs.DATE.format(annee.getDateDebut()) + " au " + Francs.DATE.format(annee.getDateFin()) + ".");
        }
        if (!premiere && effet.isBefore(LocalDate.now())) {
            throw new RegleGestionException("La date doit être aujourd'hui ou plus tard : les cours passés ne changent pas.");
        }
        List<CreneauEdt> cours = coursRepository.findByEmploiDuTempsIdOrderByHeureDebut(id);
        if (cours.isEmpty()) {
            throw new RegleGestionException("Ce projet n'a aucun cours.");
        }
        for (int i = 0; i < cours.size(); i++) {
            List<String> conflits = ControleEdt.conflits(cours.get(i), cours.subList(i + 1, cours.size()));
            if (!conflits.isEmpty()) {
                throw new RegleGestionException("Deux cours en même temps : " + conflits.get(0) + ".");
            }
        }
        int manquants = ControleEdt.controler(programmes.lire(annee.getId()), cours).manques().stream().mapToInt(m -> m.prevus() - m.places()).sum();
        if (manquants > 0 && !dto.accepterManques()) {
            throw new RegleGestionException("Il reste " + manquants + " cours à placer. Placez-les, ou confirmez que vous publiez sans eux.");
        }
        appliquer(projet, effet, cours);
        auteur.tracer("EDT_PUBLIE", "EmploiDuTemps", id, null, "Version " + projet.getVersion() + " à partir du " + Francs.DATE.format(effet));
        return presenter(projet, jourDeReference(annee.getId()));
    }

    private void appliquer(EmploiDuTemps version, LocalDate effet, List<CreneauEdt> cours) {
        UUID anneeId = version.getAnneeScolaire().getId();
        List<CreneauEdt> avant = coursRepository.findEnVigueur(anneeId, TenantContext.get(), effet);
        for (EmploiDuTemps v : repository.findByAnneeScolaireIdAndEtablissementIdOrderByVersionDesc(anneeId, TenantContext.get())) {
            if (v.getStatut() != StatutEmploiDuTemps.PROJET && !v.getId().equals(version.getId())) {
                if (v.getFinEffet() == null || !v.getFinEffet().isBefore(effet)) {
                    v.setFinEffet(effet.minusDays(1));
                }
                v.setStatut(StatutEmploiDuTemps.REMPLACE);
            }
        }
        repository.flush();
        version.setStatut(StatutEmploiDuTemps.PUBLIE);
        version.setDateEffet(effet);
        version.setFinEffet(null);
        version.setPublieLe(LocalDateTime.now());
        version.setPubliePar(auteur.utilisateur());
        repository.saveAndFlush(version);

        suivreLesCours(cours, effet);
        String titre = avant.isEmpty() ? "Emploi du temps disponible" : "L'emploi du temps change", quand = " à partir du " + Francs.DATE.format(effet) + ".";
        Set<UUID> classes = changes(avant, cours, c -> c.getClasse().getId());
        annonces.familles(classes, titre, "Classe {classe} : " + (avant.isEmpty() ? "l'emploi du temps s'applique" : "un nouvel emploi du temps s'applique") + quand);
        Map<UUID, Enseignant> enseignants = new HashMap<>();
        avant.forEach(c -> enseignants.put(c.getEnseignant().getId(), c.getEnseignant()));
        cours.forEach(c -> enseignants.put(c.getEnseignant().getId(), c.getEnseignant()));
        changes(avant, cours, c -> c.getEnseignant().getId()).forEach(e -> annonces.enseignant(enseignants.get(e), titre, (avant.isEmpty() ? "Votre emploi du temps s'applique" : "Vos cours changent") + quand));
    }

    /** Les appels et les changements déjà notés passent sur le même cours de la nouvelle version ; un changement sur un cours qui n'existe plus tombe. */
    private void suivreLesCours(List<CreneauEdt> cours, LocalDate effet) {
        Function<CreneauEdt, List<Object>> trace = c -> List.of(c.plage(), c.getClasse().getId(), c.getMatiere().getId(), c.getEnseignant().getId());
        Map<List<Object>, CreneauEdt> nouveaux = cours.stream().collect(Collectors.toMap(trace, c -> c, (a, b) -> a));
        for (Absence a : absenceRepository.findSurCoursDepuis(TenantContext.get(), effet)) {
            CreneauEdt nouveau = nouveaux.get(trace.apply(a.getCreneau()));
            if (nouveau != null) {
                a.setCreneau(nouveau);
            } else if (a.getEleve() == null) {
                absenceRepository.delete(a);
            }
        }
        for (AppelClasse a : appelRepository.findSurCoursDepuis(TenantContext.get(), effet)) {
            CreneauEdt nouveau = nouveaux.get(trace.apply(a.getCreneau()));
            if (nouveau != null) {
                a.setCreneau(nouveau);
            }
        }
    }

    /** Classes ou enseignants dont les cours ne sont pas les mêmes d'une version à l'autre. */
    private static Set<UUID> changes(List<CreneauEdt> avant, List<CreneauEdt> apres, Function<CreneauEdt, UUID> qui) {
        Function<CreneauEdt, List<Object>> trace = c -> List.of(c.plage(), c.getClasse().getId(), c.getMatiere().getId(), c.getEnseignant().getId(), c.getSalle().getId());
        Map<UUID, Set<List<Object>>> a = avant.stream().collect(Collectors.groupingBy(qui, Collectors.mapping(trace, Collectors.toSet())));
        Map<UUID, Set<List<Object>>> b = apres.stream().collect(Collectors.groupingBy(qui, Collectors.mapping(trace, Collectors.toSet())));
        Set<UUID> tous = new HashSet<>(a.keySet());
        tous.addAll(b.keySet());
        tous.removeIf(x -> Objects.equals(a.get(x), b.get(x)));
        return tous;
    }

    /**
     * Un autre enseignant prend ces affectations. Vrai si ses cours sont publiés tout de suite ; faux si ses heures ne vont pas et qu'un projet est à corriger.
     * Sans cours publié, il n'y a rien à changer.
     */
    public boolean changerEnseignant(Collection<AffectationEnseignant> affectations, UUID ancienId, Enseignant nouveau) {
        AnneeScolaire annee = affectations.iterator().next().getAnneeScolaire();
        Set<String> touches = affectations.stream().map(a -> a.getClasse().getId() + "/" + a.getMatiere().getId()).collect(Collectors.toSet());
        EmploiDuTemps projet = projet(annee.getId());
        if (projet != null) {
            deLui(coursRepository.findByEmploiDuTempsIdOrderByHeureDebut(projet.getId()), touches, ancienId).forEach(c -> c.setEnseignant(nouveau));
        }
        List<CreneauEdt> enVigueur = coursRepository.findEnVigueur(annee.getId(), TenantContext.get(), jourDeReference(annee.getId()));
        List<CreneauEdt> siens = deLui(enVigueur, touches, ancienId);
        if (siens.isEmpty()) {
            return true;
        }
        List<CreneauEdt> autres = enVigueur.stream().filter(c -> !siens.contains(c)).toList();
        var disponibilites = programmes.lireDisponibilites(annee.getId());
        boolean libre = siens.stream().allMatch(c -> disponibilites.peut(nouveau.getId(), c.plage())
                && autres.stream().noneMatch(a -> a.getEnseignant().getId().equals(nouveau.getId()) && a.plage().chevauche(c.plage())));
        if (!libre && projet != null) {
            return false;
        }
        EmploiDuTemps version = nouvelle(annee, libre ? StatutEmploiDuTemps.REMPLACE : StatutEmploiDuTemps.PROJET);
        List<CreneauEdt> copies = copier(enVigueur, version);
        deLui(copies, touches, ancienId).forEach(c -> c.setEnseignant(nouveau));
        coursRepository.flush();
        if (libre) {
            appliquer(version, jourDeReference(annee.getId()), copies);
        }
        return libre;
    }

    /** L'enseignant a-t-il des cours publiés dans cette classe et cette matière ? */
    @Transactional(readOnly = true)
    public boolean aDesCours(AffectationEnseignant a) {
        UUID anneeId = a.getAnneeScolaire().getId();
        return !deLui(coursRepository.findEnVigueur(anneeId, TenantContext.get(), jourDeReference(anneeId)), Set.of(a.getClasse().getId() + "/" + a.getMatiere().getId()), a.getEnseignant().getId()).isEmpty();
    }

    private static List<CreneauEdt> deLui(List<CreneauEdt> cours, Set<String> touches, UUID enseignantId) {
        return cours.stream().filter(c -> c.getEnseignant().getId().equals(enseignantId) && touches.contains(c.getClasse().getId() + "/" + c.getMatiere().getId())).toList();
    }

    private List<CreneauEdt> copier(List<CreneauEdt> origine, EmploiDuTemps vers) {
        return coursRepository.saveAll(origine.stream().map(c -> creer(vers, c.getClasse(), c.getMatiere(), c.getEnseignant(), c.getSalle(), c.plage(), c.getCodeRegroupement())).toList());
    }

    private List<CreneauEdt> poser(EmploiDuTemps projet, Demande d, Salle salle, PlageHoraire heure) {
        String code = code(d.classes());
        return coursRepository.saveAll(d.classes().stream().map(c -> creer(projet, c, d.matiere(), d.enseignant(), salle, heure, code)).toList());
    }

    private static CreneauEdt creer(EmploiDuTemps version, Classe classe, Matiere matiere, Enseignant enseignant, Salle salle, PlageHoraire heure, String code) {
        return CreneauEdt.builder().emploiDuTemps(version).anneeScolaire(version.getAnneeScolaire()).classe(classe).matiere(matiere).enseignant(enseignant).salle(salle)
                .jourSemaine(heure.jour()).heureDebut(heure.debut()).heureFin(heure.fin()).codeRegroupement(code).build();
    }

    /** Un cours commun porte un code à lui : les classes réunies le partagent. */
    private static String code(List<Classe> classes) {
        return classes.size() < 2 ? null : UUID.randomUUID().toString();
    }

    private static List<CreneauEdt> memeCours(List<CreneauEdt> cours, UUID coursId) {
        CreneauEdt choisi = cours.stream().filter(c -> c.getId().equals(coursId)).findFirst().orElseThrow(() -> new ResourceNotFoundException("Cours", coursId));
        return choisi.getCodeRegroupement() == null ? List.of(choisi) : cours.stream().filter(c -> choisi.getCodeRegroupement().equals(c.getCodeRegroupement())).toList();
    }

    private static Collection<List<CreneauEdt>> grouper(List<CreneauEdt> cours) {
        return cours.stream().collect(Collectors.groupingBy(c -> c.getCodeRegroupement() == null ? c.getId().toString() : c.getCodeRegroupement())).values();
    }

    private EmploiDuTemps nouvelle(AnneeScolaire annee, StatutEmploiDuTemps statut) {
        int derniere = repository.findByAnneeScolaireIdAndEtablissementIdOrderByVersionDesc(annee.getId(), TenantContext.get()).stream().mapToInt(EmploiDuTemps::getVersion).max().orElse(0);
        EmploiDuTemps version = EmploiDuTemps.builder().anneeScolaire(annee).version(derniere + 1).statut(statut).creeLe(LocalDateTime.now()).build();
        if (statut != StatutEmploiDuTemps.PROJET) {
            // Publiée dans la foulée par appliquer() ; d'ici là, elle ne s'applique aucun jour.
            version.setPublieLe(LocalDateTime.now());
            version.setDateEffet(annee.getDateDebut());
            version.setFinEffet(annee.getDateDebut().minusDays(1));
        }
        return repository.saveAndFlush(version);
    }

    private EmploiDuTemps projet(UUID anneeId) {
        return repository.findByAnneeScolaireIdAndStatut(anneeId, StatutEmploiDuTemps.PROJET).orElse(null);
    }

    private EmploiDuTemps projetOuRefus(UUID id) {
        EmploiDuTemps version = version(id);
        if (version.getStatut() != StatutEmploiDuTemps.PROJET) {
            throw new RegleGestionException("Cette version est déjà publiée. Préparez une nouvelle version pour la changer.");
        }
        return version;
    }

    private EmploiDuTemps version(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Emploi du temps", id));
    }

    private AnneeScolaire annee(UUID id) {
        return anneeRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Année scolaire", id));
    }

    private VersionDto presenter(EmploiDuTemps v, LocalDate jour) {
        Utilisateur par = v.getPubliePar();
        boolean enVigueur = jour != null && v.getStatut() != StatutEmploiDuTemps.PROJET && !v.getDateEffet().isAfter(jour) && (v.getFinEffet() == null || !v.getFinEffet().isBefore(jour));
        return new VersionDto(v.getId(), v.getVersion(), v.getStatut(), v.getDateEffet(), v.getFinEffet(), enVigueur, v.getPublieLe(), par == null ? null : par.getPrenom() + " " + par.getNom(),
                coursRepository.countByEmploiDuTempsId(v.getId()));
    }

    static CoursDto presenter(CreneauEdt c) {
        return new CoursDto(c.getId(), c.getClasse().getId(), c.getClasse().getNom(), c.getMatiere().getId(), c.getMatiere().getLibelle(), c.getEnseignant().getId(), ControleEdt.nom(c.getEnseignant()),
                c.getSalle().getId(), c.getSalle().getNom(), c.getJourSemaine(), c.getHeureDebut(), c.getHeureFin(), c.getCodeRegroupement());
    }
}
