package com.gestionscolaire.universite.service;

import com.gestionscolaire.service.ClasseurSimple;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.Contrat;
import com.gestionscolaire.universite.model.DossierEnseignant;
import com.gestionscolaire.universite.model.Ec;
import com.gestionscolaire.universite.model.EtatLigne;
import com.gestionscolaire.universite.model.EtatVacation;
import com.gestionscolaire.universite.model.Groupe;
import com.gestionscolaire.universite.model.HeureValidee;
import com.gestionscolaire.universite.model.ModeVersement;
import com.gestionscolaire.universite.model.RegleService;
import com.gestionscolaire.universite.model.ReglageVacation;
import com.gestionscolaire.universite.model.Seance;
import com.gestionscolaire.universite.model.StatutEtatVacation;
import com.gestionscolaire.universite.model.TauxVacation;
import com.gestionscolaire.universite.repository.ContratRepository;
import com.gestionscolaire.universite.repository.DossierEnseignantRepository;
import com.gestionscolaire.universite.repository.EcRepository;
import com.gestionscolaire.universite.repository.EtatLigneRepository;
import com.gestionscolaire.universite.repository.EtatVacationRepository;
import com.gestionscolaire.universite.repository.HeureValideeRepository;
import com.gestionscolaire.universite.repository.SeanceRepository;
import com.gestionscolaire.universite.repository.TauxVacationRepository;
import com.gestionscolaire.universite.web.VacationDtos.ApercuEtatDto;
import com.gestionscolaire.universite.web.VacationDtos.BlocageDto;
import com.gestionscolaire.universite.web.VacationDtos.EtatDetailDto;
import com.gestionscolaire.universite.web.VacationDtos.EtatSaisieDto;
import com.gestionscolaire.universite.web.VacationDtos.EtatVacationDto;
import com.gestionscolaire.universite.web.VacationDtos.LigneEtatDto;
import com.gestionscolaire.universite.web.VacationDtos.PaiementEtatDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** États de vacation : heures approuvées, au prix en vigueur le jour de la séance (EF-ENS-07). */
@Service
@RequiredArgsConstructor
@Transactional
public class EtatVacationService {

    /** Contrôle des heures, contrats et états se suivent : une heure renvoyée ne part pas en même temps au paiement. */
    static final String VERROU = "VACATION";

    private final EtatVacationRepository etatRepository;
    private final EtatLigneRepository ligneRepository;
    private final HeureValideeRepository heureRepository;
    private final SeanceRepository seanceRepository;
    private final EcRepository ecRepository;
    private final ContratRepository contratRepository;
    private final TauxVacationRepository tauxRepository;
    private final DossierEnseignantRepository dossierRepository;
    private final EnseignantRepository enseignantRepository;
    private final ReglageVacationService reglages;
    private final ServiceEnseignants service;
    private final ReferentielPlanning referentiel;
    private final AnneeUniversitaireService anneeService;
    private final PlanningService planningService;
    private final VueSeances vue;
    private final AlertePresence alerte;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    @Transactional(readOnly = true)
    public List<EtatVacationDto> lister(UUID anneeId) {
        anneeService.annee(anneeId);
        return presenter(etatRepository.findByAnneeIdOrderByNumeroDesc(anneeId));
    }

    List<EtatVacationDto> lister(UUID enseignantId, UUID anneeId) {
        return presenter(etatRepository.findByEnseignantIdAndAnneeIdOrderByNumeroDesc(enseignantId, anneeId));
    }

    @Transactional(readOnly = true)
    public EtatDetailDto detail(UUID id) {
        return detail(etat(id));
    }

    // --- Calcul ---

    /** Ce que donnerait un état pour chaque enseignant qui a des heures approuvées, pas encore payées. */
    @Transactional(readOnly = true)
    public List<ApercuEtatDto> aPayer(UUID anneeId, LocalDate jusquAu) {
        anneeService.annee(anneeId);
        Map<UUID, List<Seance>> seances = approuvees(anneeId, jusquAu).stream().collect(Collectors.groupingBy(Seance::getEnseignantId));
        return enseignantRepository.findAllById(seances.keySet()).stream()
                .sorted(Comparator.comparing(Enseignant::getNom, String.CASE_INSENSITIVE_ORDER).thenComparing(Enseignant::getPrenom))
                .map(e -> apercu(e, calculer(e.getId(), anneeId, seances.get(e.getId())))).toList();
    }

    public EtatDetailDto creer(EtatSaisieDto dto) {
        Enseignant e = enseignantRepository.findById(dto.enseignant()).orElseThrow(() -> new ResourceNotFoundException("Enseignant", dto.enseignant()));
        securityService.verifierMemeEtablissement(e.getEtablissementId());
        anneeService.annee(dto.annee());
        if (dto.jusquAu().isAfter(LocalDate.now())) {
            throw new RegleGestionException("La date de fin ne peut pas être dans le futur.");
        }
        contexte.verrouiller(VERROU);
        Calcul calcul = calculer(e.getId(), dto.annee(), approuvees(dto.annee(), dto.jusquAu()).stream().filter(s -> s.getEnseignantId().equals(e.getId())).toList());
        if (calcul.probleme() != null) {
            throw new RegleGestionException(calcul.probleme());
        }
        if (calcul.brut() == 0) {
            throw new RegleGestionException("Aucune heure à payer pour " + ReferentielPlanning.nom(e) + " jusqu'à cette date.");
        }
        EtatVacation etat = etatRepository.saveAndFlush(EtatVacation.builder().anneeId(dto.annee()).enseignantId(e.getId())
                .numero(contexte.numeroSuivant("VAC", etatRepository::dernierNumero)).jusquAu(dto.jusquAu()).brut(calcul.brut()).tauxRetenue(calcul.tauxRetenue())
                .retenue(calcul.retenue()).creeLe(LocalDateTime.now()).creeParId(contexte.utilisateurId()).build());
        ligneRepository.saveAllAndFlush(calcul.lignes().stream().map(l -> EtatLigne.builder().etatId(etat.getId()).seanceId(l.seance().getId())
                .contratId(l.contrat() == null ? null : l.contrat().getId()).service(l.service()).payees(l.payees()).taux(l.taux()).montant(l.montant()).build()).toList());
        contexte.tracer("CREATION_ETAT_VACATION", "EtatVacation", etat.getId(), null, etat.getNumero() + ", " + ReferentielPlanning.nom(e) + " : " + VueFinance.montant(etat.net()));
        return detail(etat);
    }

    private record Ligne(Seance seance, Contrat contrat, int service, int payees, int taux, long montant) {
    }

    private record Calcul(DossierEnseignant dossier, String probleme, List<Ligne> lignes, Map<Seance, String> blocages, BigDecimal tauxRetenue) {

        long brut() {
            return lignes.stream().mapToLong(Ligne::montant).sum();
        }

        long retenue() {
            return BigDecimal.valueOf(brut()).multiply(tauxRetenue).divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP).longValueExact();
        }
    }

    /**
     * Dans l'ordre des dates, les heures remplissent d'abord le service dû de l'année ; le reste se paie. Une séance peut
     * être partagée entre les deux. Une séance bloquée n'entame pas le service.
     */
    private Calcul calculer(UUID enseignantId, UUID anneeId, List<Seance> seances) {
        DossierEnseignant dossier = dossierRepository.findById(enseignantId).orElse(null);
        if (dossier == null) {
            return new Calcul(null, "Le statut de cet enseignant n'est pas renseigné dans son dossier.", List.of(), Map.of(), BigDecimal.ZERO);
        }
        RegleService regle = reglages.regles().get(dossier.getStatut());
        Integer dues = ReglageVacationService.heuresDues(dossier, regle);
        if (dues == null) {
            return new Calcul(dossier, "Le nombre d'heures dues n'est pas fixé pour cet enseignant : impossible de savoir lesquelles se paient en plus.", List.of(), Map.of(),
                    regle.getRetenue());
        }
        ReglageVacation reglage = service.reglage();
        List<TauxVacation> taux = tauxRepository.findByEtablissementIdOrderByDepuisDesc(TenantContext.get());
        List<Contrat> contrats = contratRepository.findByEnseignantIdOrderByDebutDesc(enseignantId);
        Map<UUID, Long> payeesParContrat = new HashMap<>();
        contrats.forEach(c -> payeesParContrat.put(c.getId(), ligneRepository.minutesPayees(c.getId())));
        List<UUID> etats = etatRepository.findByEnseignantIdAndAnneeIdOrderByNumeroDesc(enseignantId, anneeId).stream().map(EtatVacation::getId).toList();
        int reste = dues * 60 - ligneRepository.findByEtatIdIn(etats).stream().filter(EtatLigne::isActive).mapToInt(EtatLigne::getService).sum();

        List<Ligne> lignes = new ArrayList<>();
        Map<Seance, String> blocages = new LinkedHashMap<>();
        for (Seance s : seances) {
            LocalDate jour = s.getDebut().toLocalDate();
            int valeur = reglage.service(s.getType(), s.minutes());
            int dansService = Math.min(Math.max(reste, 0), valeur);
            int payees = Math.round(s.minutes() * (valeur - dansService) / (float) valeur);
            Contrat contrat = contrats.stream().filter(c -> c.couvre(jour)).findFirst().orElse(null);
            Integer prix = contrat != null && contrat.getTaux() != null ? contrat.getTaux() : ReglageVacationService.taux(taux, dossier.getGrade(), s.getType(), jour);
            String blocage = payees == 0 ? null : blocage(regle, contrat, contrat == null ? 0 : payeesParContrat.get(contrat.getId()) + payees, prix);
            if (blocage != null) {
                blocages.put(s, blocage);
                continue;
            }
            reste -= dansService;
            if (contrat != null) {
                payeesParContrat.merge(contrat.getId(), (long) payees, Long::sum);
            }
            lignes.add(new Ligne(s, contrat, dansService, payees, payees == 0 ? 0 : prix, payees == 0 ? 0 : Math.round(payees * (double) prix / 60)));
        }
        return new Calcul(dossier, null, lignes, blocages, regle.getRetenue());
    }

    private static String blocage(RegleService regle, Contrat contrat, long minutes, Integer prix) {
        if (contrat == null && regle.isContratExige()) {
            return "Aucun contrat à cette date.";
        }
        if (contrat != null && contrat.getHeures() != null && minutes > contrat.getHeures() * 60L) {
            return "Les " + contrat.getHeures() + " h du contrat " + contrat.getNumero() + " sont épuisées.";
        }
        return prix == null ? "Aucun prix de l'heure à cette date." : null;
    }

    private List<Seance> approuvees(UUID anneeId, LocalDate jusquAu) {
        List<UUID> ids = heureRepository.findByAnneeId(anneeId).stream().filter(h -> h.getApprouveeLe() != null).map(HeureValidee::getSeanceId).toList();
        Set<UUID> prises = ligneRepository.findBySeanceIdInAndActiveTrue(ids).stream().map(EtatLigne::getSeanceId).collect(Collectors.toSet());
        return seanceRepository.findAllById(ids).stream().filter(s -> !prises.contains(s.getId()) && !s.getDebut().toLocalDate().isAfter(jusquAu))
                .sorted(Comparator.comparing(Seance::getDebut)).toList();
    }

    // --- Paiement ---

    /** Celui qui a établi l'état n'enregistre pas son paiement. */
    public EtatDetailDto payer(UUID id, PaiementEtatDto dto) {
        contexte.verrouiller(VERROU);
        EtatVacation etat = etat(id);
        if (etat.getStatut() != StatutEtatVacation.A_PAYER) {
            throw new RegleGestionException("Cet état est déjà payé ou annulé.");
        }
        if (contexte.utilisateurId().equals(etat.getCreeParId())) {
            throw new RegleGestionException("Vous avez établi cet état : une autre personne doit enregistrer le paiement.");
        }
        if (dto.mode() == ModeVersement.AVANCE) {
            throw new RegleGestionException("Ce moyen de paiement ne s'applique pas ici.");
        }
        if (dto.payeLe().isAfter(LocalDate.now()) || dto.payeLe().isBefore(etat.getCreeLe().toLocalDate())) {
            throw new RegleGestionException("La date du paiement se situe entre la création de l'état et aujourd'hui.");
        }
        String reference = AdmissionService.vide(dto.reference());
        if (reference == null && dto.mode() != ModeVersement.ESPECES) {
            throw new RegleGestionException("Indiquez la référence du paiement.");
        }
        etat.setStatut(StatutEtatVacation.PAYE);
        etat.setPayeLe(dto.payeLe());
        etat.setPayeParId(contexte.utilisateurId());
        etat.setMode(dto.mode());
        etat.setReference(reference);
        etatRepository.saveAndFlush(etat);
        contexte.tracer("PAIEMENT_ETAT_VACATION", "EtatVacation", id, null, etat.getNumero() + " : " + VueFinance.montant(etat.net()) + ", " + dto.mode()
                + (reference == null ? "" : " " + reference));
        Enseignant e = enseignantRepository.findById(etat.getEnseignantId()).orElseThrow();
        if (e.getUtilisateur() != null) {
            alerte.creer(e.getUtilisateur(), TypeNotificationInterne.INFO, "Heures payées", "Votre état " + etat.getNumero() + " de " + VueFinance.montant(etat.net()) + " est payé.",
                    "/espace-enseignant/heures");
        }
        return detail(etat);
    }

    /** L'état reste dans l'historique ; ses heures redeviennent à payer. */
    public EtatDetailDto annuler(UUID id, String motif) {
        contexte.verrouiller(VERROU);
        EtatVacation etat = etat(id);
        if (etat.getStatut() == StatutEtatVacation.ANNULE) {
            throw new RegleGestionException("Cet état est déjà annulé.");
        }
        contexte.tracer("ANNULATION_ETAT_VACATION", "EtatVacation", id, etat.getStatut().name(), etat.getNumero() + " ; " + motif.trim());
        etat.setMotif(motif.trim());
        etat.setStatut(StatutEtatVacation.ANNULE);
        etatRepository.saveAndFlush(etat);
        List<EtatLigne> lignes = ligneRepository.findByEtatIdIn(List.of(id));
        lignes.forEach(l -> l.setActive(false));
        ligneRepository.saveAllAndFlush(lignes);
        return detail(etat);
    }

    // --- Documents ---

    @Transactional(readOnly = true)
    public PlanningService.Document document(UUID id) {
        return document(etat(id));
    }

    @Transactional(readOnly = true)
    public PlanningService.Document leMien(UUID id) {
        EtatVacation etat = etat(id);
        if (!etat.getEnseignantId().equals(referentiel.moi().getId())) {
            throw new ResourceNotFoundException("État de vacation", id);
        }
        return document(etat);
    }

    private PlanningService.Document document(EtatVacation etat) {
        return DocumentVacation.etat(planningService.etablissement(), anneeService.annee(etat.getAnneeId()).getLibelle(), detail(etat),
                dossierRepository.findById(etat.getEnseignantId()).orElseThrow());
    }

    /** Liste des états de l'année pour la comptabilité. */
    @Transactional(readOnly = true)
    public PlanningService.Document classeur(UUID anneeId) {
        Map<UUID, DossierEnseignant> dossiers = dossierRepository.findByEtablissementId(TenantContext.get()).stream()
                .collect(Collectors.toMap(DossierEnseignant::getEnseignantId, Function.identity()));
        List<List<String>> lignes = lister(anneeId).stream().map(e -> List.of(e.numero(), e.enseignant(), e.jusquAu().format(ControlePlanning.DATE), String.valueOf(e.brut()),
                String.valueOf(e.retenue()), String.valueOf(e.net()), DocumentVacation.statut(e.statut()), e.payeLe() == null ? "" : e.payeLe().format(ControlePlanning.DATE),
                e.mode() == null ? "" : DocumentFinance.mode(e.mode()), Objects.requireNonNullElse(e.reference(), ""),
                Objects.requireNonNullElse(dossiers.get(e.enseignantId()).getPaiement(), ""))).toList();
        return new PlanningService.Document("etats-vacation-" + anneeService.annee(anneeId).getLibelle() + ".xlsx", ClasseurSimple.generer("États de vacation",
                List.of("Numéro", "Enseignant", "Heures jusqu'au", "Brut", "Retenue", "Net", "État", "Payé le", "Moyen", "Référence", "À payer sur"), lignes));
    }

    // --- Présentation ---

    private EtatVacation etat(UUID id) {
        EtatVacation etat = etatRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("État de vacation", id));
        securityService.verifierMemeEtablissement(etat.getEtablissementId());
        return etat;
    }

    private EtatDetailDto detail(EtatVacation etat) {
        List<EtatLigne> lignes = ligneRepository.findByEtatIdIn(List.of(etat.getId()));
        Map<UUID, Seance> seances = seanceRepository.findAllById(lignes.stream().map(EtatLigne::getSeanceId).toList()).stream()
                .collect(Collectors.toMap(Seance::getId, Function.identity()));
        Map<UUID, Contrat> contrats = contratRepository.findAllById(lignes.stream().map(EtatLigne::getContratId).filter(Objects::nonNull).distinct().toList()).stream()
                .collect(Collectors.toMap(Contrat::getId, Function.identity()));
        return new EtatDetailDto(presenter(List.of(etat)).get(0), presenterLignes(lignes.stream().map(l -> new Ligne(seances.get(l.getSeanceId()),
                        l.getContratId() == null ? null : contrats.get(l.getContratId()), l.getService(), l.getPayees(), l.getTaux(), l.getMontant()))
                .sorted(Comparator.comparing(l -> l.seance().getDebut())).toList()));
    }

    private List<EtatVacationDto> presenter(List<EtatVacation> etats) {
        Map<UUID, Enseignant> enseignants = enseignantRepository.findAllById(etats.stream().map(EtatVacation::getEnseignantId).distinct().toList()).stream()
                .collect(Collectors.toMap(Enseignant::getId, Function.identity()));
        Map<UUID, String> noms = new HashMap<>();
        Function<UUID, String> nom = id -> id == null ? null : noms.computeIfAbsent(id, contexte::nomComplet);
        return etats.stream().map(e -> new EtatVacationDto(e.getId(), e.getNumero(), e.getEnseignantId(), ReferentielPlanning.nom(enseignants.get(e.getEnseignantId())),
                e.getJusquAu(), e.getStatut(), e.getBrut(), e.getTauxRetenue(), e.getRetenue(), e.net(), e.getCreeLe(), nom.apply(e.getCreeParId()), e.getPayeLe(),
                nom.apply(e.getPayeParId()), e.getMode(), e.getReference(), e.getMotif())).toList();
    }

    private ApercuEtatDto apercu(Enseignant e, Calcul c) {
        Map<UUID, Ec> ecs = ecs(c.blocages().keySet());
        return new ApercuEtatDto(e.getId(), ReferentielPlanning.nom(e), c.dossier() == null ? null : c.dossier().getStatut(), c.probleme(), presenterLignes(c.lignes()),
                c.blocages().entrySet().stream().map(b -> new BlocageDto(b.getKey().getDebut(), ecs.get(b.getKey().getEcId()).getIntitule(), b.getKey().getType(), b.getValue())).toList(),
                c.brut(), c.tauxRetenue(), c.retenue(), c.brut() - c.retenue());
    }

    private List<LigneEtatDto> presenterLignes(List<Ligne> lignes) {
        List<Seance> seances = lignes.stream().map(Ligne::seance).toList();
        Map<UUID, Ec> ecs = ecs(seances);
        Map<UUID, List<Groupe>> groupes = vue.groupes(seances);
        return lignes.stream().map(l -> {
            Ec ec = ecs.get(l.seance().getEcId());
            return new LigneEtatDto(l.seance().getDebut(), l.seance().getFin(), ec.getCode(), ec.getIntitule(), l.seance().getType(),
                    groupes.getOrDefault(l.seance().getId(), List.of()).stream().map(Groupe::getCode).toList(), l.contrat() == null ? null : l.contrat().getNumero(),
                    l.service(), l.payees(), l.taux(), l.montant());
        }).toList();
    }

    private Map<UUID, Ec> ecs(Collection<Seance> seances) {
        return ecRepository.findAllById(seances.stream().map(Seance::getEcId).distinct().toList()).stream().collect(Collectors.toMap(Ec::getId, Function.identity()));
    }
}
