package com.gestionscolaire.frais;

import com.gestionscolaire.dto.FraisDtos.*;
import com.gestionscolaire.dto.SituationPaiementDto;
import com.gestionscolaire.dto.SituationPaiementDto.PosteDto;
import com.gestionscolaire.dto.SituationPaiementDto.PriseEnChargeDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.service.NotificationInterneService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Year;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** Encaissements et reçus. Un paiement ne se modifie pas : il s'annule avec un motif, par une autre personne (FRA-04, FRA-05, règles 19 et 26). */
@Service
@RequiredArgsConstructor
@Transactional
public class EncaissementService {

    private final PaiementScolariteRepository paiementRepository;
    private final EleveRepository eleveRepository;
    private final InscriptionRepository inscriptionRepository;
    private final EcheanceEleveRepository convenueRepository;
    private final RemiseScolariteRepository remiseRepository;
    private final EtablissementRepository etablissementRepository;
    private final ComptesScolarite comptes;
    private final CaisseJourneeService caisses;
    private final RemiseScolariteService remises;
    private final ReglageFraisService reglageService;
    private final NotificationInterneService notifications;
    private final ApplicationEventPublisher evenements;
    private final SecurityService securityService;
    private final AuteurCourant auteur;

    @Value("${app.frontend-url}")
    private String adresseDuSite;

    /** Reçu imprimable. */
    public record Document(String nom, byte[] contenu) {
    }

    // --- Lecture ---

    @Transactional(readOnly = true)
    public RecuDto lire(UUID id) {
        return PresentationFrais.recu(paiement(id));
    }

    @Transactional(readOnly = true)
    public List<RecuDto> deLEleve(UUID eleveId, UUID anneeId) {
        eleve(eleveId);
        return paiementRepository.findByEleveIdAndAnneeScolaireId(eleveId, anneeId).stream().map(PresentationFrais::recu)
                .sorted(java.util.Comparator.comparing(RecuDto::datePaiement).thenComparing(RecuDto::numeroRecu, java.util.Comparator.nullsFirst(java.util.Comparator.naturalOrder())).reversed()).toList();
    }

    /** « 12 » retrouve RECU-2026-0012 ; le numéro entier marche aussi. */
    @Transactional(readOnly = true)
    public List<RecuDto> chercher(String numero) {
        String saisi = numero.trim();
        String fin = saisi.matches("\\d{1,9}") ? "-" + String.format("%04d", Long.parseLong(saisi)) : saisi;
        return saisi.isEmpty() ? List.of()
                : paiementRepository.findByEtablissementIdAndNumeroRecuEndingWithIgnoreCaseOrderByDatePaiementDesc(TenantContext.get(), fin).stream().limit(20).map(PresentationFrais::recu).toList();
    }

    /** Vérification par le QR code, sans compte. */
    @Transactional(readOnly = true)
    public RecuPublicDto verifier(String code) {
        PaiementScolarite p = paiementRepository.findByCodeVerification(code).orElseThrow(() -> new ResourceNotFoundException("Ce reçu n'existe pas."));
        String ecole = etablissementRepository.findById(p.getEtablissementId()).map(Etablissement::getNom).orElse("");
        return new RecuPublicDto(ecole, p.getNumeroRecu(), p.getDatePaiement(), p.getMontant(), p.getEleve().getPrenom() + " " + p.getEleve().getNom().charAt(0) + ".", p.compte(),
                p.estAnnule() ? "annulé le " + p.getAnnuleLe().format(Francs.DATE) : p.estRendu() ? "remboursé le " + p.getRemboursementLe().format(Francs.DATE) : null);
    }

    /** Le premier reçu remis à la famille est l'original ; tous les suivants, et ceux qu'elle télécharge, sont des duplicatas. */
    public Document recu(UUID id, boolean parLaFamille) {
        PaiementScolarite p = paiement(id);
        boolean duplicata = parLaFamille || p.getImpressions() > 0;
        if (!parLaFamille) {
            p.setImpressions(p.getImpressions() + 1);
        }
        if (p.getCodeVerification() == null) {
            p.setCodeVerification(code());
        }
        byte[] pdf = DocumentsFrais.recu(etablissementRepository.findById(TenantContext.get()).orElseThrow(), p, comptes.situation(p.getEleve().getId(), p.getAnneeScolaire().getId()), duplicata,
                adresseDuSite.replaceAll("/+$", "") + "/#/verifier-recu/" + p.getCodeVerification());
        return new Document("recu-" + (p.getNumeroRecu() == null ? id : p.getNumeroRecu()) + ".pdf", pdf);
    }

    // --- Encaisser ---

    public RecuDto encaisser(EncaissementDto dto) {
        Eleve eleve = eleve(dto.eleveId());
        AnneeScolaire annee = comptes.annee(dto.anneeScolaireId());
        Utilisateur moi = auteur.utilisateur();
        String reference = dto.mode() == ModePaiement.ESPECES || dto.reference() == null || dto.reference().isBlank() ? null : dto.reference().trim();
        if (dto.mode() != ModePaiement.ESPECES && reference == null) {
            throw new RegleGestionException("Indiquez le numéro du chèque, du virement ou de la transaction.");
        }
        // Le numéro d'abord : il verrouille l'école, donc ce que l'élève doit ne change plus avant la fin.
        String numero = "RECU-" + Year.now().getValue() + "-" + String.format("%04d", paiementRepository.numeroSuivant(TenantContext.get()));
        if (dto.mode().estMobile()) {
            paiementRepository.recusAvecReference(TenantContext.get(), dto.mode(), reference).stream().findFirst().ifPresent(recu -> {
                throw new RegleGestionException("Cette transaction est déjà enregistrée : reçu " + recu + ".");
            });
        }
        return enregistrer(dto, eleve, annee, reference, numero, moi, () -> caisse(dto, moi));
    }

    /** Espèces déjà reçues sans réseau : elles entrent dans la caisse du jour où la famille a payé, avec le numéro du reçu qu'elle tient. */
    RecuDto encaisserSansInternet(EncaissementDto dto, Utilisateur caissier, String numero) {
        paiementRepository.verrouillerCompteur(TenantContext.get());
        return enregistrer(dto, eleve(dto.eleveId()), comptes.annee(dto.anneeScolaireId()), null, numero, caissier, () -> caisses.pourEspecesDeja(caissier, dto.datePaiement(), numero));
    }

    private RecuDto enregistrer(EncaissementDto dto, Eleve eleve, AnneeScolaire annee, String reference, String numero, Utilisateur caissier, Supplier<CaisseJournee> caisse) {
        SituationPaiementDto situation = comptes.situation(eleve.getId(), annee.getId());
        RemiseScolarite priseEnCharge = dto.priseEnChargeId() == null ? null : priseEnCharge(dto, situation);
        Map<TypePaiement, BigDecimal> parts = priseEnCharge != null ? new EnumMap<>(Map.of(priseEnCharge.getFrais(), dto.montant())) : parts(dto, situation);
        PaiementScolarite p = paiementRepository.saveAndFlush(PaiementScolarite.builder().eleve(eleve).anneeScolaire(annee).type(parts.size() == 1 ? parts.keySet().iterator().next() : null)
                .imputations(parts).montant(dto.montant()).mode(dto.mode()).reference(reference).datePaiement(dto.datePaiement()).enregistreLe(LocalDateTime.now()).statut(StatutPaiement.PAYE)
                .numeroRecu(numero).codeVerification(code()).encaissePar(caissier).priseEnCharge(priseEnCharge)
                .inscriptionEnAttente(situation.statutInscription() != null && !situation.statutInscription().estAdmis()).caisse(caisse.get()).build());
        auteur.tracer("ENREGISTREMENT_PAIEMENT", "PaiementScolarite", p.getId(), null, resume(p));
        if (priseEnCharge == null && reglageService.courant().isConfirmerPaiement()) {
            evenements.publishEvent(new PaiementEnregistre(eleve.getId(), TenantContext.get(), Francs.nombre(p.getMontant()), p.getNumeroRecu()));
        }
        return PresentationFrais.recu(p);
    }

    /** Les espèces entrent dans la caisse du jour. La direction peut reprendre d'anciens paiements, hors caisse. */
    private CaisseJournee caisse(EncaissementDto dto, Utilisateur moi) {
        if (dto.mode() != ModePaiement.ESPECES) {
            return null;
        }
        if (dto.datePaiement().equals(LocalDate.now())) {
            return caisses.pourEspeces(moi);
        }
        if (moi.getRole() != Role.ADMINISTRATEUR) {
            throw new RegleGestionException("Des espèces s'enregistrent le jour où on les reçoit : laissez la date d'aujourd'hui.");
        }
        return null;
    }

    private RemiseScolarite priseEnCharge(EncaissementDto dto, SituationPaiementDto situation) {
        PriseEnChargeDto p = situation.prisesEnCharge().stream().filter(x -> x.id().equals(dto.priseEnChargeId())).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Prise en charge", dto.priseEnChargeId()));
        if (dto.montant().compareTo(p.reste()) > 0) {
            throw new RegleGestionException(p.organisme() + " ne doit plus que " + Francs.ecrire(p.reste()) + " pour cet élève.");
        }
        return remiseRepository.getReferenceById(p.id());
    }

    private static Map<TypePaiement, BigDecimal> parts(EncaissementDto dto, SituationPaiementDto situation) {
        if (dto.type() == null) {
            if (situation.grilleTarifaireAbsente()) {
                throw new RegleGestionException("Aucun tarif n'est réglé pour cette classe : choisissez le frais payé.");
            }
            return CompteScolarite.repartir(situation, dto.montant());
        }
        if (!situation.grilleTarifaireAbsente()) {
            PosteDto poste = situation.postes().stream().filter(p -> p.type() == dto.type()).findFirst().orElse(null);
            String frais = "« " + dto.type().libelle() + " »";
            if (poste == null) {
                throw new RegleGestionException("Le tarif de cette classe ne prévoit rien pour " + frais + ".");
            }
            if (poste.reste().signum() == 0) {
                throw new RegleGestionException(frais + " : tout est déjà payé pour cette année (" + Francs.ecrire(poste.paye()) + ").");
            }
            if (dto.montant().compareTo(poste.reste()) > 0) {
                throw new RegleGestionException("Le montant saisi (" + Francs.ecrire(dto.montant()) + ") dépasse le reste à payer pour " + frais + " : " + Francs.ecrire(poste.reste()) + ".");
            }
        }
        return new EnumMap<>(Map.of(dto.type(), dto.montant()));
    }

    private static String code() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    // --- Annuler et rembourser ---

    /** Le paiement compte tant que la demande n'est pas acceptée. */
    public RecuDto demanderAnnulation(UUID id, String motif) {
        PaiementScolarite p = paiement(id);
        if (!p.compte()) {
            throw new RegleGestionException(p.estAnnule() ? "Ce paiement est déjà annulé." : "Ce paiement est déjà remboursé.");
        }
        if (p.getAnnulationDemandeeLe() != null) {
            throw new RegleGestionException("L'annulation de ce paiement est déjà demandée : elle attend la réponse de la direction.");
        }
        p.setAnnulationMotif(motif.trim());
        p.setAnnulationDemandeePar(auteur.utilisateur());
        p.setAnnulationDemandeeLe(LocalDateTime.now());
        auteur.tracer("DEMANDE_ANNULATION_PAIEMENT", "PaiementScolarite", id, resume(p), motif.trim());
        int attente = annulationsDemandees().size();
        notifications.signalerALaDirection("Reçus à annuler", attente == 1 ? "Une annulation de reçu attend votre réponse." : attente + " annulations de reçus attendent votre réponse.",
                RemiseScolariteService.A_DECIDER);
        return PresentationFrais.recu(p);
    }

    /** Le reçu garde son numéro, et la somme est de nouveau due. */
    public RecuDto accepterAnnulation(UUID id) {
        PaiementScolarite p = annulationDemandee(id);
        Utilisateur moi = auteur.utilisateur();
        // Sans encaisseur connu (paiement ancien), c'est la personne qui demande qui ne peut pas accepter.
        verifierAutrePersonne(p.getEncaissePar(), moi, "Vous avez encaissé ce paiement : une autre personne de la direction doit accepter son annulation.");
        if (p.getEncaissePar() == null) {
            verifierAutrePersonne(p.getAnnulationDemandeePar(), moi, "Vous avez demandé cette annulation : une autre personne de la direction doit l'accepter.");
        }
        p.setAnnulePar(moi);
        p.setAnnuleLe(LocalDateTime.now());
        caisses.apresRetrait(p);
        auteur.tracer("ANNULATION_PAIEMENT", "PaiementScolarite", id, resume(p), p.getAnnulationMotif());
        prevenir(p.getAnnulationDemandeePar(), "Reçu annulé", "Le reçu " + p.getNumeroRecu() + " est annulé.", p);
        return PresentationFrais.recu(p);
    }

    public RecuDto refuserAnnulation(UUID id) {
        PaiementScolarite p = annulationDemandee(id);
        prevenir(p.getAnnulationDemandeePar(), "Annulation refusée", "Le reçu " + p.getNumeroRecu() + " reste valable.", p);
        p.setAnnulationMotif(null);
        p.setAnnulationDemandeePar(null);
        p.setAnnulationDemandeeLe(null);
        auteur.tracer("REFUS_ANNULATION_PAIEMENT", "PaiementScolarite", id, resume(p), null);
        return PresentationFrais.recu(p);
    }

    /** Inscription refusée : la direction rend l'argent, ou décide de le garder. */
    public RecuDto rembourser(UUID id, RemboursementDto dto) {
        PaiementScolarite p = paiement(id);
        if (paiementRepository.aRembourser(TenantContext.get()).stream().noneMatch(x -> x.getId().equals(id))) {
            throw new RegleGestionException("Un remboursement se décide seulement quand l'inscription de l'élève est refusée.");
        }
        boolean rendu = dto.decision() == Remboursement.RENDU;
        if (rendu && dto.mode() == null) {
            throw new RegleGestionException("Indiquez comment l'argent est rendu.");
        }
        Utilisateur moi = auteur.utilisateur();
        verifierAutrePersonne(p.getEncaissePar(), moi, "Vous avez encaissé ce paiement : une autre personne de la direction doit en décider.");
        p.setRemboursement(dto.decision());
        p.setRemboursementMode(rendu ? dto.mode() : null);
        p.setRemboursementMotif(dto.motif().trim());
        p.setRemboursementPar(moi);
        p.setRemboursementLe(LocalDateTime.now());
        if (rendu && dto.mode() == ModePaiement.ESPECES) {
            caisses.apresRetrait(p);
        }
        auteur.tracer(rendu ? "PAIEMENT_REMBOURSE" : "PAIEMENT_GARDE", "PaiementScolarite", id, resume(p), (rendu ? dto.mode().libelle() + " : " : "") + dto.motif().trim());
        return PresentationFrais.recu(p);
    }

    @Transactional(readOnly = true)
    public ADeciderDto aDecider() {
        return new ADeciderDto(remises.demandees(), annulationsDemandees(), paiementRepository.aRembourser(TenantContext.get()).stream().map(PresentationFrais::recu).toList(), caisses.aControler());
    }

    private List<RecuDto> annulationsDemandees() {
        return paiementRepository.findByEtablissementIdAndAnnulationDemandeeLeIsNotNullAndAnnuleLeIsNullOrderByAnnulationDemandeeLe(TenantContext.get()).stream().map(PresentationFrais::recu).toList();
    }

    // --- Entente avec une famille ---

    /** Tranches propres à un élève, pour ce que sa famille doit de scolarité. Une liste vide rend celles de sa classe. */
    public SituationPaiementDto convenir(UUID inscriptionId, List<TrancheDto> tranches) {
        Inscription i = inscription(inscriptionId);
        convenueRepository.deleteByInscriptionId(inscriptionId);
        convenueRepository.flush();
        UUID eleveId = i.getEleve().getId();
        UUID anneeId = i.getAnneeScolaire().getId();
        if (!tranches.isEmpty()) {
            BigDecimal du = comptes.situation(eleveId, anneeId).postes().stream().filter(p -> p.type() == TypePaiement.TRANCHE_SCOLARITE).map(PosteDto::du).findFirst().orElse(BigDecimal.ZERO);
            TarifService.verifierTranches(tranches, du, i.getAnneeScolaire());
            convenueRepository.saveAllAndFlush(tranches.stream().map(t -> EcheanceEleve.builder().inscriptionId(inscriptionId).libelle(t.libelle().trim()).dateEcheance(t.dateEcheance())
                    .montant(t.montant()).build()).toList());
        }
        auteur.tracer("ECHEANCIER_CONVENU", "Inscription", inscriptionId, null, PresentationFrais.nom(i.getEleve()) + " : " + (tranches.isEmpty() ? "échéancier de la classe"
                : String.join(", ", tranches.stream().map(t -> Francs.ecrire(t.montant()) + " le " + t.dateEcheance().format(Francs.DATE)).toList())));
        return comptes.situation(eleveId, anneeId);
    }

    public SituationPaiementDto suspendreLesRappels(UUID inscriptionId, boolean suspendus) {
        Inscription i = inscription(inscriptionId);
        i.setRappelsPaiementSuspendus(suspendus);
        auteur.tracer("RAPPELS_ECHEANCE", "Inscription", inscriptionId, null, PresentationFrais.nom(i.getEleve()) + " : rappels " + (suspendus ? "suspendus" : "repris"));
        return comptes.situation(i.getEleve().getId(), i.getAnneeScolaire().getId());
    }

    // --- Outils ---

    private static void verifierAutrePersonne(Utilisateur exclu, Utilisateur moi, String message) {
        if (exclu != null && exclu.getId().equals(moi.getId())) {
            throw new RegleGestionException(message);
        }
    }

    private void prevenir(Utilisateur demandeur, String titre, String message, PaiementScolarite p) {
        if (demandeur != null && !demandeur.getId().equals(auteur.id())) {
            notifications.signaler(demandeur, titre, message, "/ecole/paiements-scolarite?eleve=" + p.getEleve().getId(), p.getId());
        }
    }

    private PaiementScolarite annulationDemandee(UUID id) {
        PaiementScolarite p = paiement(id);
        if (p.estAnnule() || p.getAnnulationDemandeeLe() == null) {
            throw new RegleGestionException("Aucune annulation n'est en attente pour ce paiement.");
        }
        return p;
    }

    private PaiementScolarite paiement(UUID id) {
        PaiementScolarite p = paiementRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Paiement scolarité", id));
        securityService.verifierMemeEtablissement(p.getEtablissementId());
        return p;
    }

    private Eleve eleve(UUID id) {
        Eleve eleve = eleveRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Élève", id));
        securityService.verifierMemeEtablissement(eleve.getEtablissementId());
        return eleve;
    }

    private Inscription inscription(UUID id) {
        Inscription i = inscriptionRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Inscription", id));
        securityService.verifierMemeEtablissement(i.getEtablissementId());
        return i;
    }

    private static String resume(PaiementScolarite p) {
        return p.getNumeroRecu() + ", " + Francs.ecrire(p.getMontant()) + (p.getMode() == null ? "" : ", " + p.getMode().libelle()) + ", " + PresentationFrais.nom(p.getEleve());
    }
}
