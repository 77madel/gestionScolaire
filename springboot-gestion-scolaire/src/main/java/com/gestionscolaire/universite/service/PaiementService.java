package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.CanalReleve;
import com.gestionscolaire.universite.model.EcheancePersonnelle;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.ModeVersement;
import com.gestionscolaire.universite.model.Remise;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.StatutRemise;
import com.gestionscolaire.universite.model.TypeOperation;
import com.gestionscolaire.universite.model.Versement;
import com.gestionscolaire.universite.repository.EcheancePersonnelleRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.RemiseRepository;
import com.gestionscolaire.universite.repository.VersementRepository;
import com.gestionscolaire.universite.web.FinanceDtos.CompteDto;
import com.gestionscolaire.universite.web.FinanceDtos.EcheanceSaisieDto;
import com.gestionscolaire.universite.web.FinanceDtos.MonCompteDto;
import com.gestionscolaire.universite.web.FinanceDtos.OperationDto;
import com.gestionscolaire.universite.web.FinanceDtos.RecuPublicDto;
import com.gestionscolaire.universite.web.FinanceDtos.RemiseCourteDto;
import com.gestionscolaire.universite.web.FinanceDtos.VersementSaisieDto;
import com.gestionscolaire.universite.web.ScolariteDto.InscriptionDto;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/** Versements, annulations, avances, reçus et échéancier d'un étudiant (EF-FIN-02 à 07, PR-19, PR-20). */
@Service
@RequiredArgsConstructor
@Transactional
public class PaiementService {

    private static final int ANCIENNETE_MAX_JOURS = 366;

    private final VersementRepository versementRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final EcheancePersonnelleRepository echeanceRepository;
    private final RemiseRepository remiseRepository;
    private final InscriptionUniversitaireService inscriptionService;
    private final CaisseService caisseService;
    private final CompteEtudiant compteEtudiant;
    private final VueFinance vue;
    private final JustificatifService justificatifService;
    private final AnneeUniversitaireService anneeService;
    private final PlanningService planningService;
    private final AccesPublic accesPublic;
    private final ContexteUniversite contexte;

    /** Adresse du site : celle que le QR code ouvre. */
    @Value("${app.frontend-url}")
    private String adresseDuSite;

    // --- Versements ---

    public InscriptionDto verser(UUID id, VersementSaisieDto dto) {
        InscriptionUniversitaire inscription = inscriptionService.verrouillee(id);
        if (inscription.getStatut() == StatutInscription.ANNULEE) {
            throw new RegleGestionException("Cette inscription est annulée.");
        }
        if (dto.mode() == ModeVersement.AVANCE) {
            throw new RegleGestionException("Une avance se reporte depuis une autre inscription, elle ne se saisit pas.");
        }
        LocalDate jour = LocalDate.now();
        LocalDate date = dto.date() == null ? jour : dto.date();
        if (date.isAfter(jour) || date.isBefore(jour.minusDays(ANCIENNETE_MAX_JOURS))) {
            throw new RegleGestionException("La date du paiement ne peut pas être dans le futur, ni dater de plus d'un an.");
        }
        if (dto.mode() == ModeVersement.ESPECES && !date.equals(jour)) {
            throw new RegleGestionException("Des espèces s'enregistrent le jour où elles sont reçues.");
        }
        long reste = compteEtudiant.etat(inscription).compte().reste();
        if (dto.montant() > reste && !dto.avance()) {
            throw new RegleGestionException("Le versement dépasse le reste à payer (" + VueFinance.montant(reste) + "). Déclarez une avance si l'étudiant paie d'avance.");
        }
        Versement versement = versementRepository.saveAndFlush(operation("V", id, TypeOperation.VERSEMENT, dto.montant(), dto.mode())
                .reference(reference(dto)).dateOperation(date).caisseId(caisseService.pourVersement(dto.mode())).build());
        contexte.tracer("VERSEMENT", "Versement", versement.getId(), null, versement.getNumero() + " : " + VueFinance.montant(dto.montant())
                + (dto.montant() > reste ? " ; avance déclarée" : ""));
        return inscriptionService.detail(id);
    }

    private Versement.VersementBuilder operation(String prefixe, UUID inscriptionId, TypeOperation type, long montant, ModeVersement mode) {
        return Versement.builder().inscriptionId(inscriptionId).numero(contexte.numeroSuivant(prefixe, versementRepository::dernierNumero)).type(type).montant(montant)
                .mode(mode).dateOperation(LocalDate.now()).dateVersement(LocalDateTime.now()).recuParId(contexte.utilisateurId()).code(AccesPublic.tirerCode());
    }

    /** La référence d'un paiement mobile ne sert qu'une fois (RG-FIN-08), quelle que soit la façon de l'écrire. */
    private String reference(VersementSaisieDto dto) {
        String reference = AdmissionService.vide(dto.reference());
        if (dto.mode() != ModeVersement.ESPECES && reference == null) {
            throw new RegleGestionException("Indiquez la référence du paiement.");
        }
        if (dto.mode() != ModeVersement.MOBILE_MONEY) {
            return reference;
        }
        contexte.verrouiller("mobile");
        versementRepository.recus(TenantContext.get(), CanalReleve.MOBILE.modes()).stream().filter(v -> cleReference(v.getReference()).equals(cleReference(reference))).findFirst().ifPresent(v -> {
            throw new RegleGestionException("Ce paiement mobile est déjà enregistré : reçu " + v.getNumero() + ".");
        });
        return reference;
    }

    static String cleReference(String reference) {
        return reference == null ? "" : reference.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
    }

    /** Écriture inverse. Une autre personne que celle qui a encaissé la passe (PR-19). */
    public InscriptionDto annuler(UUID id, UUID versementId, String motif) {
        InscriptionUniversitaire inscription = inscriptionService.verrouillee(id);
        Versement versement = versement(id, versementId);
        if (versement.getType() != TypeOperation.VERSEMENT) {
            throw new RegleGestionException("Seul un versement s'annule.");
        }
        if (versementRepository.existsByOrigineId(versementId)) {
            throw new RegleGestionException("Ce versement est déjà annulé.");
        }
        if (versement.getRecuParId() != null && versement.getRecuParId().equals(contexte.utilisateurId())) {
            throw new RegleGestionException("Vous avez reçu ce versement : une autre personne de la direction doit l'annuler.");
        }
        CompteDto compte = compteEtudiant.etat(inscription).compte();
        long apres = compte.verse() - versement.getMontant();
        if (apres < 0) {
            throw new RegleGestionException("Une partie de ce versement a déjà été reportée sur une autre inscription.");
        }
        if (InscriptionUniversitaireService.sousLeMinimum(inscription, compte, apres)) {
            throw new RegleGestionException("Sans ce versement, l'inscription validée passe sous le minimum : "
                    + "accordez d'abord une dérogation, ou annulez l'inscription.");
        }
        Versement inverse = versementRepository.saveAndFlush(operation("A", id, TypeOperation.ANNULATION, versement.getMontant(), versement.getMode())
                .reference(versement.getReference()).origineId(versementId).motif(motif.trim()).caisseId(caisseService.pourAnnulation(versement)).build());
        contexte.tracer("ANNULATION_VERSEMENT", "Versement", versementId, versement.getNumero() + " : " + VueFinance.montant(versement.getMontant()),
                inverse.getNumero() + " ; " + motif.trim());
        return inscriptionService.detail(id);
    }

    /** Reporte ici le trop-perçu des autres inscriptions du même étudiant, dans la limite de ce qui reste dû. */
    public InscriptionDto reporterAvance(UUID id) {
        InscriptionUniversitaire cible = inscriptionService.inscription(id);
        // Toujours dans le même ordre : deux reports simultanés ne se bloquent pas l'un l'autre.
        List<InscriptionUniversitaire> toutes = inscriptionRepository.findByEleveId(cible.getEleveId()).stream().sorted(Comparator.comparing(InscriptionUniversitaire::getId))
                .map(i -> inscriptionRepository.verrouiller(i.getId()).orElseThrow()).toList();
        if (cible.getStatut() == StatutInscription.ANNULEE) {
            throw new RegleGestionException("Cette inscription est annulée.");
        }
        Map<UUID, CompteEtudiant.Etat> etats = compteEtudiant.etats(toutes);
        long reste = etats.get(id).compte().reste();
        long reporte = 0;
        for (InscriptionUniversitaire source : toutes) {
            long montant = source.getId().equals(id) ? 0 : Math.min(reste - reporte, etats.get(source.getId()).compte().avance());
            if (montant > 0) {
                Versement sortie = versementRepository.saveAndFlush(operation("R", source.getId(), TypeOperation.AVANCE_UTILISEE, montant, ModeVersement.AVANCE).build());
                versementRepository.saveAndFlush(operation("R", id, TypeOperation.AVANCE_RECUE, montant, ModeVersement.AVANCE).origineId(sortie.getId()).build());
                reporte += montant;
            }
        }
        if (reporte == 0) {
            throw new RegleGestionException("Aucune avance à reporter sur cette inscription.");
        }
        contexte.tracer("REPORT_AVANCE", "InscriptionUniversitaire", id, null, VueFinance.montant(reporte));
        return inscriptionService.detail(id);
    }

    // --- Échéancier (EF-FIN-02) ---

    /** Une liste vide rend à l'étudiant l'échéancier de l'année. */
    public InscriptionDto fixerEcheancier(UUID id, List<EcheanceSaisieDto> echeances) {
        InscriptionUniversitaire inscription = inscriptionService.verrouillee(id);
        long du = compteEtudiant.etat(inscription).compte().du();
        if (!echeances.isEmpty()) {
            long somme = echeances.stream().mapToLong(EcheanceSaisieDto::montant).sum();
            if (somme != du) {
                throw new RegleGestionException("La somme des échéances (" + VueFinance.montant(somme) + ") doit être égale au montant dû (" + VueFinance.montant(du) + ").");
            }
            AnneeScolaire annee = anneeService.annee(inscription.getAnneeId());
            List<LocalDate> dates = echeances.stream().map(EcheanceSaisieDto::date).toList();
            // Après la clôture, un étalement de la dette reste possible.
            if (anneeService.estOuverte(annee.getId())) {
                ReglageFinanceService.verifierDates(dates, annee);
            } else if (dates.stream().distinct().count() != dates.size()) {
                throw new RegleGestionException("Deux échéances ont la même date.");
            }
        }
        echeanceRepository.deleteAll(echeanceRepository.findByInscriptionIdInOrderByEcheance(List.of(id)));
        echeanceRepository.flush();
        echeanceRepository.saveAllAndFlush(echeances.stream().map(e -> EcheancePersonnelle.builder().inscriptionId(id).echeance(e.date()).montant(e.montant()).build()).toList());
        contexte.tracer("ECHEANCIER_ETUDIANT", "InscriptionUniversitaire", id, null, echeances.isEmpty() ? "échéancier de l'année"
                : echeances.stream().map(e -> VueFinance.montant(e.montant()) + " le " + e.date()).collect(Collectors.joining(", ")));
        return inscriptionService.detail(id);
    }

    // --- Documents (EF-FIN-05, 06) ---

    /** La première impression est l'original ; les suivantes portent « duplicata ». Un reçu annulé reste lisible, avec la mention. */
    public PlanningService.Document recu(UUID id, UUID versementId) {
        InscriptionDto i = inscriptionService.detail(id);
        OperationDto operation = i.versements().stream().filter(o -> o.id().equals(versementId) && o.recu()).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Versement", versementId));
        Versement versement = versement(id, versementId);
        boolean duplicata = versement.getImprimeLe() != null;
        if (!duplicata) {
            versement.setImprimeLe(LocalDateTime.now());
            versementRepository.save(versement);
        }
        return DocumentFinance.recu(planningService.etablissement(), i, operation, duplicata, versement.getCode(),
                adresseDuSite.replaceAll("/+$", "") + "/#/recu/" + versement.getCode());
    }

    @Transactional(readOnly = true)
    public PlanningService.Document releve(UUID id) {
        return DocumentFinance.releve(planningService.etablissement(), inscriptionService.detail(id));
    }

    @Transactional(readOnly = true)
    public RecuPublicDto verifier(String code) {
        Versement v = versementRepository.findByCode(code.trim().toUpperCase(Locale.ROOT)).filter(o -> o.getType() == TypeOperation.VERSEMENT)
                .orElseThrow(() -> new ResourceNotFoundException("Aucun reçu ne porte ce code."));
        return accesPublic.dans(v.getEtablissementId().toString(), () -> {
            InscriptionUniversitaire i = inscriptionRepository.findById(v.getInscriptionId()).orElseThrow();
            Eleve e = vue.eleves(List.of(i)).get(i.getEleveId());
            return new RecuPublicDto(!versementRepository.existsByOrigineId(v.getId()), accesPublic.nomUniversite(), v.getNumero(), e.getNom(), e.getPrenom(),
                    vue.formations().get(i.getFormationId()), anneeService.annee(i.getAnneeId()).getLibelle(), v.getMontant(), v.getDateOperation());
        });
    }

    // --- Espace de l'étudiant (PR-20) ---

    @Transactional(readOnly = true)
    public List<MonCompteDto> miens() {
        return comptes(justificatifService.etudiantConnecte().getId());
    }

    /** Ce que l'étudiant doit et a payé, pour lui ou pour son garant. */
    List<MonCompteDto> comptes(UUID eleveId) {
        List<InscriptionUniversitaire> miennes = inscriptionRepository.findByEleveId(eleveId);
        Map<UUID, CompteEtudiant.Etat> etats = compteEtudiant.etats(miennes);
        Map<UUID, List<Remise>> remises = remiseRepository.findByInscriptionIdInAndStatut(miennes.stream().map(InscriptionUniversitaire::getId).toList(), StatutRemise.VALIDEE)
                .stream().collect(Collectors.groupingBy(Remise::getInscriptionId));
        Map<UUID, String> formations = vue.formations();
        return miennes.stream().filter(i -> i.getStatut() != StatutInscription.ANNULEE || etats.get(i.getId()).compte().verse() != 0)
                .sorted(Comparator.comparing((InscriptionUniversitaire i) -> anneeService.annee(i.getAnneeId()).getDateDebut()).reversed())
                .map(i -> new MonCompteDto(i.getId(), anneeService.annee(i.getAnneeId()).getLibelle(), formations.get(i.getFormationId()), i.getNiveau(),
                        etats.get(i.getId()).compte(), remises.getOrDefault(i.getId(), List.of()).stream().map(r -> new RemiseCourteDto(r.getType(), r.getOrganisme(), r.getMontant())).toList(),
                        etats.get(i.getId()).echeances(), vue.operations(i.getId()))).toList();
    }

    public PlanningService.Document monRecu(UUID id, UUID versementId) {
        return recuDe(justificatifService.etudiantConnecte().getId(), id, versementId);
    }

    PlanningService.Document recuDe(UUID eleveId, UUID id, UUID versementId) {
        Optional<InscriptionUniversitaire> mienne = inscriptionRepository.findByEleveId(eleveId).stream()
                .filter(i -> i.getId().equals(id)).findFirst();
        return recu(mienne.orElseThrow(() -> new ResourceNotFoundException("Inscription", id)).getId(), versementId);
    }

    private Versement versement(UUID inscriptionId, UUID versementId) {
        return versementRepository.findById(versementId).filter(v -> v.getInscriptionId().equals(inscriptionId))
                .orElseThrow(() -> new ResourceNotFoundException("Versement", versementId));
    }
}
