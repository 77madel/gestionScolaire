package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.EtatExemplaire;
import com.gestionscolaire.universite.model.Exemplaire;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.Ouvrage;
import com.gestionscolaire.universite.model.Pret;
import com.gestionscolaire.universite.model.ProfilLecteur;
import com.gestionscolaire.universite.model.Quitus;
import com.gestionscolaire.universite.model.ReglageBibliotheque;
import com.gestionscolaire.universite.model.Reservation;
import com.gestionscolaire.universite.model.StatutReservation;
import com.gestionscolaire.universite.repository.ExemplaireRepository;
import com.gestionscolaire.universite.repository.PretRepository;
import com.gestionscolaire.universite.repository.QuitusRepository;
import com.gestionscolaire.universite.repository.ReservationRepository;
import com.gestionscolaire.universite.service.LecteursBibliotheque.Lecteur;
import com.gestionscolaire.universite.web.BibliothequeDtos.LecteurCourtDto;
import com.gestionscolaire.universite.web.BibliothequeDtos.LecteurDto;
import com.gestionscolaire.universite.web.BibliothequeDtos.PretSaisieDto;
import com.gestionscolaire.universite.web.BibliothequeDtos.QuitusLecteurDto;
import com.gestionscolaire.universite.web.BibliothequeDtos.RetourDto;
import com.gestionscolaire.universite.web.BibliothequeDtos.SuiviBibliothequeDto;
import com.gestionscolaire.universite.web.DiplomeDtos.QuitusSaisieDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Prêts, retours, prolongations, rappels et quitus (EF-BIB-02 à 05). */
@Service
@RequiredArgsConstructor
@Transactional
public class PretService {

    private static final Limit DERNIERS = Limit.of(10);

    private final PretRepository pretRepository;
    private final ExemplaireRepository exemplaireRepository;
    private final ReservationRepository reservationRepository;
    private final QuitusRepository quitusRepository;
    private final ReservationService reservations;
    private final ReglageBibliothequeService reglageService;
    private final LecteursBibliotheque lecteurs;
    private final VueBibliotheque vue;
    private final DettesBibliotheque dettes;
    private final DiplomeService diplomeService;
    private final ModelesDiplome modelesDiplome;
    private final PlanningService planningService;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    // --- Lecture ---

    @Transactional(readOnly = true)
    public SuiviBibliothequeDto suivi() {
        UUID etablissement = TenantContext.get();
        return new SuiviBibliothequeDto(vue.prets(pretRepository.findByEtablissementIdAndRenduLeIsNullOrderByEcheance(etablissement), p -> null),
                vue.reservations(reservationRepository.findByEtablissementIdAndStatutInOrderByDemandeeLe(etablissement, VueBibliotheque.ACTIVES)));
    }

    @Transactional(readOnly = true)
    public List<LecteurCourtDto> rechercher(String texte) {
        return texte.isBlank() ? List.of() : lecteurs.rechercher(texte).stream().map(Lecteur::dto).toList();
    }

    @Transactional(readOnly = true)
    public LecteurDto lecteur(ProfilLecteur profil, UUID id) {
        return fiche(lecteurs.lecteur(profil, id));
    }

    @Transactional(readOnly = true)
    public LecteurDto moi() {
        return fiche(lecteurs.connecte());
    }

    private LecteurDto fiche(Lecteur l) {
        ReglageBibliotheque r = reglageService.reglage();
        return new LecteurDto(l.dto(), lecteurs.detail(l), empechement(l, r).orElse(null), r.quota(l.profil()),
                vue.prets(pretRepository.ouverts(l.id()), p -> refusProlongation(p, l, r).orElse(null)), vue.prets(pretRepository.rendus(l.id(), DERNIERS), p -> null),
                vue.reservations(reservationRepository.duLecteur(l.id(), VueBibliotheque.ACTIVES)), l.profil() == ProfilLecteur.ENSEIGNANT ? null
                : new QuitusLecteurDto(serviceQuitus().orElse(null), quitus(l).map(Quitus::getDonneLe).orElse(null)));
    }

    // --- Guichet ---

    public LecteurDto preter(PretSaisieDto dto) {
        contexte.verrouiller(ReservationService.VERROU);
        reservations.expirer();
        Lecteur l = lecteurs.lecteur(dto.profil(), dto.lecteurId());
        Exemplaire e = exemplaire(dto.code());
        if (e.getEtat() != EtatExemplaire.EN_SERVICE) {
            throw new RegleGestionException("L'exemplaire " + e.getCode() + (e.getEtat() == EtatExemplaire.PERDU ? " est noté perdu." : " est retiré du service."));
        }
        Ouvrage o = reservations.ouvrage(e.getOuvrageId());
        exiger(reservations.empechement(o));
        pretRepository.findByExemplaireIdInAndRenduLeIsNull(List.of(e.getId())).stream().findFirst().ifPresent(p -> {
            throw new RegleGestionException("L'exemplaire " + e.getCode() + " est déjà prêté à " + emprunteur(p).nom() + " : enregistrez d'abord son retour.");
        });
        Optional<Reservation> miseDeCote = reservationRepository.findByExemplaireIdAndStatut(e.getId(), StatutReservation.PRETE);
        if (miseDeCote.isPresent() && !l.id().equals(miseDeCote.get().getEleveId()) && !l.id().equals(miseDeCote.get().getEnseignantId())) {
            throw new RegleGestionException("L'exemplaire " + e.getCode() + " est mis de côté pour " + vue.reservations(List.of(miseDeCote.get())).get(0).lecteur().nom() + " jusqu'au "
                    + miseDeCote.get().getJusquAu().format(ControlePlanning.DATE) + ".");
        }
        if (reservations.aDeja(l, o.getId())) {
            throw new RegleGestionException(l.nom() + " a déjà un exemplaire de « " + o.getTitre() + " ».");
        }
        ReglageBibliotheque r = reglageService.reglage();
        exiger(empechement(l, r));
        pretRepository.saveAndFlush(Pret.builder().exemplaireId(e.getId()).eleveId(l.eleveId()).enseignantId(l.enseignantId()).sortiLe(LocalDateTime.now())
                .sortiParId(contexte.utilisateurId()).echeance(LocalDate.now().plusDays(r.duree(l.profil()))).build());
        reservationRepository.duLecteur(l.id(), VueBibliotheque.ACTIVES).stream().filter(x -> x.getOuvrageId().equals(o.getId())).forEach(x -> reservations.clore(x, StatutReservation.SERVIE));
        return fiche(l);
    }

    /** Un livre noté perdu et rapporté revient en service. */
    public RetourDto rendre(String code) {
        contexte.verrouiller(ReservationService.VERROU);
        Exemplaire e = exemplaire(code);
        Pret p = pretRepository.findByExemplaireIdInAndRenduLeIsNull(List.of(e.getId())).stream().findFirst()
                .orElseThrow(() -> new RegleGestionException("L'exemplaire " + e.getCode() + " n'est pas prêté."));
        fermer(p);
        if (e.getEtat() == EtatExemplaire.PERDU) {
            e.setEtat(EtatExemplaire.EN_SERVICE);
            exemplaireRepository.saveAndFlush(e);
        }
        return new RetourDto(vue.prets(List.of(p), x -> null).get(0), reservations.attribuer(e.getId()).map(r -> vue.reservations(List.of(r)).get(0)).orElse(null));
    }

    private void fermer(Pret p) {
        p.setRenduLe(LocalDateTime.now());
        p.setRenduParId(contexte.utilisateurId());
        pretRepository.saveAndFlush(p);
    }

    /** Le lecteur doit encore le livre : il le rapporte, le remplace ou le paie. */
    public LecteurDto noterPerdu(UUID id) {
        contexte.verrouiller(ReservationService.VERROU);
        Pret p = ouvert(id);
        if (p.getPerduLe() != null) {
            throw new RegleGestionException("Ce livre est déjà noté perdu.");
        }
        p.setPerduLe(LocalDateTime.now());
        pretRepository.saveAndFlush(p);
        Exemplaire e = exemplaireRepository.findById(p.getExemplaireId()).orElseThrow();
        e.setEtat(EtatExemplaire.PERDU);
        exemplaireRepository.saveAndFlush(e);
        Lecteur l = emprunteur(p);
        contexte.tracer("LIVRE_PERDU", "Pret", id, null, e.getCode() + ", " + l.nom() + " (" + l.matricule() + ")");
        lecteurs.prevenir(l, "Livre noté perdu", "« " + reservations.ouvrage(e.getOuvrageId()).getTitre() + " » est noté perdu : voyez la bibliothèque pour le rapporter, le remplacer ou le payer.");
        return fiche(l);
    }

    /** Livre perdu remplacé ou payé : le lecteur ne doit plus rien, l'exemplaire reste perdu. */
    public LecteurDto regler(UUID id, String observation) {
        contexte.verrouiller(ReservationService.VERROU);
        Pret p = ouvert(id);
        if (p.getPerduLe() == null) {
            throw new RegleGestionException("Notez d'abord ce livre perdu.");
        }
        p.setObservation(observation.trim());
        fermer(p);
        Lecteur l = emprunteur(p);
        contexte.tracer("LIVRE_PERDU_REGLE", "Pret", id, null, l.nom() + " (" + l.matricule() + ") ; " + p.getObservation());
        return fiche(l);
    }

    // --- Prolongation ---

    public LecteurDto prolonger(UUID id) {
        contexte.verrouiller(ReservationService.VERROU);
        return prolonger(ouvert(id));
    }

    public LecteurDto prolongerLeMien(UUID id) {
        contexte.verrouiller(ReservationService.VERROU);
        UUID moi = lecteurs.connecte().id();
        Pret p = ouvert(id);
        if (!moi.equals(p.getEleveId()) && !moi.equals(p.getEnseignantId())) {
            throw new ResourceNotFoundException("Prêt", id);
        }
        return prolonger(p);
    }

    private LecteurDto prolonger(Pret p) {
        Lecteur l = emprunteur(p);
        ReglageBibliotheque r = reglageService.reglage();
        exiger(refusProlongation(p, l, r));
        p.setEcheance(p.getEcheance().plusDays(r.duree(l.profil())));
        p.setProlongations(p.getProlongations() + 1);
        p.setRappeleLe(null);
        pretRepository.saveAndFlush(p);
        return fiche(l);
    }

    private Optional<String> refusProlongation(Pret p, Lecteur l, ReglageBibliotheque r) {
        if (p.getPerduLe() != null) {
            return Optional.of("Ce livre est noté perdu.");
        }
        if (enRetard(p)) {
            return Optional.of("Ce livre est en retard : il faut le rapporter.");
        }
        int maximum = r.prolongations(l.profil());
        if (p.getProlongations() >= maximum) {
            return Optional.of(maximum == 0 ? "Les prêts ne se prolongent pas." : "Ce prêt a déjà été prolongé " + p.getProlongations() + " fois, c'est le maximum.");
        }
        UUID ouvrage = exemplaireRepository.findById(p.getExemplaireId()).orElseThrow().getOuvrageId();
        if (!reservationRepository.findByOuvrageIdInAndStatutInOrderByDemandeeLe(List.of(ouvrage), Set.of(StatutReservation.EN_ATTENTE)).isEmpty()) {
            return Optional.of("Un autre lecteur attend ce livre.");
        }
        return lecteurs.empechement(l);
    }

    // --- Règles ---

    private Optional<String> empechement(Lecteur l, ReglageBibliotheque r) {
        List<Pret> prets = pretRepository.ouverts(l.id());
        return lecteurs.empechement(l).or(() -> quitus(l).map(q -> l.nom() + " a déjà reçu le quitus de la bibliothèque : retirez-le d'abord."))
                .or(() -> r.isRetardBloque() && prets.stream().anyMatch(PretService::enRetard) ? Optional.of(l.nom() + " a un livre en retard : il faut d'abord le rapporter.") : Optional.empty())
                .or(() -> prets.size() >= r.quota(l.profil()) ? Optional.of("Quota atteint : " + l.nom() + " a déjà " + prets.size() + " livre(s), le maximum est de "
                        + r.quota(l.profil()) + " pour un " + (l.profil() == ProfilLecteur.ETUDIANT ? "étudiant" : "enseignant") + ".") : Optional.empty());
    }

    private static boolean enRetard(Pret p) {
        return p.getEcheance().isBefore(LocalDate.now());
    }

    private static void exiger(Optional<String> empechement) {
        empechement.ifPresent(raison -> {
            throw new RegleGestionException(raison);
        });
    }

    private Exemplaire exemplaire(String code) {
        return exemplaireRepository.findByEtablissementIdAndCodeIgnoreCase(TenantContext.get(), code.trim())
                .orElseThrow(() -> new RegleGestionException("Aucun exemplaire ne porte le code « " + code.trim() + " »."));
    }

    private Pret ouvert(UUID id) {
        Pret p = pretRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Prêt", id));
        securityService.verifierMemeEtablissement(p.getEtablissementId());
        if (p.getRenduLe() != null) {
            throw new RegleGestionException("Ce livre est déjà rendu.");
        }
        return p;
    }

    private Lecteur emprunteur(Pret p) {
        return p.getEleveId() == null ? lecteurs.lecteur(ProfilLecteur.ENSEIGNANT, p.getEnseignantId()) : lecteurs.lecteur(ProfilLecteur.ETUDIANT, p.getEleveId());
    }

    // --- Quitus (EF-BIB-05) ---

    private Optional<String> serviceQuitus() {
        return modelesDiplome.reglage().quitus().stream().filter(DettesBibliotheque::estBibliotheque).findFirst();
    }

    /** Quitus donné pour la formation en cours. */
    private Optional<Quitus> quitus(Lecteur l) {
        return lecteurs.inscription(l).flatMap(i -> quitusRepository.findByFormationIdAndEleveIdIn(i.getFormationId(), List.of(l.id())).stream()
                .filter(q -> DettesBibliotheque.estBibliotheque(q.getService())).findFirst());
    }

    public LecteurDto noterQuitus(UUID eleveId, boolean donne) {
        Lecteur l = lecteurs.lecteur(ProfilLecteur.ETUDIANT, eleveId);
        InscriptionUniversitaire i = lecteurs.inscription(l).orElseThrow(() -> new RegleGestionException(l.nom() + " n'a pas d'inscription validée."));
        String service = serviceQuitus().orElseThrow(() -> new RegleGestionException("Les règles des diplômes ne demandent pas de quitus de la bibliothèque."));
        diplomeService.noterQuitus(new QuitusSaisieDto(List.of(i.getId()), service, donne));
        return fiche(l);
    }

    /** Attestation que le lecteur ne doit rien, pour un départ ou une autre université. */
    @Transactional(readOnly = true)
    public PlanningService.Document attestation(ProfilLecteur profil, UUID id) {
        Lecteur l = lecteurs.lecteur(profil, id);
        dettes.exigerAucune(id, l.nom());
        return DocumentFinance.document("quitus-bibliotheque-" + l.matricule().replaceAll("[^\\w-]", "_") + ".pdf", "Quitus de la bibliothèque", (document, page) -> {
            DocumentFinance.entete(page, planningService.etablissement(), "QUITUS DE LA BIBLIOTHÈQUE");
            page.espace(14);
            DocumentFinance.ligne(page, "Nom", l.nom());
            DocumentFinance.ligne(page, "Matricule", l.matricule());
            DocumentFinance.ligne(page, profil == ProfilLecteur.ETUDIANT ? "Formation" : "Qualité", lecteurs.detail(l));
            page.espace(12);
            page.paragraphe("La bibliothèque atteste que cette personne a rendu ou réglé tous les livres empruntés, et n'a plus de dette envers elle à la date du "
                    + LocalDate.now().format(ControlePlanning.DATE) + ".", 11);
            page.espace(30);
            page.paragraphe("Signature et cachet de la bibliothèque :", 10);
        });
    }

    // --- Rappels (EF-BIB-04) ---

    /** Un message avant l'échéance, puis un message par période de retard. Un lecteur sans compte reste à prévenir autrement. */
    public void rappeler() {
        contexte.verrouiller(ReservationService.VERROU);
        reservations.expirer();
        ReglageBibliotheque r = reglageService.reglage();
        LocalDate jour = LocalDate.now();
        List<Pret> prets = pretRepository.findByEtablissementIdAndRenduLeIsNullOrderByEcheance(TenantContext.get()).stream().filter(p -> p.getPerduLe() == null && aRappeler(p, r, jour)).toList();
        Map<UUID, Lecteur> noms = lecteurs.parId(prets.stream().map(Pret::getEleveId).toList(), prets.stream().map(Pret::getEnseignantId).toList());
        for (Pret p : prets) {
            String titre = reservations.ouvrage(exemplaireRepository.findById(p.getExemplaireId()).orElseThrow().getOuvrageId()).getTitre();
            String date = p.getEcheance().format(ControlePlanning.DATE);
            Lecteur l = noms.get(p.getEleveId() == null ? p.getEnseignantId() : p.getEleveId());
            boolean prevenu = l != null && (enRetard(p)
                    ? lecteurs.prevenir(l, "Livre en retard", "« " + titre + " » devait être rendu le " + date + "." + (r.isRetardBloque() ? " Vous ne pouvez plus emprunter avant de l'avoir rapporté." : ""))
                    : lecteurs.prevenir(l, "Livre à rendre bientôt", "« " + titre + " » est à rendre le " + date + "."));
            if (prevenu) {
                p.setRappeleLe(jour);
                pretRepository.save(p);
            }
        }
    }

    static boolean aRappeler(Pret p, ReglageBibliotheque r, LocalDate jour) {
        LocalDate dernier = p.getRappeleLe();
        if (!jour.isAfter(p.getEcheance())) {
            return dernier == null && !jour.isBefore(p.getEcheance().minusDays(r.getRappelAvantJours()));
        }
        return dernier == null || !dernier.isAfter(p.getEcheance()) || !jour.isBefore(dernier.plusDays(r.getRelanceJours()));
    }
}
