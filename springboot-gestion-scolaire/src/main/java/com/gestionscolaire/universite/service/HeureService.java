package com.gestionscolaire.universite.service;

import com.gestionscolaire.universite.model.Droit;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.universite.model.Appel;
import com.gestionscolaire.universite.model.EtapeHeure;
import com.gestionscolaire.universite.model.EtatLigne;
import com.gestionscolaire.universite.model.EtatVacation;
import com.gestionscolaire.universite.model.HeureValidee;
import com.gestionscolaire.universite.model.Seance;
import com.gestionscolaire.universite.model.StatutEtatVacation;
import com.gestionscolaire.universite.model.StatutSeance;
import com.gestionscolaire.universite.repository.AppelRepository;
import com.gestionscolaire.universite.repository.CahierTexteRepository;
import com.gestionscolaire.universite.repository.EtatLigneRepository;
import com.gestionscolaire.universite.repository.EtatVacationRepository;
import com.gestionscolaire.universite.repository.HeureValideeRepository;
import com.gestionscolaire.universite.repository.SeanceRepository;
import com.gestionscolaire.universite.web.PlanningDtos.SeanceDto;
import com.gestionscolaire.universite.web.VacationDtos.HeureDto;
import com.gestionscolaire.universite.web.VacationDtos.HeuresDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Contrôle des heures données : le responsable valide, puis une autre personne de la direction approuve (EF-ENS-05, 06). */
@Service
@RequiredArgsConstructor
@Transactional
public class HeureService {

    private static final int AFFICHEES = 300;

    private final SeanceRepository seanceRepository;
    private final HeureValideeRepository heureRepository;
    private final EtatLigneRepository ligneRepository;
    private final EtatVacationRepository etatRepository;
    private final AppelRepository appelRepository;
    private final CahierTexteRepository cahierRepository;
    private final EnseignantRepository enseignantRepository;
    private final AnneeUniversitaireService anneeService;
    private final ReferentielPlanning referentiel;
    private final PlanningService planningService;
    private final VueSeances vue;
    private final AlertePresence alerte;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    /** Séances terminées de l'année ; celles à traiter viennent dans l'ordre des dates, les autres en commençant par la dernière. */
    @Transactional(readOnly = true)
    public HeuresDto lister(UUID anneeId, EtapeHeure etape, UUID enseignantId) {
        anneeService.annee(anneeId);
        List<Seance> seances = terminees(anneeId, enseignantId);
        Suivi suivi = suivi(anneeId, seances);
        Map<EtapeHeure, Long> nombres = new EnumMap<>(EtapeHeure.class);
        seances.forEach(s -> nombres.merge(suivi.etape(s), 1L, Long::sum));
        List<Seance> choisies = new ArrayList<>(seances.stream().filter(s -> etape == null || suivi.etape(s) == etape).toList());
        if (etape == null || etape.compareTo(EtapeHeure.APPROUVEE) >= 0) {
            Collections.reverse(choisies);
        }
        return new HeuresDto(nombres, presenter(choisies.subList(0, Math.min(AFFICHEES, choisies.size())), suivi));
    }

    @Transactional(readOnly = true)
    public HeuresDto lesMiennes(UUID anneeId, EtapeHeure etape) {
        return lister(anneeId, etape, referentiel.moi().getId());
    }

    public void valider(UUID anneeId, Collection<UUID> ids) {
        anneeService.nonCloturee(anneeId);
        contexte.verrouiller(EtatVacationService.VERROU);
        LocalDateTime maintenant = LocalDateTime.now();
        for (Seance s : seances(anneeId, ids)) {
            if (!s.isOccupe() || s.getStatut() != StatutSeance.FAITE) {
                throw new RegleGestionException("La séance du " + quand(s) + " n'est pas déclarée faite.");
            }
            if (heureRepository.existsById(s.getId())) {
                throw new RegleGestionException("La séance du " + quand(s) + " est déjà validée.");
            }
            refuserLesSiennes(s.getEnseignantId());
            heureRepository.save(HeureValidee.builder().seanceId(s.getId()).anneeId(anneeId).enseignantId(s.getEnseignantId()).valideeLe(maintenant)
                    .valideeParId(contexte.utilisateurId()).build());
            contexte.tracer("VALIDATION_HEURE", "Seance", s.getId(), null, quand(s));
        }
        heureRepository.flush();
    }

    /** Quatre yeux : celui qui a validé une heure ne l'approuve pas. */
    public void approuver(UUID anneeId, Collection<UUID> ids) {
        anneeService.nonCloturee(anneeId);
        contexte.verrouiller(EtatVacationService.VERROU);
        UUID moi = contexte.utilisateurId();
        for (Seance s : seances(anneeId, ids)) {
            HeureValidee h = heureRepository.findById(s.getId())
                    .orElseThrow(() -> new RegleGestionException("La séance du " + quand(s) + " n'est pas encore validée."));
            if (h.getApprouveeLe() != null) {
                throw new RegleGestionException("La séance du " + quand(s) + " est déjà approuvée.");
            }
            if (moi.equals(h.getValideeParId())) {
                throw new RegleGestionException("Vous avez validé la séance du " + quand(s) + " : une autre personne de la direction doit l'approuver.");
            }
            refuserLesSiennes(s.getEnseignantId());
            h.setApprouveeLe(LocalDateTime.now());
            h.setApprouveeParId(moi);
            contexte.tracer("APPROBATION_HEURE", "Seance", s.getId(), null, quand(s));
        }
        heureRepository.flush();
    }

    /** L'heure redevient à déclarer. Une heure déjà validée ne se renvoie que par la direction. */
    public void renvoyer(UUID anneeId, Collection<UUID> ids, String motif) {
        anneeService.nonCloturee(anneeId);
        contexte.verrouiller(EtatVacationService.VERROU);
        String raison = motif.trim();
        List<Seance> seances = seances(anneeId, ids);
        for (Seance s : seances) {
            if (s.getStatut() != StatutSeance.FAITE) {
                throw new RegleGestionException("La séance du " + quand(s) + " n'est pas déclarée faite.");
            }
            if (ligneRepository.existsBySeanceIdAndActiveTrue(s.getId())) {
                throw new RegleGestionException("La séance du " + quand(s) + " est dans un état de vacation : annulez d'abord cet état.");
            }
            heureRepository.findById(s.getId()).ifPresent(h -> {
                contexte.exiger(Droit.HEURES_APPROUVER, "Renvoyer une heure déjà validée");
                heureRepository.delete(h);
            });
            s.setStatut(StatutSeance.PLANIFIEE);
            contexte.tracer("RENVOI_HEURE", "Seance", s.getId(), quand(s), raison);
        }
        seances.stream().collect(Collectors.groupingBy(Seance::getEnseignantId)).forEach((id, siennes) -> {
            Utilisateur compte = enseignantRepository.findById(id).map(Enseignant::getUtilisateur).orElse(null);
            if (compte != null) {
                alerte.creer(compte, TypeNotificationInterne.INFO, "Heures à revoir", (siennes.size() == 1 ? "La séance du " + quand(siennes.get(0)) + " n'a pas été validée"
                        : siennes.size() + " séances n'ont pas été validées") + ". Motif : " + raison, "/espace-enseignant/heures");
            }
        });
        heureRepository.flush();
    }

    /** État des heures d'un enseignant pour l'année. */
    @Transactional(readOnly = true)
    public PlanningService.Document document(UUID enseignantId, UUID anneeId) {
        Enseignant e = enseignantRepository.findById(enseignantId).orElseThrow(() -> new ResourceNotFoundException("Enseignant", enseignantId));
        securityService.verifierMemeEtablissement(e.getEtablissementId());
        List<Seance> seances = terminees(anneeId, enseignantId);
        return DocumentVacation.heures(planningService.etablissement(), anneeService.annee(anneeId).getLibelle(), e, presenter(seances, suivi(anneeId, seances)));
    }

    @Transactional(readOnly = true)
    public PlanningService.Document lesMiennes(UUID anneeId) {
        return document(referentiel.moi().getId(), anneeId);
    }

    private record Suivi(Map<UUID, HeureValidee> controles, Map<UUID, EtatVacation> etats) {

        EtapeHeure etape(Seance s) {
            HeureValidee h = controles.get(s.getId());
            EtatVacation etat = etats.get(s.getId());
            if (etat != null) {
                return etat.getStatut() == StatutEtatVacation.PAYE ? EtapeHeure.PAYEE : EtapeHeure.EN_PAIEMENT;
            }
            if (h != null) {
                return h.getApprouveeLe() != null ? EtapeHeure.APPROUVEE : EtapeHeure.A_APPROUVER;
            }
            return s.getStatut() == StatutSeance.FAITE ? EtapeHeure.A_VALIDER : EtapeHeure.NON_DECLAREE;
        }
    }

    private List<Seance> terminees(UUID anneeId, UUID enseignantId) {
        return contexte.perimetre().seances(seanceRepository.findByAnneeIdAndPublieeTrueAndOccupeTrueAndFinLessThanEqualOrderByDebutAsc(anneeId, LocalDateTime.now())).stream()
                .filter(s -> enseignantId == null || s.getEnseignantId().equals(enseignantId)).toList();
    }

    private Suivi suivi(UUID anneeId, List<Seance> seances) {
        Map<UUID, EtatVacation> etats = etatRepository.findByAnneeIdOrderByNumeroDesc(anneeId).stream().collect(Collectors.toMap(EtatVacation::getId, Function.identity()));
        Map<UUID, EtatVacation> parSeance = new HashMap<>();
        for (EtatLigne l : ligneRepository.findByEtatIdIn(etats.keySet())) {
            if (l.isActive()) {
                parSeance.put(l.getSeanceId(), etats.get(l.getEtatId()));
            }
        }
        return new Suivi(heureRepository.findByAnneeId(anneeId).stream().collect(Collectors.toMap(HeureValidee::getSeanceId, Function.identity())), parSeance);
    }

    private List<HeureDto> presenter(List<Seance> seances, Suivi suivi) {
        List<UUID> ids = seances.stream().map(Seance::getId).toList();
        Set<UUID> appels = appelRepository.findAllById(ids).stream().map(Appel::getSeanceId).collect(Collectors.toSet());
        Set<UUID> cahiers = cahierRepository.seancesRemplies(ids);
        Map<UUID, String> noms = new HashMap<>();
        Map<UUID, Seance> parId = seances.stream().collect(Collectors.toMap(Seance::getId, Function.identity()));
        return vue.presenter(seances).stream().map((SeanceDto s) -> {
            HeureValidee h = suivi.controles().get(s.id());
            EtatVacation etat = suivi.etats().get(s.id());
            return new HeureDto(s, suivi.etape(parId.get(s.id())), appels.contains(s.id()), cahiers.contains(s.id()), h == null ? null : h.getValideeLe(),
                    h == null ? null : nom(noms, h.getValideeParId()), h == null ? null : h.getApprouveeLe(), h == null ? null : nom(noms, h.getApprouveeParId()),
                    etat == null ? null : etat.getNumero());
        }).toList();
    }

    private String nom(Map<UUID, String> noms, UUID utilisateurId) {
        return utilisateurId == null ? null : noms.computeIfAbsent(utilisateurId, contexte::nomComplet);
    }

    private List<Seance> seances(UUID anneeId, Collection<UUID> ids) {
        Set<UUID> choisies = new HashSet<>(ids);
        List<Seance> seances = seanceRepository.findAllById(choisies);
        seances.forEach(s -> securityService.verifierMemeEtablissement(s.getEtablissementId()));
        if (seances.size() < choisies.size() || seances.stream().anyMatch(s -> !s.getAnneeId().equals(anneeId))) {
            throw new ResourceNotFoundException("Séance introuvable pour cette année.");
        }
        return seances;
    }

    private void refuserLesSiennes(UUID enseignantId) {
        UUID moi = contexte.utilisateurId();
        if (enseignantRepository.findByUtilisateurId(moi).filter(e -> e.getId().equals(enseignantId)).isPresent()) {
            throw new RegleGestionException("Vous ne pouvez pas contrôler vos propres heures.");
        }
    }

    private static String quand(Seance s) {
        return s.getDebut().format(ControlePlanning.DATE) + " à " + s.getDebut().format(ControlePlanning.HEURE);
    }
}
