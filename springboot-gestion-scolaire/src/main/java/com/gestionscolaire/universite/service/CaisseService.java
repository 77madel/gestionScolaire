package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.Caisse;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.ModeVersement;
import com.gestionscolaire.universite.model.Versement;
import com.gestionscolaire.universite.repository.CaisseRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.VersementRepository;
import com.gestionscolaire.universite.web.FinanceDtos.CaisseDetailDto;
import com.gestionscolaire.universite.web.FinanceDtos.CaisseDto;
import com.gestionscolaire.universite.web.FinanceDtos.FermetureCaisseDto;
import com.gestionscolaire.universite.web.FinanceDtos.LigneCaisseDto;
import com.gestionscolaire.universite.web.FinanceDtos.MaCaisseDto;
import com.gestionscolaire.universite.web.FinanceDtos.TotalModeDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Une caisse par caissier et par jour, comptée à la fermeture (EF-FIN-09, RG-FIN-07). */
@Service
@RequiredArgsConstructor
@Transactional
public class CaisseService {

    private static final int PERIODE_MAX_JOURS = 366;
    private static final String VERROU = "caisses";

    private final CaisseRepository caisseRepository;
    private final VersementRepository versementRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final VueFinance vue;
    private final ReglageFinanceService reglageService;
    private final PlanningService planningService;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    @Transactional(readOnly = true)
    public MaCaisseDto mienne() {
        UUID moi = contexte.utilisateurId();
        CaisseDetailDto ouverte = caisseRepository.findFirstByCaissierIdAndFermeeLeIsNullOrderByJour(moi).map(this::presenterDetail).orElse(null);
        return new MaCaisseDto(reglageService.reglage().isCaisseExigee(), ouverte == null && caisseRepository.existsByCaissierIdAndJour(moi, LocalDate.now()), ouverte);
    }

    public MaCaisseDto ouvrir(long fond) {
        UUID moi = contexte.utilisateurId();
        contexte.verrouiller(VERROU);
        caisseRepository.findFirstByCaissierIdAndFermeeLeIsNullOrderByJour(moi).ifPresent(c -> {
            throw new RegleGestionException("Votre caisse du " + c.getJour().format(ControlePlanning.DATE) + " est encore ouverte.");
        });
        if (caisseRepository.existsByCaissierIdAndJour(moi, LocalDate.now())) {
            throw new RegleGestionException("Votre caisse d'aujourd'hui est déjà fermée : elle ne se rouvre pas.");
        }
        Caisse caisse = caisseRepository.saveAndFlush(Caisse.builder().caissierId(moi).jour(LocalDate.now()).fond(fond).ouverteLe(LocalDateTime.now()).build());
        contexte.tracer("OUVERTURE_CAISSE", "Caisse", caisse.getId(), null, "fond " + VueFinance.montant(fond));
        return mienne();
    }

    /** Le caissier ferme la sienne ; la direction peut fermer celle d'un absent. Un écart s'explique. */
    public CaisseDetailDto fermer(UUID id, FermetureCaisseDto dto) {
        contexte.verrouiller(VERROU);
        Caisse caisse = accessible(id);
        if (caisse.getFermeeLe() != null) {
            throw new RegleGestionException("Cette caisse est déjà fermée.");
        }
        long attendu = attendu(caisse, versementRepository.findByCaisseIdInOrderByDateVersement(List.of(id)));
        String explication = AdmissionService.vide(dto.explication());
        if (dto.compte() != attendu && explication == null) {
            throw new RegleGestionException("La caisse devrait contenir " + VueFinance.montant(attendu) + ", soit un écart de " + VueFinance.montant(dto.compte() - attendu)
                    + " : recomptez, ou expliquez l'écart.");
        }
        caisse.setAttendu(attendu);
        caisse.setCompte(dto.compte());
        caisse.setExplication(explication);
        caisse.setFermeeLe(LocalDateTime.now());
        caisse.setFermeeParId(contexte.utilisateurId());
        caisseRepository.saveAndFlush(caisse);
        contexte.tracer("FERMETURE_CAISSE", "Caisse", id, null, "attendu " + VueFinance.montant(attendu) + ", compté " + VueFinance.montant(dto.compte())
                + (explication == null ? "" : " ; " + explication));
        return presenterDetail(caisse);
    }

    /** La direction voit toutes les caisses, un agent les siennes. */
    @Transactional(readOnly = true)
    public List<CaisseDto> lister(LocalDate debut, LocalDate fin) {
        verifierPeriode(debut, fin);
        Utilisateur utilisateur = contexte.utilisateur();
        List<Caisse> caisses = caisseRepository.findByEtablissementIdAndJourBetweenOrderByJourDescOuverteLeDesc(TenantContext.get(), debut, fin).stream()
                .filter(c -> utilisateur.getRole() == Role.ADMINISTRATEUR || utilisateur.getId().equals(c.getCaissierId())).toList();
        Map<UUID, List<Versement>> operations = versementRepository.findByCaisseIdInOrderByDateVersement(caisses.stream().map(Caisse::getId).toList()).stream()
                .collect(Collectors.groupingBy(Versement::getCaisseId));
        Map<UUID, String> noms = new HashMap<>();
        return caisses.stream().map(c -> presenter(c, operations.getOrDefault(c.getId(), List.of()), noms)).toList();
    }

    static void verifierPeriode(LocalDate debut, LocalDate fin) {
        if (fin.isBefore(debut) || debut.plusDays(PERIODE_MAX_JOURS).isBefore(fin)) {
            throw new RegleGestionException("Choisissez une période d'un an au plus, la fin après le début.");
        }
    }

    @Transactional(readOnly = true)
    public CaisseDetailDto detail(UUID id) {
        return presenterDetail(accessible(id));
    }

    @Transactional(readOnly = true)
    public PlanningService.Document etat(UUID id) {
        return DocumentFinance.caisse(planningService.etablissement(), detail(id));
    }

    // --- Pour les versements ---

    /**
     * Caisse où entre un versement fait maintenant ; null si l'utilisateur n'en a pas d'ouverte et que le moyen de paiement ou les
     * réglages permettent de s'en passer. Aucune caisse ne se ferme avant la fin de l'enregistrement.
     */
    UUID pourVersement(ModeVersement mode) {
        contexte.verrouiller(VERROU);
        Optional<Caisse> ouverte = caisseRepository.findFirstByCaissierIdAndFermeeLeIsNullOrderByJour(contexte.utilisateurId());
        if (ouverte.isPresent() && ouverte.get().getJour().equals(LocalDate.now())) {
            return ouverte.get().getId();
        }
        if (mode == ModeVersement.ESPECES && reglageService.reglage().isCaisseExigee()) {
            throw new RegleGestionException(ouverte.isPresent() ? "Fermez d'abord votre caisse du " + ouverte.get().getJour().format(ControlePlanning.DATE) + "."
                    : "Ouvrez votre caisse avant de recevoir des espèces.");
        }
        return null;
    }

    /** Une annulation sort de la caisse du versement si elle est encore ouverte ; une caisse fermée ne change plus. */
    UUID pourAnnulation(Versement versement) {
        contexte.verrouiller(VERROU);
        return versement.getCaisseId() == null ? null
                : caisseRepository.findById(versement.getCaisseId()).filter(c -> c.getFermeeLe() == null).map(Caisse::getId).orElse(null);
    }

    // --- Outils ---

    private Caisse accessible(UUID id) {
        Caisse caisse = caisseRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Caisse", id));
        securityService.verifierMemeEtablissement(caisse.getEtablissementId());
        Utilisateur utilisateur = contexte.utilisateur();
        if (utilisateur.getRole() != Role.ADMINISTRATEUR && !utilisateur.getId().equals(caisse.getCaissierId())) {
            throw new ResourceNotFoundException("Caisse", id);
        }
        return caisse;
    }

    private static long attendu(Caisse caisse, List<Versement> operations) {
        return caisse.getFond() + operations.stream().filter(o -> o.getMode() == ModeVersement.ESPECES).mapToLong(Versement::getMontantSigne).sum();
    }

    private CaisseDto presenter(Caisse c, List<Versement> operations, Map<UUID, String> noms) {
        long attendu = c.getAttendu() == null ? attendu(c, operations) : c.getAttendu();
        return new CaisseDto(c.getId(), vue.nom(noms, c.getCaissierId()), c.getJour(), c.getFond(), c.getOuverteLe(), c.getFermeeLe(), vue.nom(noms, c.getFermeeParId()),
                attendu, c.getCompte(), c.getCompte() == null ? null : c.getCompte() - attendu, c.getExplication(), totaux(operations));
    }

    /** nombre : opérations, annulations comprises. */
    static List<TotalModeDto> totaux(Collection<Versement> operations) {
        return operations.stream().collect(Collectors.groupingBy(Versement::getMode)).entrySet().stream().sorted(Map.Entry.comparingByKey())
                .map(e -> new TotalModeDto(e.getKey(), e.getValue().size(), e.getValue().stream().mapToLong(Versement::getMontantSigne).sum())).toList();
    }

    private CaisseDetailDto presenterDetail(Caisse caisse) {
        List<Versement> operations = versementRepository.findByCaisseIdInOrderByDateVersement(List.of(caisse.getId()));
        Map<UUID, InscriptionUniversitaire> inscriptions = inscriptionRepository.findAllById(operations.stream().map(Versement::getInscriptionId).distinct().toList()).stream()
                .collect(Collectors.toMap(InscriptionUniversitaire::getId, Function.identity()));
        Map<UUID, Eleve> eleves = vue.eleves(inscriptions.values());
        return new CaisseDetailDto(presenter(caisse, operations, new HashMap<>()), operations.stream().map(o -> {
            Eleve e = eleves.get(inscriptions.get(o.getInscriptionId()).getEleveId());
            return new LigneCaisseDto(o.getNumero(), o.getDateVersement(), o.getType(), e.getNom() + " " + e.getPrenom() + " (" + e.getMatricule() + ")", o.getMode(),
                    o.getReference(), o.getMontantSigne());
        }).toList());
    }
}
