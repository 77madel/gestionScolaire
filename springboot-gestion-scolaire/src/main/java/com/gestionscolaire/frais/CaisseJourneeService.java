package com.gestionscolaire.frais;

import com.gestionscolaire.dto.FraisDtos.*;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.CaisseJournee;
import com.gestionscolaire.model.PaiementScolarite;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.ModePaiement;
import com.gestionscolaire.model.enums.StatutCaisse;
import com.gestionscolaire.acces.DroitEcole;
import com.gestionscolaire.acces.DroitsEcole;
import com.gestionscolaire.repository.CaisseJourneeRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.PaiementScolariteRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.service.NotificationInterneService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/** La caisse s'ouvre avec les premières espèces du jour, se compte par qui l'a tenue, et se contrôle par une autre personne (FRA-06). */
@Service
@RequiredArgsConstructor
@Transactional
public class CaisseJourneeService {

    private static final String MA_CAISSE = "/ecole/paiements-scolarite?onglet=ma-caisse";
    private static final String CONTROLE = "/ecole/paiements-scolarite?onglet=caisses";
    private static final int JOURS_RECENTS = 15;
    private static final int PERIODE_MAX_JOURS = 366;

    private final CaisseJourneeRepository caisseRepository;
    private final PaiementScolariteRepository paiementRepository;
    private final EtablissementRepository etablissementRepository;
    private final ReglageFraisService reglageService;
    private final DroitsEcole droits;
    private final NotificationInterneService notifications;
    private final SecurityService securityService;
    private final AuteurCourant auteur;

    // --- Qui encaisse ---

    @Transactional(readOnly = true)
    public MaCaisseDto mienne() {
        UUID moi = auteur.id();
        LocalDate jour = LocalDate.now();
        List<CaisseDto> recentes = presenter(caisseRepository.findByCaissierIdAndJourGreaterThanEqualOrderByJourDesc(moi, jour.minusDays(JOURS_RECENTS)));
        List<TotalModeDto> autres = paiementRepository.findByEncaisseParIdAndDatePaiementOrderByNumeroRecuDesc(moi, jour).stream()
                .filter(p -> p.compte() && p.getMode() != null && p.getMode() != ModePaiement.ESPECES).collect(Collectors.groupingBy(PaiementScolarite::getMode, TreeMap::new, Collectors.toList()))
                .entrySet().stream().map(e -> new TotalModeDto(e.getKey(), e.getValue().size(), CompteScolarite.somme(e.getValue().stream().map(PaiementScolarite::getMontant)))).toList();
        return new MaCaisseDto(jour, recentes.stream().filter(c -> c.jour().equals(jour)).findFirst().orElse(null), autres,
                presenter(caisseRepository.findByCaissierIdAndStatutAndJourBeforeOrderByJour(moi, StatutCaisse.OUVERTE, jour)), recentes.stream().filter(c -> !c.jour().equals(jour)).toList());
    }

    /** Caisse du jour où entrent des espèces. */
    CaisseJournee pourEspeces(Utilisateur caissier) {
        LocalDate jour = LocalDate.now();
        if (reglageService.courant().isComptageExige()) {
            caisseRepository.findByCaissierIdAndStatutAndJourBeforeOrderByJour(caissier.getId(), StatutCaisse.OUVERTE, jour).stream().findFirst().ifPresent(c -> {
                throw new RegleGestionException("Comptez d'abord votre caisse du " + c.getJour().format(Francs.DATE) + " dans « Ma caisse ».");
            });
        }
        CaisseJournee caisse = caisseRepository.findByCaissierIdAndJour(caissier.getId(), jour).map(c -> verrouiller(c.getId()))
                .orElseGet(() -> caisseRepository.saveAndFlush(CaisseJournee.builder().caissier(caissier).jour(jour).statut(StatutCaisse.OUVERTE).build()));
        if (caisse.getStatut() == StatutCaisse.COMPTEE) {
            throw new RegleGestionException("Votre caisse du jour est déjà comptée. Reprenez-la dans « Ma caisse » pour encaisser encore des espèces.");
        }
        if (caisse.getStatut() == StatutCaisse.VALIDEE) {
            throw new RegleGestionException("Votre caisse du jour est déjà contrôlée : plus aucune espèce n'y entre aujourd'hui.");
        }
        return caisse;
    }

    /** Espèces reçues sans réseau un jour donné. Une caisse déjà contrôlée ne change plus : elles entrent alors dans celle d'aujourd'hui. */
    CaisseJournee pourEspecesDeja(Utilisateur caissier, LocalDate jour, String recu) {
        CaisseJournee caisse = caisseRepository.findByCaissierIdAndJour(caissier.getId(), jour).map(c -> verrouiller(c.getId()))
                .orElseGet(() -> caisseRepository.saveAndFlush(CaisseJournee.builder().caissier(caissier).jour(jour).statut(StatutCaisse.OUVERTE).build()));
        if (caisse.getStatut() == StatutCaisse.VALIDEE) {
            if (jour.equals(LocalDate.now())) {
                throw new RegleGestionException("La caisse du jour est déjà contrôlée : reprenez ce reçu demain.");
            }
            return pourEspecesDeja(caissier, LocalDate.now(), recu);
        }
        if (caisse.getStatut() == StatutCaisse.COMPTEE) {
            rouvrir(caisse, "Le reçu " + recu + ", donné sans internet, est arrivé : recomptez.");
        }
        return caisse;
    }

    /** Un reçu annulé ou rendu change le total attendu : une caisse déjà comptée se recompte. Une caisse contrôlée ne change plus. */
    void apresRetrait(PaiementScolarite paiement) {
        if (paiement.getCaisse() == null) {
            return;
        }
        CaisseJournee caisse = verrouiller(paiement.getCaisse().getId());
        if (caisse.getStatut() == StatutCaisse.COMPTEE) {
            rouvrir(caisse, "Le reçu " + paiement.getNumeroRecu() + " a été retiré : recomptez.");
        }
    }

    public CaisseDto compter(UUID id, ComptageDto dto) {
        CaisseJournee caisse = laMienne(id);
        if (caisse.getStatut() != StatutCaisse.OUVERTE) {
            throw new RegleGestionException("Cette caisse est déjà comptée.");
        }
        var attendu = PresentationFrais.especes(paiementRepository.findByCaisseIdInOrderByNumeroRecu(List.of(id)));
        String justification = dto.justification() == null || dto.justification().isBlank() ? null : dto.justification().trim();
        if (dto.compte().compareTo(attendu) != 0 && justification == null) {
            throw new RegleGestionException("La caisse devrait contenir " + Francs.ecrire(attendu) + ", soit un écart de " + Francs.ecrire(dto.compte().subtract(attendu))
                    + ". Recomptez, ou expliquez l'écart.");
        }
        caisse.setAttendu(attendu);
        caisse.setCompte(dto.compte());
        caisse.setJustification(justification);
        caisse.setCompteeLe(LocalDateTime.now());
        caisse.setStatut(StatutCaisse.COMPTEE);
        caisse.setMotifRenvoi(null);
        String texte = "attendu " + Francs.ecrire(attendu) + ", compté " + Francs.ecrire(dto.compte()) + (justification == null ? "" : " ; " + justification);
        auteur.tracer("CAISSE_COMPTEE", "CaisseJournee", id, null, texte);
        int attente = caisseRepository.findByEtablissementIdAndStatutOrderByJour(TenantContext.get(), StatutCaisse.COMPTEE).size();
        notifications.signalerALaDirection("Caisses à contrôler", attente == 1 ? "Une caisse comptée attend un contrôle." : attente + " caisses comptées attendent un contrôle.", CONTROLE);
        return presenter(List.of(caisse)).get(0);
    }

    /** Pour encaisser encore, ou corriger le comptage, tant que personne ne l'a contrôlé. */
    public CaisseDto reprendre(UUID id) {
        CaisseJournee caisse = laMienne(id);
        if (caisse.getStatut() != StatutCaisse.COMPTEE) {
            throw new RegleGestionException(caisse.getStatut() == StatutCaisse.VALIDEE ? "Cette caisse est contrôlée : elle ne change plus." : "Cette caisse n'est pas encore comptée.");
        }
        rouvrir(caisse, null);
        auteur.tracer("CAISSE_REPRISE", "CaisseJournee", id, null, null);
        return presenter(List.of(caisse)).get(0);
    }

    /** En fin de journée, chacun est averti s'il n'a pas compté (AUT-11). */
    public void rappelerLeComptage() {
        caisseRepository.findByEtablissementIdAndStatutOrderByJour(TenantContext.get(), StatutCaisse.OUVERTE).forEach(c -> notifications.signaler(c.getCaissier(), "Caisse à compter",
                "Comptez votre caisse du " + c.getJour().format(Francs.DATE) + " : " + Francs.ecrire(presenter(List.of(c)).get(0).attendu()) + " attendus.", MA_CAISSE, c.getId()));
    }

    // --- Qui contrôle ---

    @Transactional(readOnly = true)
    public List<CaisseDto> lister(LocalDate debut, LocalDate fin) {
        verifierPeriode(debut, fin);
        // Ce qui attend un contrôle est toujours là, même d'avant la période.
        Map<UUID, CaisseJournee> toutes = new LinkedHashMap<>();
        caisseRepository.findByEtablissementIdAndStatutOrderByJour(TenantContext.get(), StatutCaisse.COMPTEE).forEach(c -> toutes.put(c.getId(), c));
        caisseRepository.findByEtablissementIdAndJourBetweenOrderByJourDesc(TenantContext.get(), debut, fin).forEach(c -> toutes.putIfAbsent(c.getId(), c));
        return presenter(toutes.values());
    }

    @Transactional(readOnly = true)
    public List<CaisseDto> aControler() {
        return presenter(caisseRepository.findByEtablissementIdAndStatutOrderByJour(TenantContext.get(), StatutCaisse.COMPTEE));
    }

    static void verifierPeriode(LocalDate debut, LocalDate fin) {
        if (fin.isBefore(debut) || debut.plusDays(PERIODE_MAX_JOURS).isBefore(fin)) {
            throw new RegleGestionException("Choisissez une période d'un an au plus, la fin après le début.");
        }
    }

    public CaisseDto valider(UUID id) {
        CaisseJournee caisse = aControler(id);
        caisse.setStatut(StatutCaisse.VALIDEE);
        caisse.setValideePar(auteur.utilisateur());
        caisse.setValideeLe(LocalDateTime.now());
        auteur.tracer("CAISSE_VALIDEE", "CaisseJournee", id, null, "compté " + Francs.ecrire(caisse.getCompte()) + ", écart " + Francs.ecrire(caisse.getCompte().subtract(caisse.getAttendu())));
        return presenter(List.of(caisse)).get(0);
    }

    public CaisseDto renvoyer(UUID id, String motif) {
        CaisseJournee caisse = aControler(id);
        rouvrir(caisse, motif.trim());
        auteur.tracer("CAISSE_RENVOYEE", "CaisseJournee", id, null, motif.trim());
        notifications.signaler(caisse.getCaissier(), "Caisse à recompter", "Votre caisse du " + caisse.getJour().format(Francs.DATE) + " est à recompter : " + motif.trim(), MA_CAISSE, id);
        return presenter(List.of(caisse)).get(0);
    }

    @Transactional(readOnly = true)
    public CaisseDetailDto detail(UUID id) {
        CaisseJournee caisse = accessible(id);
        List<PaiementScolarite> recus = paiementRepository.findByCaisseIdInOrderByNumeroRecu(List.of(id));
        return new CaisseDetailDto(PresentationFrais.caisse(caisse, recus), recus.stream().map(PresentationFrais::recu).toList());
    }

    @Transactional(readOnly = true)
    public byte[] etat(UUID id) {
        return DocumentsFrais.caisse(etablissementRepository.findById(TenantContext.get()).orElseThrow(), detail(id));
    }

    // --- Outils ---

    private static void rouvrir(CaisseJournee caisse, String motif) {
        caisse.setStatut(StatutCaisse.OUVERTE);
        caisse.setAttendu(null);
        caisse.setCompte(null);
        caisse.setJustification(null);
        caisse.setCompteeLe(null);
        caisse.setMotifRenvoi(motif);
    }

    private CaisseJournee aControler(UUID id) {
        CaisseJournee caisse = verrouiller(id);
        if (caisse.getStatut() != StatutCaisse.COMPTEE) {
            throw new RegleGestionException(caisse.getStatut() == StatutCaisse.VALIDEE ? "Cette caisse est déjà contrôlée." : "Cette caisse n'est pas encore comptée.");
        }
        if (caisse.getCaissier().getId().equals(auteur.id())) {
            throw new RegleGestionException("C'est votre caisse : une autre personne doit la contrôler.");
        }
        return caisse;
    }

    private CaisseJournee laMienne(UUID id) {
        CaisseJournee caisse = verrouiller(id);
        if (!caisse.getCaissier().getId().equals(auteur.id())) {
            throw new ResourceNotFoundException("Caisse", id);
        }
        return caisse;
    }

    /** La sienne, ou toutes pour qui contrôle. */
    private CaisseJournee accessible(UUID id) {
        CaisseJournee caisse = caisseRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Caisse", id));
        securityService.verifierMemeEtablissement(caisse.getEtablissementId());
        Utilisateur moi = auteur.utilisateur();
        if (!caisse.getCaissier().getId().equals(moi.getId()) && !droits.de(moi).contains(DroitEcole.CAISSES_CONTROLER)) {
            throw new ResourceNotFoundException("Caisse", id);
        }
        return caisse;
    }

    private CaisseJournee verrouiller(UUID id) {
        CaisseJournee caisse = caisseRepository.verrouiller(id).orElseThrow(() -> new ResourceNotFoundException("Caisse", id));
        securityService.verifierMemeEtablissement(caisse.getEtablissementId());
        return caisse;
    }

    private List<CaisseDto> presenter(Collection<CaisseJournee> caisses) {
        Map<UUID, List<PaiementScolarite>> recus = paiementRepository.findByCaisseIdInOrderByNumeroRecu(caisses.stream().map(CaisseJournee::getId).toList()).stream()
                .collect(Collectors.groupingBy(p -> p.getCaisse().getId()));
        return caisses.stream().map(c -> PresentationFrais.caisse(c, recus.getOrDefault(c.getId(), List.of()))).toList();
    }
}
