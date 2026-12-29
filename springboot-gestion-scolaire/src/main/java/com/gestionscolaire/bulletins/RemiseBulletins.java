package com.gestionscolaire.bulletins;

import com.gestionscolaire.dto.BulletinsDtos.*;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.frais.ComptesScolarite;
import com.gestionscolaire.frais.Francs;
import com.gestionscolaire.frais.PaiementEnregistre;
import com.gestionscolaire.messages.MessagesFamilles;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import com.gestionscolaire.pdf.PagePdf;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Remet les bulletins publiés aux familles (NOT-18 à NOT-22). Si l'école le veut, un bulletin attend le paiement des échéances dues le jour de sa
 * publication ; seuls la direction et la personne qui paie le savent (règles 21 à 27).
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class RemiseBulletins {

    private static final String PAGE_PARENT = "/espace-eleve/bulletins";

    private final BulletinRepository repository;
    private final DiffusionBulletinRepository diffusionRepository;
    private final MessageFamilleRepository messageRepository;
    private final TuteurRepository tuteurRepository;
    private final EleveTuteurRepository lienRepository;
    private final EtablissementRepository etablissementRepository;
    private final ReglageBulletinRepository reglageRepository;
    private final ComptesScolarite comptes;
    private final MessagesFamilles messages;
    private final ImpressionBulletins impression;
    private final AuteurCourant auteur;
    private final PlatformTransactionManager transactions;

    @Value("${app.frontend-url}")
    private String adresseDuSite;

    // --- Publication et retenue ---

    /** remplaces : par nouveau bulletin, la version qu'il corrige. Une correction ne reprend pas un bulletin déjà remis. */
    PublicationFaiteDto remettre(List<Bulletin> publies, Map<UUID, Bulletin> remplaces) {
        boolean retenue = reglageRepository.de(TenantContext.get()).isRetenueImpayes();
        int retenus = 0, sansResponsable = 0;
        for (Bulletin b : publies) {
            Bulletin ancien = remplaces.get(b.getId());
            BigDecimal du = !retenue || ancien != null && ancien.getEtatRemise() == EtatRemise.LIBERE ? BigDecimal.ZERO : du(b);
            if (du.signum() > 0) {
                b.setEtatRemise(EtatRemise.RETENU);
                b.setMontantDu(du);
                prevenirQuiPaie(b);
                retenus++;
            } else if (!liberer(b)) {
                sansResponsable++;
            }
        }
        return new PublicationFaiteDto(publies.size(), retenus, sansResponsable);
    }

    /** Ce qui était dû le jour de la publication et n'est toujours pas payé. */
    private BigDecimal du(Bulletin b) {
        return comptes.situation(b.getEleve().getId(), b.getPeriode().getAnneeScolaire().getId(), b.getPublieLe().toLocalDate()).exigible();
    }

    /** Vrai si au moins un responsable peut le recevoir. */
    private boolean liberer(Bulletin b) {
        b.setEtatRemise(EtatRemise.LIBERE);
        b.setLibereLe(LocalDateTime.now());
        b.setMontantDu(null);
        boolean prevenu = false;
        for (Tuteur t : tuteurRepository.findPourBulletins(b.getEleve().getId())) {
            prevenu |= envoyer(b, t);
        }
        return prevenu;
    }

    /** Un nouveau lien à chaque envoi ; l'ancien ne marche plus. */
    private boolean envoyer(Bulletin b, Tuteur t) {
        DiffusionBulletin d = diffusion(b, t);
        String jeton = LienBulletin.jeton();
        d.setJetonHash(LienBulletin.empreinte(jeton));
        d.setExpireLe(LocalDateTime.now().plusDays(reglageRepository.de(TenantContext.get()).getLienJours()));
        d.setCodeHash(null);
        d.setCodesEnvoyes(0);
        d.setCodeEssais(0);
        return messages.envoyer(new MessagesFamilles.Message(t, b.getEleve(), TypeMessageFamille.BULLETIN, "Bulletin de " + b.getEleve().getPrenom(),
                Map.of("enfant", enfant(b), "periode", b.getPeriode().getLibelle(), "lien", adresseDuSite.replaceAll("/+$", "") + "/#/bulletin/" + jeton), PAGE_PARENT, null, b.getId()));
    }

    private DiffusionBulletin diffusion(Bulletin b, Tuteur t) {
        return diffusionRepository.findByBulletinIdAndTuteurId(b.getId(), t.getId()).orElseGet(() -> diffusionRepository.save(DiffusionBulletin.builder().bulletin(b).tuteur(t).build()));
    }

    private void prevenirQuiPaie(Bulletin b) {
        payeurs(b).forEach(l -> messages.envoyer(new MessagesFamilles.Message(l.getTuteur(), b.getEleve(), TypeMessageFamille.BULLETIN_RETENU, "Bulletin de " + b.getEleve().getPrenom(),
                Map.of("enfant", enfant(b), "periode", b.getPeriode().getLibelle(), "montant", Francs.nombre(b.getMontantDu())), "/espace-eleve/frais", null, b.getId())));
    }

    /** Sans personne désignée pour payer, le responsable principal. */
    private List<EleveTuteur> payeurs(Bulletin b) {
        List<EleveTuteur> tous = lienRepository.findByEleveIdOrderByTuteurPrincipalDescId(b.getEleve().getId());
        List<EleveTuteur> payeurs = tous.stream().filter(l -> Boolean.TRUE.equals(l.getResponsablePaiement())).toList();
        return payeurs.isEmpty() ? tous.stream().limit(1).toList() : payeurs;
    }

    private static String enfant(Bulletin b) {
        return b.getEleve().getPrenom() + " " + b.getEleve().getNom().charAt(0) + ".";
    }

    /** Le paiement est déjà enregistré : un bulletin qui ne part pas tout de suite partira au prochain passage. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void suivreLePaiement(PaiementEnregistre p) {
        TenantContext.set(p.etablissementId());
        repository.findByEleveIdAndStatutAndEtatRemise(p.eleveId(), StatutBulletin.PUBLIE, EtatRemise.RETENU).forEach(this::revoir);
    }

    /** Remises accordées, tranches déplacées, retenue abandonnée par l'école : tout ce qui n'est pas un paiement. */
    @Scheduled(initialDelayString = "${app.messages.depart:PT1M}", fixedDelayString = "PT1H")
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void revoirLesRetenus() {
        TransactionTemplate chacune = new TransactionTemplate(transactions);
        chacune.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        for (UUID ecole : repository.ecolesAvecRetenus()) {
            TenantContext.set(ecole);
            try {
                chacune.executeWithoutResult(t -> repository.findByEtablissementIdAndStatutAndEtatRemiseOrderByPublieLeDesc(ecole, StatutBulletin.PUBLIE, EtatRemise.RETENU).forEach(this::revoir));
            } catch (RuntimeException e) {
                log.error("Bulletins retenus de l'école {}", ecole, e);
            } finally {
                TenantContext.clear();
            }
        }
    }

    private void revoir(Bulletin b) {
        BigDecimal du = reglageRepository.de(b.getEtablissementId()).isRetenueImpayes() ? du(b) : BigDecimal.ZERO;
        if (du.signum() > 0) {
            b.setMontantDu(du);
        } else {
            liberer(b);
            auteur.tracer("BULLETIN_LIBERE", "Bulletin", b.getId(), null, "Plus rien n'est dû");
        }
    }

    // --- Direction ---

    @Transactional(readOnly = true)
    public List<RetenuDto> retenus() {
        return repository.findByEtablissementIdAndStatutAndEtatRemiseOrderByPublieLeDesc(TenantContext.get(), StatutBulletin.PUBLIE, EtatRemise.RETENU).stream().map(b -> {
            Tuteur t = payeurs(b).stream().map(EleveTuteur::getTuteur).findFirst().orElse(null);
            return new RetenuDto(b.getId(), b.getEleve().getId(), nom(b.getEleve()), b.getClasse().getNom(), b.getPeriode().getLibelle(), b.getMontantDu(), b.getPublieLe(), t == null ? null : nom(t), t == null ? null : t.getTelephone());
        }).toList();
    }

    /** Exception de la direction, avec son motif (règle 23). */
    public void liberer(UUID id, String motif) {
        Bulletin b = trouver(id);
        if (b.getEtatRemise() != EtatRemise.RETENU) {
            throw new RegleGestionException("Ce bulletin n'est pas retenu.");
        }
        b.setExceptionPar(auteur.utilisateur());
        b.setExceptionMotif(motif.strip());
        String du = Francs.ecrire(b.getMontantDu());
        liberer(b);
        auteur.tracer("BULLETIN_LIBERE", "Bulletin", id, "retenu, " + du + " dus", motif.strip());
    }

    /** Où en est la remise, responsable par responsable (NOT-20). */
    @Transactional(readOnly = true)
    public List<EnvoiBulletinDto> envois(UUID classeId, UUID periodeId) {
        List<Bulletin> publies = publies(classeId, periodeId);
        if (publies.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = publies.stream().map(Bulletin::getId).toList();
        Map<String, DiffusionBulletin> diffusions = diffusionRepository.findByBulletinIdIn(ids).stream().collect(Collectors.toMap(d -> cle(d.getBulletin().getId(), d.getTuteur().getId()), d -> d));
        Map<String, MessageFamille> derniers = messageRepository.desBulletins(ids).stream().collect(Collectors.toMap(m -> cle(m.getBulletinId(), m.getTuteur().getId()), m -> m,
                (a, b) -> b.getCanal() == CanalMessageFamille.APPLICATION ? a : b));
        Map<UUID, List<Tuteur>> responsables = lienRepository.findByEleveIdIn(publies.stream().map(b -> b.getEleve().getId()).toList()).stream().filter(l -> Boolean.TRUE.equals(l.getRecoitBulletin()))
                .collect(Collectors.groupingBy(l -> l.getEleve().getId(), Collectors.mapping(EleveTuteur::getTuteur, Collectors.toList())));
        List<EnvoiBulletinDto> lignes = new ArrayList<>();
        for (Bulletin b : publies) {
            List<Tuteur> siens = responsables.getOrDefault(b.getEleve().getId(), List.of());
            if (siens.isEmpty()) {
                lignes.add(new EnvoiBulletinDto(b.getId(), nom(b.getEleve()), null, null, null, null, b.getEtatRemise() == EtatRemise.RETENU ? "RETENU" : "SANS_ADRESSE", "Aucun responsable ne reçoit les bulletins.", null));
            }
            siens.forEach(t -> lignes.add(envoi(b, t, diffusions.get(cle(b.getId(), t.getId())), derniers.get(cle(b.getId(), t.getId())))));
        }
        return lignes;
    }

    private static EnvoiBulletinDto envoi(Bulletin b, Tuteur t, DiffusionBulletin d, MessageFamille m) {
        String canal = m == null ? null : m.getCanal().name(), suivi, erreur = null;
        LocalDateTime le = null;
        if (b.getEtatRemise() == EtatRemise.RETENU) {
            suivi = "RETENU";
            canal = null;
        } else if (d != null && d.getConfirmeLe() != null) {
            suivi = "CONFIRME";
            le = d.getConfirmeLe();
        } else if (d != null && d.getPapierLe() != null) {
            suivi = "PAPIER";
            le = d.getPapierLe();
        } else if (d != null && d.getOuvertLe() != null) {
            suivi = "OUVERT";
            le = d.getOuvertLe();
        } else if (m == null) {
            suivi = "SANS_ADRESSE";
            erreur = (t.getTelephone() == null || t.getTelephone().isBlank()) && (t.getEmail() == null || t.getEmail().isBlank()) ? "Ni téléphone, ni e-mail." : null;
        } else {
            le = m.getEnvoyeLe() != null ? m.getEnvoyeLe() : m.getCreeLe();
            erreur = m.getErreur();
            suivi = switch (m.getStatut()) {
                case EN_ATTENTE -> "EN_ATTENTE";
                case ENVOYE -> "ENVOYE";
                case DELIVRE, LU -> "RECU";
                case ECHEC, PLAFOND -> "ECHEC";
                case ESSAI -> "ESSAI";
            };
        }
        return new EnvoiBulletinDto(b.getId(), nom(b.getEleve()), t.getId(), nom(t), t.getTelephone(), canal, suivi, erreur, le);
    }

    private static String cle(UUID bulletin, UUID tuteur) {
        return bulletin + "/" + tuteur;
    }

    /** Aux responsables que rien n'a touché. Rend le nombre de messages repartis. */
    public int relancer(UUID classeId, UUID periodeId) {
        Set<String> aRefaire = envois(classeId, periodeId).stream().filter(e -> e.tuteurId() != null && Set.of("ECHEC", "SANS_ADRESSE").contains(e.suivi())).map(e -> cle(e.bulletinId(), e.tuteurId())).collect(Collectors.toSet());
        int repartis = 0;
        for (Bulletin b : publies(classeId, periodeId)) {
            for (Tuteur t : tuteurRepository.findPourBulletins(b.getEleve().getId())) {
                if (aRefaire.contains(cle(b.getId(), t.getId())) && envoyer(b, t)) {
                    repartis++;
                }
            }
        }
        if (repartis == 0) {
            throw new RegleGestionException("Aucun message à renvoyer : personne d'autre ne peut être joint. Vérifiez les numéros, ou remettez le bulletin sur papier.");
        }
        return repartis;
    }

    /** Remis en main propre contre signature. */
    public void remisSurPapier(RemisePapierDto dto) {
        for (UUID id : dto.bulletins()) {
            Bulletin b = trouver(id);
            if (!b.estRemis()) {
                throw new RegleGestionException("Le bulletin de " + b.getEleve().getPrenom() + " ne peut pas être remis : il est retenu, ou n'est pas publié.");
            }
            List<Tuteur> responsables = tuteurRepository.findPourBulletins(b.getEleve().getId());
            if (responsables.isEmpty()) {
                throw new RegleGestionException(b.getEleve().getPrenom() + " n'a pas de responsable qui reçoit les bulletins. Ajoutez-le d'abord dans sa fiche.");
            }
            responsables.forEach(t -> {
                DiffusionBulletin d = diffusion(b, t);
                if (d.getPapierLe() == null) {
                    d.setPapierLe(LocalDateTime.now());
                    d.setPapierPar(auteur.utilisateur());
                }
            });
            auteur.tracer("BULLETIN_REMIS", "Bulletin", id, null, "Remis sur papier");
        }
    }

    /** Feuille d'émargement de ceux que le message n'a pas touchés ; tous : la classe entière. */
    @Transactional(readOnly = true)
    public byte[] emargement(UUID classeId, UUID periodeId, boolean tous) {
        Map<UUID, List<EnvoiBulletinDto>> parBulletin = envois(classeId, periodeId).stream().filter(e -> !e.suivi().equals("RETENU")).collect(Collectors.groupingBy(EnvoiBulletinDto::bulletinId, LinkedHashMap::new, Collectors.toList()));
        List<List<EnvoiBulletinDto>> lignes = parBulletin.values().stream().filter(l -> tous || l.stream().noneMatch(e -> Set.of("CONFIRME", "OUVERT", "RECU", "PAPIER").contains(e.suivi()))).toList();
        if (lignes.isEmpty()) {
            throw new RegleGestionException("Personne à lister : ces bulletins ont tous été reçus, ou aucun n'est à remettre.");
        }
        Bulletin un = trouver(parBulletin.keySet().iterator().next());
        String ecole = etablissementRepository.findById(TenantContext.get()).orElseThrow().getNom();
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            try (PagePdf page = new PagePdf(document, PDRectangle.A4, ecole + ", édité le " + Francs.DATE.format(LocalDate.now()))) {
                page.texte(ecole, PDType1Font.HELVETICA_BOLD, 12);
                page.espace(6);
                page.texte("Remise des bulletins contre signature", PDType1Font.HELVETICA_BOLD, 15);
                page.texte(un.getClasse().getNom() + ", " + un.getPeriode().getLibelle(), PDType1Font.HELVETICA, 11);
                page.espace(8);
                float[] largeurs = {24, 150, 140, 64, 145};
                List<String> titres = List.of("N°", "Élève", "Responsable", "Date", "Signature");
                page.rangee(largeurs, PDType1Font.HELVETICA_BOLD, 10, true, titres);
                int n = 0;
                for (List<EnvoiBulletinDto> l : lignes) {
                    if (page.reserver(28)) {
                        page.rangee(largeurs, PDType1Font.HELVETICA_BOLD, 10, true, titres);
                    }
                    EnvoiBulletinDto premier = l.get(0);
                    page.rangeeHaute(largeurs, PDType1Font.HELVETICA, 9.5f, List.of(List.of(String.valueOf(++n)), List.of(premier.eleve()),
                            premier.responsable() == null ? List.of("") : List.of(premier.responsable(), premier.telephone() == null ? "" : premier.telephone()), List.of(""), List.of("")), 11);
                }
            }
            document.save(sortie);
            return sortie.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Liste impossible à écrire", e);
        }
    }

    private List<Bulletin> publies(UUID classeId, UUID periodeId) {
        return repository.deLaClasse(classeId, periodeId, TenantContext.get()).stream().filter(b -> b.getStatut() == StatutBulletin.PUBLIE).toList();
    }

    // --- Espace de la famille ---

    /** L'élève ne voit rien d'un bulletin retenu ; un parent voit qu'il attend, et seul celui qui paie voit combien. */
    @Transactional(readOnly = true)
    public List<BulletinFamilleDto> deLaFamille(UUID eleveId) {
        Utilisateur moi = auteur.utilisateur();
        EleveTuteur lien = lien(eleveId, moi);
        List<BulletinFamilleDto> liste = new ArrayList<>();
        for (Bulletin b : repository.findByEleveIdAndStatutOrderByPublieLeDesc(eleveId, StatutBulletin.PUBLIE)) {
            String periode = b.getPeriode().getLibelle(), annee = b.getPeriode().getAnneeScolaire().getLibelle();
            if (b.estRemis()) {
                LocalDateTime confirme = lien == null ? null : diffusionRepository.findByBulletinIdAndTuteurId(b.getId(), lien.getTuteur().getId()).map(DiffusionBulletin::getConfirmeLe).orElse(null);
                liste.add(new BulletinFamilleDto(b.getId(), periode, annee, true, impression.bareme(b), b.getMoyenneGenerale(), b.getMoyenneAnnuelle(), impression.rangVisible(b) ? b.getRang() : null, b.getDecisionConseil(), b.getVersion(),
                        b.getPublieLe(), null, confirme));
            } else if (lien != null) {
                boolean paie = payeurs(b).stream().anyMatch(l -> l.getId().equals(lien.getId()));
                liste.add(new BulletinFamilleDto(b.getId(), periode, annee, false, impression.bareme(b), null, null, null, null, b.getVersion(), b.getPublieLe(), paie ? b.getMontantDu() : null, null));
            }
        }
        return liste;
    }

    private EleveTuteur lien(UUID eleveId, Utilisateur moi) {
        return moi.getRole() != Role.PARENT ? null : lienRepository.findByTuteurUtilisateurId(moi.getId()).stream().filter(l -> l.getEleve().getId().equals(eleveId)).findFirst().orElse(null);
    }

    public byte[] pdfDeLaFamille(UUID eleveId, UUID id) {
        Bulletin b = remis(eleveId, id);
        EleveTuteur lien = lien(eleveId, auteur.utilisateur());
        if (lien != null) {
            DiffusionBulletin d = diffusion(b, lien.getTuteur());
            d.setOuvertLe(d.getOuvertLe() == null ? LocalDateTime.now() : d.getOuvertLe());
        }
        return impression.copie(b);
    }

    public void confirmer(UUID eleveId, UUID id) {
        Bulletin b = remis(eleveId, id);
        EleveTuteur lien = lien(eleveId, auteur.utilisateur());
        if (lien == null) {
            throw new RegleGestionException("La réception est confirmée par un parent.");
        }
        confirmer(diffusion(b, lien.getTuteur()));
    }

    static void confirmer(DiffusionBulletin d) {
        LocalDateTime maintenant = LocalDateTime.now();
        d.setOuvertLe(d.getOuvertLe() == null ? maintenant : d.getOuvertLe());
        d.setConfirmeLe(d.getConfirmeLe() == null ? maintenant : d.getConfirmeLe());
    }

    private Bulletin remis(UUID eleveId, UUID id) {
        return repository.findById(id).filter(b -> b.getEleve().getId().equals(eleveId) && b.estRemis()).orElseThrow(() -> new ResourceNotFoundException("Bulletin", id));
    }

    private Bulletin trouver(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Bulletin", id));
    }

    private static String nom(Eleve e) {
        return e.getPrenom() + " " + e.getNom();
    }

    private static String nom(Tuteur t) {
        return t.getPrenom() + " " + t.getNom();
    }
}
