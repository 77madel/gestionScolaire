package com.gestionscolaire.universite.service;

import com.gestionscolaire.universite.model.Droit;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.AxeEtat;
import com.gestionscolaire.universite.model.DomaineStatistique;
import com.gestionscolaire.universite.model.ModeleEtat;
import com.gestionscolaire.universite.model.ReglageStatistique;
import com.gestionscolaire.universite.repository.ModeleEtatRepository;
import com.gestionscolaire.universite.repository.ReglageStatistiqueRepository;
import com.gestionscolaire.universite.service.ClassementEtudiants.Inscrit;
import com.gestionscolaire.universite.service.StatistiquesEtudiants.Resultat;
import com.gestionscolaire.universite.web.ScolariteDto.AnneeDto;
import com.gestionscolaire.universite.web.StatistiqueDtos.AxeDto;
import com.gestionscolaire.universite.web.StatistiqueDtos.ColonneDto;
import com.gestionscolaire.universite.web.StatistiqueDtos.LigneDto;
import com.gestionscolaire.universite.web.StatistiqueDtos.ModeleEtatDto;
import com.gestionscolaire.universite.web.StatistiqueDtos.ReglageStatistiqueDto;
import com.gestionscolaire.universite.web.StatistiqueDtos.StatistiqueDto;
import com.gestionscolaire.universite.web.StatistiqueDtos.TableauDto;
import com.gestionscolaire.universite.web.UniversiteDto.UniteDto;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Tableaux de bord par domaine et états statistiques de la tutelle, à l'écran, en PDF et en classeur (EF-PIL-01 à 08). */
@Service
@RequiredArgsConstructor
@Transactional
public class StatistiqueService {

    private static final int PERIODE_DEFAUT_JOURS = 27;

    private final ReglageStatistiqueRepository reglageRepository;
    private final ModeleEtatRepository modeleRepository;
    private final StatistiquesEtudiants etudiants;
    private final StatistiquesFinances finances;
    private final StatistiquesActivite activite;
    private final ClassementEtudiants classement;
    private final AnneeUniversitaireService anneeService;
    private final StructureService structureService;
    private final PlanningService planningService;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    /** precedente : null quand l'université n'a pas d'année plus ancienne. */
    record Annees(AnneeDto annee, AnneeDto precedente) {
    }

    // --- Tableaux de bord ---

    /** du, au : seulement pour les salles ; par défaut, les quatre dernières semaines. */
    @Transactional(readOnly = true)
    public StatistiqueDto domaine(DomaineStatistique domaine, UUID anneeId, LocalDate du, LocalDate au) {
        if (domaine == DomaineStatistique.FINANCES && !contexte.peut(Droit.FINANCES_VOIR)) {
            throw new AccessDeniedException("Vos droits ne permettent pas de voir les finances.");
        }
        if ((domaine == DomaineStatistique.HEURES || domaine == DomaineStatistique.SALLES) && contexte.perimetre().limite()) {
            throw new RegleGestionException("Ces chiffres portent sur toute l'université : votre compte n'en voit qu'une partie.");
        }
        Annees annees = annees(anneeId);
        Resultat r = switch (domaine) {
            case EFFECTIFS -> etudiants.effectifs(annees);
            case ADMISSIONS -> etudiants.admissions(annees);
            case REUSSITE -> etudiants.reussite(annees);
            case FINANCES -> finances.finances(annees);
            case HEURES -> activite.enseignement(annees, contexte.peut(Droit.ETATS_PAYER));
            case SALLES -> salles(annees.annee(), du, au);
        };
        return new StatistiqueDto(domaine.getLibelle(), null, annees.annee().libelle(), annees.precedente() == null ? null : annees.precedente().libelle(), r.chiffres(), r.tableaux());
    }

    @Transactional(readOnly = true)
    public PlanningService.Document exporter(DomaineStatistique domaine, UUID anneeId, LocalDate du, LocalDate au, boolean classeur) {
        return DocumentStatistique.produire(planningService.etablissement(), domaine(domaine, anneeId, du, au), "statistiques-" + domaine.name().toLowerCase(), classeur);
    }

    private Resultat salles(AnneeDto annee, LocalDate du, LocalDate au) {
        LocalDate fin = au != null ? au : LocalDate.now().isAfter(annee.dateFin()) ? annee.dateFin() : LocalDate.now().isBefore(annee.dateDebut()) ? annee.dateDebut() : LocalDate.now();
        LocalDate debut = du != null ? du : fin.minusDays(PERIODE_DEFAUT_JOURS).isBefore(annee.dateDebut()) ? annee.dateDebut() : fin.minusDays(PERIODE_DEFAUT_JOURS);
        if (fin.isBefore(debut) || debut.isBefore(annee.dateDebut()) || fin.isAfter(annee.dateFin())) {
            throw new RegleGestionException("Choisissez une période de l'année, du " + annee.dateDebut().format(ControlePlanning.DATE) + " au " + annee.dateFin().format(ControlePlanning.DATE) + ".");
        }
        return activite.salles(debut, fin, lireReglage());
    }

    private Annees annees(UUID anneeId) {
        anneeService.annee(anneeId);
        List<AnneeDto> toutes = anneeService.lister();
        AnneeDto annee = toutes.stream().filter(a -> a.id().equals(anneeId)).findFirst().orElseThrow(() -> new ResourceNotFoundException("Année", anneeId));
        return new Annees(annee, toutes.stream().filter(a -> a.dateDebut().isBefore(annee.dateDebut())).max(Comparator.comparing(AnneeDto::dateDebut)).orElse(null));
    }

    // --- Réglage ---

    @Transactional(readOnly = true)
    public ReglageStatistiqueDto reglage() {
        ReglageStatistique r = lireReglage();
        return new ReglageStatistiqueDto(r.getOuverture(), r.getFermeture(), r.getCreneau(), r.listeJours());
    }

    public ReglageStatistiqueDto regler(ReglageStatistiqueDto dto) {
        if (!dto.fermeture().isAfter(dto.ouverture())) {
            throw new RegleGestionException("La fermeture doit suivre l'ouverture.");
        }
        String avant = reglage().toString();
        ReglageStatistique r = lireReglage();
        r.setOuverture(dto.ouverture());
        r.setFermeture(dto.fermeture());
        r.setCreneau(dto.creneau());
        r.setJours(dto.jours().stream().distinct().sorted().map(String::valueOf).collect(Collectors.joining(",")));
        reglageRepository.saveAndFlush(r);
        ReglageStatistiqueDto apres = reglage();
        contexte.tracer("REGLAGE_STATISTIQUES", "ReglageStatistique", r.getEtablissementId(), avant, apres.toString());
        return apres;
    }

    private ReglageStatistique lireReglage() {
        UUID id = TenantContext.get();
        return reglageRepository.findById(id).orElseGet(() -> ReglageStatistique.builder().etablissementId(id).build());
    }

    // --- États de la tutelle ---

    @Transactional(readOnly = true)
    public List<AxeDto> axes() {
        return Arrays.stream(AxeEtat.values()).map(a -> new AxeDto(a, a.getLibelle(), a.isEnColonnes())).toList();
    }

    @Transactional(readOnly = true)
    public List<ModeleEtatDto> etats() {
        return modeleRepository.findByEtablissementIdOrderByTitreAsc(TenantContext.get()).stream().map(StatistiqueService::toDto).toList();
    }

    /** id : null pour un nouvel état. */
    public ModeleEtatDto enregistrer(UUID id, ModeleEtatDto dto) {
        if (!dto.colonnes().isEnColonnes()) {
            throw new RegleGestionException("« " + dto.colonnes().getLibelle() + " » a trop de valeurs pour tenir en colonnes : mettez ce critère en lignes.");
        }
        if (dto.lignes() == dto.colonnes() || dto.sousLignes() != null && (dto.sousLignes() == dto.lignes() || dto.sousLignes() == dto.colonnes())) {
            throw new RegleGestionException("Choisissez des critères différents.");
        }
        if (dto.unite() != null) {
            unites(dto.unite());
        }
        ModeleEtat m = id == null ? new ModeleEtat() : modele(id);
        String avant = id == null ? null : decrire(m);
        m.setTitre(dto.titre().trim());
        m.setEntete(AdmissionService.vide(dto.entete()));
        m.setLignes(dto.lignes());
        m.setSousLignes(dto.sousLignes());
        m.setColonnes(dto.colonnes());
        m.setUniteId(dto.unite());
        modeleRepository.saveAndFlush(m);
        contexte.tracer(id == null ? "CREATION_ETAT_STATISTIQUE" : "MODIFICATION_ETAT_STATISTIQUE", "ModeleEtat", m.getId(), avant, decrire(m));
        return toDto(m);
    }

    public void supprimer(UUID id) {
        ModeleEtat m = modele(id);
        modeleRepository.delete(m);
        contexte.tracer("SUPPRESSION_ETAT_STATISTIQUE", "ModeleEtat", id, decrire(m), null);
    }

    @Transactional(readOnly = true)
    public StatistiqueDto etat(UUID id, UUID anneeId) {
        ModeleEtat m = modele(id);
        Annees annees = annees(anneeId);
        Set<UUID> unites = m.getUniteId() == null ? null : unites(m.getUniteId());
        List<Inscrit> inscrits = classement.inscrits(anneeId).stream().filter(i -> unites == null || unites.contains(i.formation().uniteId())).toList();
        List<String> valeurs = inscrits.stream().map(i -> i.valeur(m.getColonnes())).distinct().sorted(ClassementEtudiants.ordre(m.getColonnes())).toList();
        boolean deux = m.getSousLignes() != null;
        List<ColonneDto> colonnes = new ArrayList<>(List.of(Tableaux.texte(m.getLignes().getLibelle())));
        if (deux) {
            colonnes.add(Tableaux.texte(m.getSousLignes().getLibelle()));
        }
        valeurs.forEach(v -> colonnes.add(Tableaux.nombre(v)));
        colonnes.add(Tableaux.nombre("Total"));
        List<LigneDto> lignes = new ArrayList<>();
        ranger(inscrits, m.getLignes()).forEach(x -> {
            if (deux) {
                ranger(x.getValue(), m.getSousLignes()).forEach(y -> lignes.add(new LigneDto(compter(List.of(x.getKey(), y.getKey()), y.getValue(), m.getColonnes(), valeurs), null)));
            } else {
                lignes.add(new LigneDto(compter(List.of(x.getKey()), x.getValue(), m.getColonnes(), valeurs), null));
            }
        });
        String unite = m.getUniteId() == null ? null : structureService.unites().stream().filter(u -> u.id().equals(m.getUniteId())).map(UniteDto::intitule).findFirst().orElse(null);
        TableauDto tableau = new TableauDto(unite == null ? "Étudiants inscrits" : "Étudiants inscrits, " + unite, "Inscriptions validées. L'âge est celui du 31 décembre.", colonnes, lignes,
                compter(deux ? Arrays.asList("Total", null) : List.of("Total"), inscrits, m.getColonnes(), valeurs), null, false);
        return new StatistiqueDto(m.getTitre(), m.getEntete(), annees.annee().libelle(), null, List.of(), List.of(tableau));
    }

    @Transactional(readOnly = true)
    public PlanningService.Document exporterEtat(UUID id, UUID anneeId, boolean classeur) {
        return DocumentStatistique.produire(planningService.etablissement(), etat(id, anneeId), "etat-statistique", classeur);
    }

    private static List<Map.Entry<String, List<Inscrit>>> ranger(List<Inscrit> inscrits, AxeEtat axe) {
        return inscrits.stream().collect(Collectors.groupingBy(i -> i.valeur(axe))).entrySet().stream().sorted(Map.Entry.comparingByKey(ClassementEtudiants.ordre(axe))).toList();
    }

    private static List<Object> compter(Collection<String> titres, List<Inscrit> inscrits, AxeEtat colonnes, List<String> valeurs) {
        List<Object> rang = new ArrayList<>(titres);
        valeurs.forEach(v -> rang.add(inscrits.stream().filter(i -> i.valeur(colonnes).equals(v)).count()));
        rang.add(inscrits.size());
        return rang;
    }

    /** L'unité et ses départements. */
    private Set<UUID> unites(UUID id) {
        List<UniteDto> toutes = structureService.unites();
        if (toutes.stream().noneMatch(u -> u.id().equals(id))) {
            throw new ResourceNotFoundException("Unité", id);
        }
        return toutes.stream().filter(u -> u.id().equals(id) || id.equals(u.parentId())).map(UniteDto::id).collect(Collectors.toSet());
    }

    private ModeleEtat modele(UUID id) {
        ModeleEtat m = modeleRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("État statistique", id));
        securityService.verifierMemeEtablissement(m.getEtablissementId());
        return m;
    }

    private static ModeleEtatDto toDto(ModeleEtat m) {
        return new ModeleEtatDto(m.getId(), m.getTitre(), m.getEntete(), m.getLignes(), m.getSousLignes(), m.getColonnes(), m.getUniteId());
    }

    private static String decrire(ModeleEtat m) {
        return m.getTitre() + " : " + m.getLignes() + (m.getSousLignes() == null ? "" : " puis " + m.getSousLignes()) + " par " + m.getColonnes();
    }
}
