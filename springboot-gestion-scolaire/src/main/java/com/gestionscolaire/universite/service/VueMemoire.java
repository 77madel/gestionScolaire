package com.gestionscolaire.universite.service;

import com.gestionscolaire.universite.model.Droit;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Salle;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.SalleRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.Ec;
import com.gestionscolaire.universite.model.FonctionJury;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.Memoire;
import com.gestionscolaire.universite.model.MembreSoutenance;
import com.gestionscolaire.universite.model.ReglageStage;
import com.gestionscolaire.universite.model.Soutenance;
import com.gestionscolaire.universite.model.StatutMemoire;
import com.gestionscolaire.universite.model.Ue;
import com.gestionscolaire.universite.model.VersionMemoire;
import com.gestionscolaire.universite.repository.EcRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.MembreSoutenanceRepository;
import com.gestionscolaire.universite.repository.MemoireRepository;
import com.gestionscolaire.universite.repository.RendezVousMemoireRepository;
import com.gestionscolaire.universite.repository.SoutenanceRepository;
import com.gestionscolaire.universite.repository.UeRepository;
import com.gestionscolaire.universite.repository.VersionMemoireRepository;
import com.gestionscolaire.universite.web.DiplomeDtos.MentionDto;
import com.gestionscolaire.universite.web.DiplomeDtos.SemestreDiplomeDto;
import com.gestionscolaire.universite.web.StageDtos.AvisMemoireDto;
import com.gestionscolaire.universite.web.StageDtos.ConditionDto;
import com.gestionscolaire.universite.web.StageDtos.DroitsMemoireDto;
import com.gestionscolaire.universite.web.StageDtos.MembreDto;
import com.gestionscolaire.universite.web.StageDtos.MemoireDetailDto;
import com.gestionscolaire.universite.web.StageDtos.MemoireDto;
import com.gestionscolaire.universite.web.StageDtos.RendezVousDto;
import com.gestionscolaire.universite.web.StageDtos.SoutenanceDto;
import com.gestionscolaire.universite.web.StageDtos.ThemeProcheDto;
import com.gestionscolaire.universite.web.StageDtos.VersionDto;
import com.gestionscolaire.universite.web.UniversiteDto.FormationDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Lit les mémoires pour les écrans, et dit ce que la personne connectée peut y faire. */
@Component
@RequiredArgsConstructor
class VueMemoire {

    private final MemoireRepository memoireRepository;
    private final RendezVousMemoireRepository rendezVousRepository;
    private final VersionMemoireRepository versionRepository;
    private final SoutenanceRepository soutenanceRepository;
    private final MembreSoutenanceRepository membreRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final EcRepository ecRepository;
    private final UeRepository ueRepository;
    private final EnseignantRepository enseignantRepository;
    private final SalleRepository salleRepository;
    private final ReglageStageService reglageService;
    private final ReferentielNotes referentielNotes;
    private final StructureService structureService;
    private final AnneeUniversitaireService anneeService;
    private final ModelesDiplome modeles;
    private final DossierDiplome dossierDiplome;
    private final CompteEtudiant compteEtudiant;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    // --- Accès ---

    /** Un enseignant n'atteint que les mémoires qu'il dirige, ou dont il est juré. */
    Memoire accessible(UUID id, boolean verrouiller) {
        Memoire m = (verrouiller ? memoireRepository.verrouiller(id) : memoireRepository.findById(id)).orElseThrow(() -> new ResourceNotFoundException("Mémoire", id));
        securityService.verifierMemeEtablissement(m.getEtablissementId());
        if (referentielNotes.estEnseignant()) {
            UUID enseignantId = enseignantId();
            if (enseignantId == null || !enseignantId.equals(m.getDirecteurId()) && membreRepository.findByMemoireIdInOrderByPosition(List.of(id)).stream()
                    .noneMatch(x -> enseignantId.equals(x.getEnseignantId()))) {
                throw new ResourceNotFoundException("Mémoire", id);
            }
        }
        return m;
    }

    /** Ceux que l'enseignant connecté dirige ou juge, du plus récent au plus ancien. */
    List<Memoire> deLEnseignant() {
        UUID enseignantId = enseignantId();
        if (enseignantId == null) {
            return List.of();
        }
        List<UUID> juges = membreRepository.findByEnseignantId(enseignantId).stream().map(MembreSoutenance::getMemoireId).toList();
        return Stream.concat(memoireRepository.findByDirecteurId(enseignantId).stream(), memoireRepository.findAllById(juges).stream())
                .collect(Collectors.toMap(Memoire::getId, Function.identity(), (a, b) -> a)).values().stream().sorted(Comparator.comparing(Memoire::getProposeLe).reversed()).toList();
    }

    private UUID enseignantId() {
        UUID utilisateurId = contexte.utilisateurId();
        return utilisateurId == null ? null : enseignantRepository.findByUtilisateurId(utilisateurId).map(Enseignant::getId).orElse(null);
    }

    DroitsMemoireDto droits(Memoire m) {
        Utilisateur utilisateur = contexte.utilisateur();
        Role role = utilisateur == null ? null : utilisateur.getRole();
        boolean responsable = contexte.peut(Droit.MEMOIRES_DECIDER);
        boolean service = contexte.peut(Droit.SOUTENANCES_PLANIFIER);
        StatutMemoire statut = m.getStatut();
        Soutenance s = soutenanceRepository.findById(m.getId()).orElse(null);
        UUID enseignantId = role == Role.ENSEIGNANT ? enseignantId() : null;
        boolean directeur = enseignantId != null && enseignantId.equals(m.getDirecteurId());
        boolean president = enseignantId != null && membreRepository.findByMemoireIdInOrderByPosition(List.of(m.getId())).stream()
                .anyMatch(x -> x.getFonction() == FonctionJury.PRESIDENT && enseignantId.equals(x.getEnseignantId()));
        boolean encadre = statut == StatutMemoire.VALIDE || statut == StatutMemoire.AUTORISE;
        return new DroitsMemoireDto(responsable && (statut == StatutMemoire.PROPOSE || statut == StatutMemoire.VALIDE), (responsable || directeur) && encadre,
                responsable && encadre, role == Role.ADMINISTRATEUR && encadre, service && statut == StatutMemoire.AUTORISE,
                (responsable || president) && s != null && (statut == StatutMemoire.AUTORISE || statut == StatutMemoire.SOUTENU && m.getTransmisLe() == null),
                service && statut == StatutMemoire.SOUTENU && m.getTransmisLe() == null);
    }

    // --- Conditions de la soutenance (EF-STG-06) ---

    List<ConditionDto> conditions(Memoire m) {
        ReglageStage r = reglageService.reglage();
        List<ConditionDto> conditions = new ArrayList<>();
        int derniere = versionRepository.findByMemoireIdOrderByNumeroDesc(m.getId()).stream().mapToInt(VersionMemoire::getNumero).findFirst().orElse(0);
        conditions.add(new ConditionDto("Manuscrit déposé", derniere > 0, derniere > 0 ? "Version " + derniere + "." : "L'étudiant n'a encore rien déposé."));
        if (r.isAvisExige()) {
            boolean aJour = m.getAvisVersion() != null && m.getAvisVersion() == derniere;
            conditions.add(new ConditionDto("Avis favorable du directeur", aJour && Boolean.TRUE.equals(m.getAvisFavorable()),
                    m.getAvisVersion() == null ? "Avis attendu." : !aJour ? "L'avis porte sur la version " + m.getAvisVersion() + ", pas sur la dernière."
                            : "Avis " + (m.getAvisFavorable() ? "favorable" : "défavorable") + " sur la version " + derniere + "."));
        }
        InscriptionUniversitaire i = inscriptionRepository.findById(m.getInscriptionId()).orElseThrow();
        if (r.isCreditsExiges()) {
            Ue ue = ueRepository.findById(ecRepository.findById(m.getEcId()).orElseThrow().getUeId()).orElseThrow();
            List<SemestreDiplomeDto> semestres = dossierDiplome.semestres(i, ue.getSemestre() - 1);
            int manquants = semestres.stream().mapToInt(s -> Math.max(0, s.requis() - s.credits())).sum();
            String incomplets = semestres.stream().filter(s -> s.credits() < s.requis()).map(s -> "S" + s.semestre()).collect(Collectors.joining(", "));
            conditions.add(new ConditionDto("Crédits des semestres précédents", manquants <= r.getCreditsManquants(), manquants == 0 ? "Tous acquis."
                    : manquants + " crédits manquent (" + incomplets + ")" + (r.getCreditsManquants() == 0 ? "." : ", " + r.getCreditsManquants() + " tolérés.")));
        }
        if (r.isFraisExiges()) {
            long retard = compteEtudiant.etat(i).compte().retard();
            conditions.add(new ConditionDto("Frais à jour", retard == 0, retard == 0 ? "Aucun retard de paiement." : "Retard de " + VueFinance.montant(retard) + "."));
        }
        return conditions;
    }

    /** Thèmes déjà enregistrés qui ressemblent à celui-ci, le plus proche d'abord. Un étudiant ne voit pas les noms. */
    List<ThemeProcheDto> proches(String theme, UUID eleveId, boolean interne) {
        int seuil = reglageService.reglage().getRessemblance();
        List<Memoire> autres = memoireRepository.findByEtablissementIdOrderByProposeLeDesc(TenantContext.get()).stream()
                .filter(x -> x.getStatut() != StatutMemoire.REFUSE && ThemeProche.ressemblance(theme, x.getTheme()) >= seuil).toList();
        Map<UUID, InscriptionUniversitaire> inscriptions = inscriptionRepository.findAllById(autres.stream().map(Memoire::getInscriptionId).toList()).stream()
                .collect(Collectors.toMap(InscriptionUniversitaire::getId, Function.identity()));
        Map<UUID, Eleve> eleves = referentielNotes.eleves(inscriptions.values());
        return autres.stream().filter(x -> !inscriptions.get(x.getInscriptionId()).getEleveId().equals(eleveId)).map(x -> {
            InscriptionUniversitaire i = inscriptions.get(x.getInscriptionId());
            return new ThemeProcheDto(x.getTheme(), anneeService.annee(i.getAnneeId()).getLibelle(), interne ? nom(eleves.get(i.getEleveId())) : null, ThemeProche.ressemblance(theme, x.getTheme()));
        }).sorted(Comparator.comparing(ThemeProcheDto::ressemblance).reversed()).limit(5).toList();
    }

    // --- Présentation ---

    MemoireDetailDto detail(Memoire m, boolean interne) {
        boolean propose = m.getStatut() == StatutMemoire.PROPOSE;
        UUID eleveId = inscriptionRepository.findById(m.getInscriptionId()).orElseThrow().getEleveId();
        return new MemoireDetailDto(presenter(List.of(m)).get(0), propose ? proches(m.getTheme(), eleveId, interne) : List.of(),
                rendezVousRepository.findByMemoireIdOrderByJourDesc(m.getId()).stream().map(x -> new RendezVousDto(x.getId(), x.getJour(), x.getCompteRendu(), x.getProchain(),
                        contexte.nomComplet(x.getNoteParId()))).toList(),
                versionRepository.findByMemoireIdOrderByNumeroDesc(m.getId()).stream().map(v -> new VersionDto(v.getId(), v.getNumero(), v.getNomFichier(), v.getCommentaire(),
                        v.getDeposeeLe(), v.isFinale())).toList(),
                m.getStatut() == StatutMemoire.VALIDE ? conditions(m) : List.of(), interne ? droits(m) : new DroitsMemoireDto(false, false, false, false, false, false, false));
    }

    List<MemoireDto> presenter(Collection<Memoire> memoires) {
        if (memoires.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = memoires.stream().map(Memoire::getId).toList();
        Map<UUID, InscriptionUniversitaire> inscriptions = inscriptionRepository.findAllById(memoires.stream().map(Memoire::getInscriptionId).toList()).stream()
                .collect(Collectors.toMap(InscriptionUniversitaire::getId, Function.identity()));
        Map<UUID, Eleve> eleves = referentielNotes.eleves(inscriptions.values());
        Map<UUID, String> annees = inscriptions.values().stream().map(InscriptionUniversitaire::getAnneeId).distinct()
                .collect(Collectors.toMap(Function.identity(), id -> anneeService.annee(id).getLibelle()));
        Map<UUID, String> formations = structureService.formations().stream().collect(Collectors.toMap(FormationDto::id, FormationDto::intitule));
        Map<UUID, String> ecs = ecRepository.findAllById(memoires.stream().map(Memoire::getEcId).filter(Objects::nonNull).distinct().toList()).stream()
                .collect(Collectors.toMap(Ec::getId, Ec::getIntitule));
        Map<UUID, Soutenance> soutenances = soutenanceRepository.findAllById(ids).stream().collect(Collectors.toMap(Soutenance::getMemoireId, Function.identity()));
        Map<UUID, List<MembreSoutenance>> jurys = membreRepository.findByMemoireIdInOrderByPosition(ids).stream().collect(Collectors.groupingBy(MembreSoutenance::getMemoireId));
        Map<UUID, String> salles = salleRepository.findAllById(soutenances.values().stream().map(Soutenance::getSalleId).distinct().toList()).stream()
                .collect(Collectors.toMap(Salle::getId, Salle::getNom));
        Map<UUID, String> enseignants = enseignantRepository.findAllById(Stream.concat(memoires.stream().flatMap(m -> Stream.of(m.getDirecteurId(), m.getDirecteurSouhaiteId())
                        .filter(Objects::nonNull)), jurys.values().stream().flatMap(List::stream).map(MembreSoutenance::getEnseignantId).filter(Objects::nonNull)).distinct().toList()).stream()
                .collect(Collectors.toMap(Enseignant::getId, ReferentielPlanning::nom));
        List<MentionDto> mentions = modeles.reglage().mentions();
        return memoires.stream().map(m -> {
            InscriptionUniversitaire i = inscriptions.get(m.getInscriptionId());
            Eleve e = eleves.get(i.getEleveId());
            Soutenance s = soutenances.get(m.getId());
            SoutenanceDto soutenance = s == null ? null : new SoutenanceDto(s.getSalleId(), salles.get(s.getSalleId()), s.getDebut(), s.getFin(),
                    jurys.getOrDefault(m.getId(), List.of()).stream().map(x -> new MembreDto(x.getFonction(), x.getEnseignantId(),
                            x.getEnseignantId() == null ? x.getNom() : enseignants.get(x.getEnseignantId()))).toList(),
                    s.getNote(), ModelesDiplome.mention(s.getNote(), mentions), s.getObservations(), s.getNumero(), s.getNoteLe());
            return new MemoireDto(m.getId(), e.getMatricule(), nom(e), i.getAnneeId(), annees.get(i.getAnneeId()), formations.get(i.getFormationId()) + ", année " + i.getNiveau(),
                    m.getGenre(), m.getTheme(), m.getResume(), m.getDirecteurSouhaiteId(), enseignants.get(m.getDirecteurSouhaiteId()), m.getStatut(), m.getProposeLe(), m.getDecisionMotif(),
                    m.getEcId(), ecs.get(m.getEcId()), m.getDirecteurId(), enseignants.get(m.getDirecteurId()),
                    m.getAvisFavorable() == null ? null : new AvisMemoireDto(m.getAvisFavorable(), m.getAvisCommentaire(), m.getAvisVersion(), m.getAvisLe()), m.getAutoriseLe(),
                    m.getDerogation(), soutenance, m.getDiffusion(), m.getAccordLe(), m.getTransmisLe());
        }).toList();
    }

    static String nom(Eleve e) {
        return e.getPrenom() + " " + e.getNom();
    }
}
