package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.UtilisateurService;
import com.gestionscolaire.universite.model.ArchiveDossier;
import com.gestionscolaire.universite.model.Candidature;
import com.gestionscolaire.universite.model.Fusion;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.StatutFusion;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.repository.ArchiveDossierRepository;
import com.gestionscolaire.universite.repository.CandidatureRepository;
import com.gestionscolaire.universite.repository.FusionRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.service.ReunionDossiers.Deplacements;
import com.gestionscolaire.universite.service.ReunionDossiers.SortCompte;
import com.gestionscolaire.universite.web.DossierDtos.DossierCompareDto;
import com.gestionscolaire.universite.web.DossierDtos.DoublonsDto;
import com.gestionscolaire.universite.web.DossierDtos.FusionDto;
import com.gestionscolaire.universite.web.DossierDtos.FusionSaisieDto;
import com.gestionscolaire.universite.web.DossierDtos.RessemblanceDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Dossiers en double : repérés, signalés par un agent, réunis par un responsable, et séparés à nouveau s'il le faut (EF-DOS-09). */
@Service
@RequiredArgsConstructor
@Transactional
public class DoublonService {

    private static final int RESSEMBLANCES_MAX = 100;

    private final FusionRepository fusionRepository;
    private final EleveRepository eleveRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final CandidatureRepository candidatureRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final ArchiveDossierRepository archiveRepository;
    private final UtilisateurService utilisateurService;
    private final StructureService structureService;
    private final AnneeUniversitaireService anneeService;
    private final SituationService situationService;
    private final CompteEtudiant compteEtudiant;
    private final Contacts contacts;
    private final ReunionDossiers reunion;
    private final SecurityService securityService;
    private final DossierEtudiant dossiers;
    private final ContexteUniversite contexte;

    // --- Repérage ---

    private record Paire(UUID a, UUID b) {

        static Paire de(UUID x, UUID y) {
            return x.compareTo(y) < 0 ? new Paire(x, y) : new Paire(y, x);
        }
    }

    @Transactional(readOnly = true)
    public DoublonsDto lister() {
        List<Fusion> fusions = fusionRepository.findByEtablissementIdOrderByProposeeLeDesc(TenantContext.get());
        Set<UUID> archives = archiveRepository.findByEtablissementIdOrderByArchiveLeDesc(TenantContext.get()).stream().map(ArchiveDossier::getEleveId).collect(Collectors.toSet());
        Map<UUID, Eleve> eleves = eleveRepository.findByEtablissementId(TenantContext.get()).stream().filter(e -> !archives.contains(e.getId())).collect(Collectors.toMap(Eleve::getId, Function.identity()));
        // Une paire déjà jugée, dans un sens ou dans l'autre, ne revient pas ; après une séparation, elle se signale encore.
        Set<Paire> jugees = fusions.stream().filter(f -> f.getStatut() != StatutFusion.ANNULEE).map(f -> Paire.de(f.getGardeId(), f.getDoubleId())).collect(Collectors.toSet());
        Map<Paire, List<String>> trouvees = new LinkedHashMap<>();
        reperer(eleves.values()).forEach((paire, raisons) -> {
            if (!jugees.contains(paire) && trouvees.size() < RESSEMBLANCES_MAX) {
                trouvees.put(paire, raisons);
            }
        });
        Set<UUID> montres = new HashSet<>();
        trouvees.keySet().forEach(p -> montres.addAll(List.of(p.a(), p.b())));
        fusions.forEach(f -> montres.addAll(List.of(f.getGardeId(), f.getDoubleId())));
        Map<UUID, DossierCompareDto> fiches = comparer(montres.stream().map(eleves::get).filter(Objects::nonNull).toList());
        return new DoublonsDto(trouvees.entrySet().stream().map(t -> new RessemblanceDto(fiches.get(t.getKey().a()), fiches.get(t.getKey().b()), t.getValue()))
                .sorted(Comparator.comparing(r -> r.premier().nom())).toList(), fusions.stream().map(f -> presenter(f, fiches)).toList());
    }

    /** Même nom et même naissance, même diplôme, ou même téléphone et même prénom : des frères partagent souvent un téléphone. */
    private Map<Paire, List<String>> reperer(Collection<Eleve> eleves) {
        Map<UUID, Contacts.Personne> personnes = contacts.etudiants(eleves).stream().collect(Collectors.toMap(Contacts.Personne::eleveId, Function.identity()));
        Map<UUID, Candidature> candidatures = candidatureRepository.findByEleveIdInOrderByNumeroAsc(personnes.keySet()).stream()
                .filter(c -> !DossierEtudiant.cle(c.getDiplomeNumero()).isEmpty()).collect(Collectors.toMap(Candidature::getEleveId, Function.identity(), (ancienne, recente) -> recente));
        Map<Paire, List<String>> paires = new LinkedHashMap<>();
        rapprocher(paires, eleves, "Même nom et même date de naissance", e -> motsDuNom(e) + e.getDateNaissance());
        rapprocher(paires, eleves, "Même numéro de diplôme", e -> candidatures.containsKey(e.getId())
                ? DossierEtudiant.cle(candidatures.get(e.getId()).getDiplome()) + "/" + DossierEtudiant.cle(candidatures.get(e.getId()).getDiplomeNumero()) + "/" + candidatures.get(e.getId()).getDiplomeAnnee() : null);
        rapprocher(paires, eleves, "Même téléphone et même prénom", e -> personnes.get(e.getId()).telephone() == null ? null : personnes.get(e.getId()).telephone() + DossierEtudiant.cle(e.getPrenom()));
        return paires;
    }

    /** « Traoré Awa » et « Awa TRAORE » se valent. */
    private static String motsDuNom(Eleve e) {
        return Stream.of((e.getNom() + " " + e.getPrenom()).split("[\\s-]+")).map(DossierEtudiant::cle).sorted().collect(Collectors.joining(" "));
    }

    private static void rapprocher(Map<Paire, List<String>> paires, Collection<Eleve> eleves, String raison, Function<Eleve, String> cle) {
        Map<String, List<Eleve>> groupes = new HashMap<>();
        eleves.forEach(e -> {
            String valeur = cle.apply(e);
            if (valeur != null) {
                groupes.computeIfAbsent(valeur, x -> new ArrayList<>()).add(e);
            }
        });
        for (List<Eleve> groupe : groupes.values()) {
            for (int i = 1; i < groupe.size(); i++) {
                paires.computeIfAbsent(Paire.de(groupe.get(i - 1).getId(), groupe.get(i).getId()), p -> new ArrayList<>()).add(raison);
            }
        }
    }

    private Map<UUID, DossierCompareDto> comparer(List<Eleve> eleves) {
        if (eleves.isEmpty()) {
            return Map.of();
        }
        List<InscriptionUniversitaire> inscriptions = inscriptionRepository.findByEleveIdIn(eleves.stream().map(Eleve::getId).toList());
        Map<UUID, CompteEtudiant.Etat> etats = compteEtudiant.etats(inscriptions);
        Map<UUID, List<InscriptionUniversitaire>> parEleve = inscriptions.stream().collect(Collectors.groupingBy(InscriptionUniversitaire::getEleveId));
        Map<UUID, String> formations = structureService.formations().stream().collect(Collectors.toMap(f -> f.id(), f -> f.intitule()));
        Map<UUID, Contacts.Personne> personnes = contacts.etudiants(eleves).stream().collect(Collectors.toMap(Contacts.Personne::eleveId, Function.identity()));
        return eleves.stream().collect(Collectors.toMap(Eleve::getId, e -> {
            List<InscriptionUniversitaire> siennes = parEleve.getOrDefault(e.getId(), List.of());
            return new DossierCompareDto(e.getId(), e.getMatricule(), e.getNom(), e.getPrenom(), e.getDateNaissance(), personnes.get(e.getId()).telephone(),
                    siennes.stream().sorted(Comparator.comparing(InscriptionUniversitaire::getDateInscription).reversed())
                            .map(i -> formations.get(i.getFormationId()) + ", année " + i.getNiveau() + ", " + anneeService.annee(i.getAnneeId()).getLibelle() + (i.getStatut() == StatutInscription.ANNULEE ? " (annulée)" : "")).toList(),
                    siennes.stream().mapToLong(i -> etats.get(i.getId()).compte().verse()).sum(), e.getUtilisateur() != null);
        }, (a, b) -> a));
    }

    // --- Décision ---

    public FusionDto proposer(FusionSaisieDto dto) {
        contexte.verrouiller("fusions");
        Eleve garde = dossiers.parMatricule(dto.gardeMatricule());
        Eleve doublon = dossiers.parMatricule(dto.doubleMatricule());
        if (garde.getId().equals(doublon.getId())) {
            throw new RegleGestionException("Choisissez deux dossiers différents.");
        }
        if (fusionRepository.findByEtablissementIdOrderByProposeeLeDesc(TenantContext.get()).stream().filter(f -> f.getStatut() == StatutFusion.PROPOSEE)
                .anyMatch(f -> Stream.of(f.getGardeId(), f.getDoubleId()).anyMatch(id -> id.equals(garde.getId()) || id.equals(doublon.getId())))) {
            throw new RegleGestionException("L'un de ces dossiers attend déjà une décision.");
        }
        exigerReunissables(garde, doublon);
        Fusion f = fusionRepository.saveAndFlush(Fusion.builder().gardeId(garde.getId()).doubleId(doublon.getId()).gardeMatricule(garde.getMatricule()).doubleMatricule(doublon.getMatricule())
                .doubleNom(DossierEtudiant.nom(doublon)).statut(StatutFusion.PROPOSEE).motif(dto.motif().trim()).proposeeLe(LocalDateTime.now()).proposeeParId(contexte.utilisateurId()).build());
        contexte.tracer("DOUBLON_SIGNALE", "Fusion", f.getId(), null, decrire(f));
        return presenter(f, comparer(List.of(garde, doublon)));
    }

    /** Une sortie ou une suspension en cours se règle avant : la fusion ne choisit pas laquelle des deux situations est vraie. */
    private void exigerReunissables(Eleve garde, Eleve doublon) {
        situationService.exigerPresent(garde);
        situationService.exigerPresent(doublon);
        reunion.exigerCompatibles(garde.getId(), doublon.getId());
    }

    /** Ce sont deux personnes : elles ne seront plus signalées. */
    public FusionDto refuser(UUID id, String motif) {
        Fusion f = attendue(id);
        decider(f, StatutFusion.REFUSEE, motif);
        contexte.tracer("DOUBLON_REFUSE", "Fusion", id, null, decrire(f) + " ; " + f.getDecisionMotif());
        return presenter(f, Map.of());
    }

    public FusionDto valider(UUID id) {
        contexte.verrouiller("fusions");
        Fusion f = attendue(id);
        Eleve garde = dossiers.lire(f.getGardeId());
        Eleve doublon = dossiers.lire(f.getDoubleId());
        exigerReunissables(garde, doublon);
        SortCompte sort = reunirComptes(garde, doublon);
        eleveRepository.flush();
        Map<String, List<UUID>> lignes = reunion.deplacer(garde.getId(), doublon.getId());
        eleveRepository.deleteById(doublon.getId());
        Fusion faite = attendue(id);
        faite.setDeplacements(reunion.ecrire(new Deplacements(lignes, sort)));
        decider(faite, StatutFusion.FAITE, null);
        contexte.tracer("FUSION_DOSSIERS", "Fusion", id, null, decrire(faite) + " ; " + lignes.values().stream().mapToInt(List::size).sum() + " éléments déplacés");
        return presenter(faite, Map.of());
    }

    /** L'étudiant garde un seul compte : celui du dossier gardé, ou celui du double si l'autre n'en a pas. */
    private SortCompte reunirComptes(Eleve garde, Eleve doublon) {
        Utilisateur compte = doublon.getUtilisateur();
        if (compte == null) {
            return SortCompte.AUCUN;
        }
        if (garde.getUtilisateur() == null) {
            doublon.setUtilisateur(null);
            eleveRepository.saveAndFlush(doublon);
            garde.setUtilisateur(compte);
            eleveRepository.save(garde);
            return SortCompte.DONNE;
        }
        if (!Boolean.TRUE.equals(compte.getStatutActif())) {
            return SortCompte.AUCUN;
        }
        utilisateurService.desactiverCompte(compte.getId());
        return SortCompte.FERME;
    }

    /** Remet chaque élément déplacé sur son dossier d'origine. */
    public FusionDto separer(UUID id, String motif) {
        contexte.verrouiller("fusions");
        Fusion f = fusion(id);
        if (f.getStatut() != StatutFusion.FAITE) {
            throw new RegleGestionException("Ces deux dossiers ne sont pas réunis.");
        }
        Eleve garde = eleveRepository.findById(f.getGardeId()).orElseThrow(() -> new RegleGestionException("Le dossier " + f.getGardeMatricule() + " a lui-même été réuni à un autre : annulez d'abord cette fusion."));
        situationService.exigerNonArchive(garde);
        Deplacements d = reunion.lire(f.getDeplacements());
        eleveRepository.restaurer(f.getDoubleId(), TenantContext.get());
        reunion.remettre(d.lignes(), f.getGardeId(), f.getDoubleId());
        Eleve doublon = dossiers.lire(f.getDoubleId());
        if (d.compte() == SortCompte.FERME) {
            utilisateurService.activerCompte(doublon.getUtilisateur().getId());
        } else if (d.compte() == SortCompte.DONNE) {
            Eleve g = dossiers.lire(f.getGardeId());
            Utilisateur compte = g.getUtilisateur();
            g.setUtilisateur(null);
            eleveRepository.saveAndFlush(g);
            doublon.setUtilisateur(compte);
            eleveRepository.save(doublon);
        }
        Fusion annulee = fusion(id);
        decider(annulee, StatutFusion.ANNULEE, motif);
        contexte.tracer("FUSION_ANNULEE", "Fusion", id, decrire(annulee), annulee.getDecisionMotif());
        return presenter(annulee, Map.of());
    }

    private void decider(Fusion f, StatutFusion statut, String motif) {
        f.setStatut(statut);
        f.setDecideeLe(LocalDateTime.now());
        f.setDecideeParId(contexte.utilisateurId());
        f.setDecisionMotif(AdmissionService.vide(motif));
        fusionRepository.saveAndFlush(f);
    }

    private Fusion attendue(UUID id) {
        Fusion f = fusion(id);
        if (f.getStatut() != StatutFusion.PROPOSEE) {
            throw new RegleGestionException("Une décision est déjà prise pour ces deux dossiers.");
        }
        return f;
    }

    private Fusion fusion(UUID id) {
        Fusion f = fusionRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Fusion", id));
        securityService.verifierMemeEtablissement(f.getEtablissementId());
        return f;
    }

    private FusionDto presenter(Fusion f, Map<UUID, DossierCompareDto> fiches) {
        return new FusionDto(f.getId(), f.getStatut(), f.getGardeMatricule(), f.getDoubleMatricule(), f.getDoubleNom(), fiches.get(f.getGardeId()), fiches.get(f.getDoubleId()), f.getMotif(), f.getProposeeLe(),
                contexte.nomComplet(f.getProposeeParId()), f.getDecideeLe(), contexte.nomComplet(f.getDecideeParId()), f.getDecisionMotif());
    }

    private static String decrire(Fusion f) {
        return "Gardé " + f.getGardeMatricule() + ", double " + f.getDoubleMatricule();
    }
}
