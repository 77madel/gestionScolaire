package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.Niveau;
import com.gestionscolaire.model.enums.Cycle;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.NiveauRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.Ecue;
import com.gestionscolaire.universite.model.NoteLmd;
import com.gestionscolaire.universite.model.ParametresLmd;
import com.gestionscolaire.universite.model.Parcours;
import com.gestionscolaire.universite.model.Semestre;
import com.gestionscolaire.universite.model.SessionExamen;
import com.gestionscolaire.universite.model.UniteEnseignement;
import com.gestionscolaire.universite.repository.EcueRepository;
import com.gestionscolaire.universite.repository.NoteLmdRepository;
import com.gestionscolaire.universite.repository.ParametresLmdRepository;
import com.gestionscolaire.universite.repository.ParcoursRepository;
import com.gestionscolaire.universite.repository.SemestreRepository;
import com.gestionscolaire.universite.repository.UniteEnseignementRepository;
import com.gestionscolaire.universite.web.LmdDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Module université (étape 8) : offre de formation, saisie des notes par session, résultats
 * semestriels, relevé de notes et progression annuelle. Toutes les lectures et écritures sont
 * limitées à l'établissement de la requête.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class LmdService {

    private final ParcoursRepository parcoursRepository;
    private final SemestreRepository semestreRepository;
    private final UniteEnseignementRepository ueRepository;
    private final EcueRepository ecueRepository;
    private final NoteLmdRepository noteRepository;
    private final ParametresLmdRepository parametresRepository;
    private final NiveauRepository niveauRepository;
    private final ClasseRepository classeRepository;
    private final InscriptionRepository inscriptionRepository;
    private final AnneeScolaireRepository anneeScolaireRepository;
    private final EtablissementRepository etablissementRepository;
    private final SecurityService securityService;

    // ---------------------------------------------------------------- réglages

    @Transactional(readOnly = true)
    public ParametresLmd parametres() {
        UUID etablissementId = TenantContext.get();
        return parametresRepository.findById(etablissementId).orElseGet(() -> ParametresLmd.parDefaut(etablissementId));
    }

    public ParametresLmd enregistrerParametres(LmdDto.Parametres dto) {
        ParametresLmd parametres = parametres();
        parametres.setSeuilValidation(dto.seuilValidation());
        parametres.setCompensation(dto.compensation());
        parametres.setRegleRattrapage(dto.regleRattrapage());
        parametres.setDetteCreditsMax(dto.detteCreditsMax());
        return parametresRepository.save(parametres);
    }

    // ---------------------------------------------------------------- offre de formation

    @Transactional(readOnly = true)
    public List<Parcours> parcours() {
        return parcoursRepository.findByEtablissementIdOrderByDomaineAscMentionAscLibelleAsc(TenantContext.get());
    }

    public Parcours creerParcours(LmdDto.SaisieParcours dto) {
        if (parcoursRepository.existsByEtablissementIdAndDomaineIgnoreCaseAndMentionIgnoreCaseAndLibelleIgnoreCase(
                TenantContext.get(), dto.domaine().trim(), dto.mention().trim(), dto.libelle().trim())) {
            throw new RegleGestionException("Ce parcours existe déjà.");
        }
        Parcours parcours = Parcours.builder().domaine(dto.domaine().trim()).mention(dto.mention().trim())
                .libelle(dto.libelle().trim()).build();
        parcours.setGroupes(groupes(dto.groupeIds()));
        return parcoursRepository.save(parcours);
    }

    public Parcours modifierParcours(UUID id, LmdDto.SaisieParcours dto) {
        Parcours parcours = parcours(id);
        parcours.setDomaine(dto.domaine().trim());
        parcours.setMention(dto.mention().trim());
        parcours.setLibelle(dto.libelle().trim());
        parcours.setGroupes(groupes(dto.groupeIds()));
        return parcoursRepository.save(parcours);
    }

    public void supprimerParcours(UUID id) {
        Parcours parcours = parcours(id);
        List<Semestre> semestres = semestreRepository.findByParcoursIdOrderByNumeroAsc(id);
        exigerSansNote(ecuesDe(semestres), "ce parcours");
        parcoursRepository.delete(parcours);
    }

    @Transactional(readOnly = true)
    public List<Semestre> semestres(UUID parcoursId) {
        parcours(parcoursId);
        return semestreRepository.findByParcoursIdOrderByNumeroAsc(parcoursId);
    }

    /** Semestres d'un niveau dans un parcours (L1 : S1 et S2). */
    @Transactional(readOnly = true)
    public List<Semestre> semestres(UUID parcoursId, UUID niveauId) {
        parcours(parcoursId);
        return semestreRepository.findByParcoursIdAndNiveauIdOrderByNumeroAsc(parcoursId, niveauId);
    }

    @Transactional(readOnly = true)
    public int creditsTotal(UUID parcoursId, UUID niveauId) {
        return semestres(parcoursId, niveauId).stream().mapToInt(s -> creditsTotal(s.getId())).sum();
    }

    @Transactional(readOnly = true)
    public int creditsTotal(UUID semestreId) {
        return ueRepository.findBySemestreIdOrderByCodeAsc(semestreId).stream().mapToInt(UniteEnseignement::getCredits).sum();
    }

    public Semestre creerSemestre(LmdDto.SaisieSemestre dto) {
        Parcours parcours = parcours(dto.parcoursId());
        Niveau niveau = niveauRepository.findById(dto.niveauId())
                .orElseThrow(() -> new ResourceNotFoundException("Niveau", dto.niveauId()));
        securityService.verifierMemeEtablissement(niveau.getEtablissementId());
        if (niveau.getCycle() != Cycle.UNIVERSITE) {
            throw new RegleGestionException("Un semestre se rattache à un niveau universitaire (Licence 1, Master 1...).");
        }
        if (semestreRepository.existsByParcoursIdAndNumero(parcours.getId(), dto.numero())) {
            throw new RegleGestionException("Le semestre S" + dto.numero() + " existe déjà dans ce parcours.");
        }
        if (semestreRepository.findByParcoursIdAndNiveauIdOrderByNumeroAsc(parcours.getId(), niveau.getId()).size() >= 2) {
            throw new RegleGestionException("Le niveau " + niveau.getLibelle() + " a déjà ses deux semestres dans ce parcours.");
        }
        return semestreRepository.save(Semestre.builder().parcours(parcours).niveau(niveau).numero(dto.numero()).build());
    }

    public void supprimerSemestre(UUID id) {
        Semestre semestre = semestre(id);
        exigerSansNote(ecuesDe(List.of(semestre)), "ce semestre");
        semestreRepository.delete(semestre);
    }

    @Transactional(readOnly = true)
    public List<UniteEnseignement> ues(UUID semestreId) {
        semestre(semestreId);
        return ueRepository.findBySemestreIdOrderByCodeAsc(semestreId);
    }

    @Transactional(readOnly = true)
    public List<Ecue> ecues(UUID ueId) {
        return ecueRepository.findByUeIdOrderByLibelleAsc(ueId);
    }

    public UniteEnseignement creerUe(LmdDto.SaisieUe dto) {
        Semestre semestre = semestre(dto.semestreId());
        if (ueRepository.existsBySemestreIdAndCodeIgnoreCase(semestre.getId(), dto.code().trim())) {
            throw new RegleGestionException("Le code d'UE " + dto.code().trim() + " existe déjà dans ce semestre.");
        }
        return ueRepository.save(UniteEnseignement.builder().semestre(semestre).code(dto.code().trim())
                .libelle(dto.libelle().trim()).credits(dto.credits()).build());
    }

    public void supprimerUe(UUID id) {
        UniteEnseignement ue = ue(id);
        exigerSansNote(ecueRepository.findByUeIdOrderByLibelleAsc(id), "cette UE");
        ueRepository.delete(ue);
    }

    public Ecue creerEcue(LmdDto.SaisieEcue dto) {
        UniteEnseignement ue = ue(dto.ueId());
        return ecueRepository.save(Ecue.builder().ue(ue).libelle(dto.libelle().trim()).coefficient(dto.coefficient()).build());
    }

    public void supprimerEcue(UUID id) {
        Ecue ecue = ecue(id);
        exigerSansNote(List.of(ecue), "cet ECUE");
        ecueRepository.delete(ecue);
    }

    // ---------------------------------------------------------------- notes

    /** Grille de saisie d'un ECUE : les étudiants du semestre, leur note et si la saisie leur est ouverte. */
    @Transactional(readOnly = true)
    public List<LmdDto.LigneNote> grille(UUID ecueId, UUID anneeScolaireId, SessionExamen session) {
        Ecue ecue = ecue(ecueId);
        AnneeScolaire annee = annee(anneeScolaireId);
        Semestre semestre = ecue.getUe().getSemestre();
        Map<UUID, CalculLmd.ResultatSemestre> resultats = resultatsParEtudiant(semestre, annee);
        Map<UUID, NoteLmd> notes = noteRepository.findByEcueIdInAndAnneeScolaireId(List.of(ecueId), anneeScolaireId).stream()
                .filter(n -> n.getSession() == session)
                .collect(Collectors.toMap(n -> n.getEleve().getId(), n -> n, (a, b) -> b));
        return etudiants(semestre, annee).stream()
                .map(i -> {
                    Eleve e = i.getEleve();
                    NoteLmd note = notes.get(e.getId());
                    String refus = refusSaisie(ecue, session, resultats.get(e.getId()));
                    return new LmdDto.LigneNote(e.getId(), e.getMatricule(), e.getNom(), e.getPrenom(),
                            i.getClasse().getNom(), note == null ? null : note.getValeur(), refus == null);
                })
                .toList();
    }

    public NoteLmd saisirNote(LmdDto.SaisieNote dto) {
        Ecue ecue = ecue(dto.ecueId());
        AnneeScolaire annee = annee(dto.anneeScolaireId());
        Semestre semestre = ecue.getUe().getSemestre();
        Inscription inscription = etudiants(semestre, annee).stream()
                .filter(i -> i.getEleve().getId().equals(dto.eleveId())).findFirst()
                .orElseThrow(() -> new RegleGestionException("Cet étudiant n'est pas inscrit dans ce semestre pour cette année."));
        String refus = refusSaisie(ecue, dto.session(), resultat(semestre, inscription.getEleve(), annee));
        if (refus != null) {
            throw new RegleGestionException(refus);
        }
        NoteLmd note = noteRepository.findByEcueIdAndEleveIdAndAnneeScolaireIdAndSession(ecue.getId(), dto.eleveId(),
                        annee.getId(), dto.session())
                .orElseGet(() -> NoteLmd.builder().ecue(ecue).eleve(inscription.getEleve()).anneeScolaire(annee)
                        .session(dto.session()).build());
        note.setValeur(dto.valeur());
        note.setDateSaisie(LocalDate.now());
        return noteRepository.save(note);
    }

    /** null si la saisie est permise, sinon le motif du refus. */
    private String refusSaisie(Ecue ecue, SessionExamen session, CalculLmd.ResultatSemestre resultat) {
        String codeUe = ecue.getUe().getCode();
        CalculLmd.ResultatUe ue = resultat == null ? null
                : resultat.ues().stream().filter(u -> u.ueId().equals(ecue.getUe().getId())).findFirst().orElse(null);
        if (ue != null && ue.capitalisee()) {
            return "L'UE " + codeUe + " est déjà acquise (capitalisée) : aucune nouvelle note n'est nécessaire.";
        }
        if (session == SessionExamen.RATTRAPAGE
                && (resultat == null || !resultat.rattrapageOuvert() || !resultat.uesARattraper().contains(codeUe))) {
            return "Le rattrapage n'est ouvert que pour les UE non acquises d'un semestre non validé après la session normale.";
        }
        return null;
    }

    // ---------------------------------------------------------------- résultats

    @Transactional(readOnly = true)
    public List<LmdDto.ResultatEtudiant> resultats(UUID semestreId, UUID anneeScolaireId) {
        Semestre semestre = semestre(semestreId);
        AnneeScolaire annee = annee(anneeScolaireId);
        Map<UUID, CalculLmd.ResultatSemestre> resultats = resultatsParEtudiant(semestre, annee);
        return etudiants(semestre, annee).stream()
                .map(i -> new LmdDto.ResultatEtudiant(i.getEleve().getId(), i.getEleve().getMatricule(), i.getEleve().getNom(),
                        i.getEleve().getPrenom(), i.getClasse().getNom(), resultats.get(i.getEleve().getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public LmdDto.Releve releve(UUID semestreId, UUID anneeScolaireId, UUID eleveId) {
        Semestre semestre = semestre(semestreId);
        AnneeScolaire annee = annee(anneeScolaireId);
        Inscription inscription = etudiants(semestre, annee).stream()
                .filter(i -> i.getEleve().getId().equals(eleveId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Aucun relevé : étudiant non inscrit dans ce semestre."));
        Eleve e = inscription.getEleve();
        Parcours p = semestre.getParcours();
        String etablissement = etablissementRepository.findById(TenantContext.get()).map(x -> x.getNom()).orElse("");
        return new LmdDto.Releve(etablissement, p.getDomaine(), p.getMention(), p.getLibelle(), semestre.code(),
                semestre.getNiveau().getLibelle(), annee.getLibelle(), e.getMatricule(), e.getNom(), e.getPrenom(),
                e.getDateNaissance(), e.getLieuNaissance(), resultat(semestre, e, annee));
    }

    /** Décision de fin d'année d'un niveau du parcours, pour chacun de ses étudiants. */
    @Transactional(readOnly = true)
    public List<LmdDto.Progression> progression(UUID parcoursId, UUID niveauId, UUID anneeScolaireId) {
        List<Semestre> semestres = semestres(parcoursId, niveauId);
        AnneeScolaire annee = annee(anneeScolaireId);
        ParametresLmd parametres = parametres();
        if (semestres.isEmpty()) {
            return List.of();
        }
        Map<UUID, Map<Semestre, CalculLmd.ResultatSemestre>> parEtudiant = new HashMap<>();
        Map<UUID, Inscription> inscriptions = new HashMap<>();
        for (Semestre s : semestres) {
            Map<UUID, CalculLmd.ResultatSemestre> resultats = resultatsParEtudiant(s, annee);
            for (Inscription i : etudiants(s, annee)) {
                inscriptions.putIfAbsent(i.getEleve().getId(), i);
                parEtudiant.computeIfAbsent(i.getEleve().getId(), k -> new java.util.LinkedHashMap<>())
                        .put(s, resultats.get(i.getEleve().getId()));
            }
        }
        List<LmdDto.Progression> lignes = new ArrayList<>();
        for (Map.Entry<UUID, Inscription> entree : inscriptions.entrySet()) {
            Map<Semestre, CalculLmd.ResultatSemestre> parSemestre = parEtudiant.get(entree.getKey());
            List<CalculLmd.ResultatSemestre> liste = semestres.stream().map(parSemestre::get).toList();
            Eleve e = entree.getValue().getEleve();
            lignes.add(new LmdDto.Progression(e.getId(), e.getMatricule(), e.getNom(), e.getPrenom(),
                    entree.getValue().getClasse().getNom(),
                    liste.stream().mapToInt(CalculLmd.ResultatSemestre::creditsAcquis).sum(),
                    liste.stream().mapToInt(CalculLmd.ResultatSemestre::creditsTotal).sum(),
                    CalculLmd.decisionAnnuelle(liste, parametres),
                    semestres.stream().map(s -> new LmdDto.CreditsSemestre(s.code(), parSemestre.get(s).creditsAcquis(),
                            parSemestre.get(s).creditsTotal(), parSemestre.get(s).valide())).toList()));
        }
        lignes.sort(Comparator.comparing(LmdDto.Progression::nom).thenComparing(LmdDto.Progression::prenom));
        return lignes;
    }

    /** Résultat d'un étudiant à un semestre pour une année, UE capitalisées des années précédentes comprises. */
    @Transactional(readOnly = true)
    public CalculLmd.ResultatSemestre resultat(Semestre semestre, Eleve eleve, AnneeScolaire annee) {
        List<UniteEnseignement> ues = ueRepository.findBySemestreIdOrderByCodeAsc(semestre.getId());
        Map<UUID, List<Ecue>> ecuesParUe = ecuesParUe(ues);
        List<UUID> ecueIds = ecuesParUe.values().stream().flatMap(List::stream).map(Ecue::getId).toList();
        List<NoteLmd> notes = ecueIds.isEmpty() ? List.of() : noteRepository.findByEcueIdInAndEleveId(ecueIds, eleve.getId());
        return calculerAvecCapitalisation(ues, ecuesParUe, notes, annee, parametres());
    }

    private Map<UUID, CalculLmd.ResultatSemestre> resultatsParEtudiant(Semestre semestre, AnneeScolaire annee) {
        List<UniteEnseignement> ues = ueRepository.findBySemestreIdOrderByCodeAsc(semestre.getId());
        Map<UUID, List<Ecue>> ecuesParUe = ecuesParUe(ues);
        List<UUID> ecueIds = ecuesParUe.values().stream().flatMap(List::stream).map(Ecue::getId).toList();
        Map<UUID, List<NoteLmd>> notesParEtudiant = (ecueIds.isEmpty() ? List.<NoteLmd>of() : noteRepository.findByEcueIdIn(ecueIds))
                .stream().collect(Collectors.groupingBy(n -> n.getEleve().getId()));
        ParametresLmd parametres = parametres();
        Map<UUID, CalculLmd.ResultatSemestre> resultats = new HashMap<>();
        for (Inscription i : etudiants(semestre, annee)) {
            resultats.put(i.getEleve().getId(), calculerAvecCapitalisation(ues, ecuesParUe,
                    notesParEtudiant.getOrDefault(i.getEleve().getId(), List.of()), annee, parametres));
        }
        return resultats;
    }

    /**
     * Rejoue les années précédentes dans l'ordre : toute UE dont les crédits y ont été acquis
     * (seule ou par compensation) est capitalisée pour les années suivantes.
     */
    private static CalculLmd.ResultatSemestre calculerAvecCapitalisation(List<UniteEnseignement> ues,
                                                                         Map<UUID, List<Ecue>> ecuesParUe,
                                                                         List<NoteLmd> notes, AnneeScolaire annee,
                                                                         ParametresLmd parametres) {
        Map<UUID, BigDecimal> capitalisees = new HashMap<>();
        List<AnneeScolaire> anneesPrecedentes = notes.stream().map(NoteLmd::getAnneeScolaire)
                .filter(a -> a.getDateDebut().isBefore(annee.getDateDebut()))
                .collect(Collectors.toMap(AnneeScolaire::getId, a -> a, (a, b) -> a)).values().stream()
                .sorted(Comparator.comparing(AnneeScolaire::getDateDebut)).toList();
        for (AnneeScolaire precedente : anneesPrecedentes) {
            CalculLmd.ResultatSemestre r = CalculLmd.semestre(entrees(ues, ecuesParUe, notes, precedente.getId(), capitalisees), parametres);
            r.ues().stream().filter(u -> u.creditsAcquis() > 0).forEach(u -> capitalisees.putIfAbsent(u.ueId(), u.moyenne()));
        }
        return CalculLmd.semestre(entrees(ues, ecuesParUe, notes, annee.getId(), capitalisees), parametres);
    }

    private static List<CalculLmd.UeCalcul> entrees(List<UniteEnseignement> ues, Map<UUID, List<Ecue>> ecuesParUe,
                                                    List<NoteLmd> notes, UUID anneeId, Map<UUID, BigDecimal> capitalisees) {
        Map<String, BigDecimal> parCle = new HashMap<>();
        for (NoteLmd n : notes) {
            if (n.getAnneeScolaire().getId().equals(anneeId)) {
                parCle.put(n.getEcue().getId() + "/" + n.getSession(), n.getValeur());
            }
        }
        return ues.stream().map(ue -> new CalculLmd.UeCalcul(ue.getId(), ue.getCode(), ue.getLibelle(), ue.getCredits(),
                        ecuesParUe.getOrDefault(ue.getId(), List.of()).stream()
                                .map(e -> new CalculLmd.EcueCalcul(e.getId(), e.getLibelle(), e.getCoefficient(),
                                        parCle.get(e.getId() + "/" + SessionExamen.NORMALE),
                                        parCle.get(e.getId() + "/" + SessionExamen.RATTRAPAGE)))
                                .toList(),
                        capitalisees.get(ue.getId())))
                .toList();
    }

    private Map<UUID, List<Ecue>> ecuesParUe(List<UniteEnseignement> ues) {
        if (ues.isEmpty()) {
            return Map.of();
        }
        return ecueRepository.findByUeIdIn(ues.stream().map(UniteEnseignement::getId).toList()).stream()
                .sorted(Comparator.comparing(Ecue::getLibelle))
                .collect(Collectors.groupingBy(e -> e.getUe().getId()));
    }

    /** Inscriptions validées de l'année dans les groupes du niveau du semestre (et du parcours s'il en désigne). */
    @Transactional(readOnly = true)
    public List<Inscription> etudiants(Semestre semestre, AnneeScolaire annee) {
        UUID etablissementId = TenantContext.get();
        Set<UUID> groupesDuParcours = semestre.getParcours().getGroupes().stream().map(Classe::getId).collect(Collectors.toSet());
        Set<UUID> classes = new HashSet<>();
        for (Classe c : classeRepository.findByNiveauIdAndAnneeScolaireIdAndEtablissementId(semestre.getNiveau().getId(),
                annee.getId(), etablissementId)) {
            if (groupesDuParcours.isEmpty() || groupesDuParcours.contains(c.getId())) {
                classes.add(c.getId());
            }
        }
        List<Inscription> inscriptions = new ArrayList<>();
        for (UUID classeId : classes) {
            inscriptions.addAll(inscriptionRepository.findByClasseIdAndStatutAndEtablissementId(classeId, StatutDossier.VALIDE,
                    etablissementId));
        }
        inscriptions.sort(Comparator.comparing((Inscription i) -> i.getEleve().getNom())
                .thenComparing(i -> i.getEleve().getPrenom()));
        return inscriptions;
    }

    // ---------------------------------------------------------------- accès

    private Set<Classe> groupes(List<UUID> ids) {
        Set<Classe> groupes = new HashSet<>();
        if (ids == null) {
            return groupes;
        }
        for (UUID id : ids) {
            Classe c = classeRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Groupe", id));
            securityService.verifierMemeEtablissement(c.getEtablissementId());
            if (c.getNiveau() == null || c.getNiveau().getCycle() != Cycle.UNIVERSITE) {
                throw new RegleGestionException("Le groupe " + c.getNom() + " n'est pas un groupe universitaire.");
            }
            groupes.add(c);
        }
        return groupes;
    }

    private void exigerSansNote(List<Ecue> ecues, String quoi) {
        if (!ecues.isEmpty() && !noteRepository.findByEcueIdIn(ecues.stream().map(Ecue::getId).toList()).isEmpty()) {
            throw new RegleGestionException("Des notes ont déjà été saisies pour " + quoi + " : suppression impossible.");
        }
    }

    private List<Ecue> ecuesDe(List<Semestre> semestres) {
        List<UUID> ueIds = semestres.stream()
                .flatMap(s -> ueRepository.findBySemestreIdOrderByCodeAsc(s.getId()).stream())
                .map(UniteEnseignement::getId).toList();
        return ueIds.isEmpty() ? List.of() : ecueRepository.findByUeIdIn(ueIds);
    }

    public Parcours parcours(UUID id) {
        Parcours p = parcoursRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Parcours", id));
        securityService.verifierMemeEtablissement(p.getEtablissementId());
        return p;
    }

    public Semestre semestre(UUID id) {
        Semestre s = semestreRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Semestre", id));
        securityService.verifierMemeEtablissement(s.getEtablissementId());
        return s;
    }

    private UniteEnseignement ue(UUID id) {
        UniteEnseignement ue = ueRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("UE", id));
        securityService.verifierMemeEtablissement(ue.getEtablissementId());
        return ue;
    }

    private Ecue ecue(UUID id) {
        Ecue e = ecueRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("ECUE", id));
        securityService.verifierMemeEtablissement(e.getEtablissementId());
        return e;
    }

    private AnneeScolaire annee(UUID id) {
        AnneeScolaire a = anneeScolaireRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Année scolaire", id));
        securityService.verifierMemeEtablissement(a.getEtablissementId());
        return a;
    }
}
