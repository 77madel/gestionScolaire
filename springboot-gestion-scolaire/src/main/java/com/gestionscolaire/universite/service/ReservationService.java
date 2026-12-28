package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.Diffusion;
import com.gestionscolaire.universite.model.EtatExemplaire;
import com.gestionscolaire.universite.model.Exemplaire;
import com.gestionscolaire.universite.model.Ouvrage;
import com.gestionscolaire.universite.model.Pret;
import com.gestionscolaire.universite.model.Reservation;
import com.gestionscolaire.universite.model.StatutReservation;
import com.gestionscolaire.universite.repository.ExemplaireRepository;
import com.gestionscolaire.universite.repository.OuvrageRepository;
import com.gestionscolaire.universite.repository.PretRepository;
import com.gestionscolaire.universite.repository.ReservationRepository;
import com.gestionscolaire.universite.service.LecteursBibliotheque.Lecteur;
import com.gestionscolaire.universite.web.BibliothequeDtos.OuvrageDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Attente des ouvrages dont tous les exemplaires sont sortis (EF-BIB-02). Un exemplaire qui se libère est mis de côté pour
 * le premier lecteur en attente ; s'il ne vient pas à temps, il passe au suivant.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class ReservationService {

    /** Prêts, retours et réservations d'une université passent un par un. */
    static final String VERROU = "bibliotheque";

    private final ReservationRepository reservationRepository;
    private final OuvrageRepository ouvrageRepository;
    private final ExemplaireRepository exemplaireRepository;
    private final PretRepository pretRepository;
    private final ReglageBibliothequeService reglageService;
    private final LecteursBibliotheque lecteurs;
    private final VueBibliotheque vue;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    Ouvrage ouvrage(UUID id) {
        Ouvrage o = ouvrageRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Ouvrage", id));
        securityService.verifierMemeEtablissement(o.getEtablissementId());
        return o;
    }

    /** Pourquoi cet ouvrage ne quitte pas la bibliothèque ; vide s'il s'emprunte. */
    Optional<String> empechement(Ouvrage o) {
        if (o.isArchive()) {
            return Optional.of("« " + o.getTitre() + " » n'est plus au catalogue.");
        }
        return o.isSurPlace() || vue.diffusion(o) != Diffusion.LIBRE ? Optional.of("« " + o.getTitre() + " » se consulte sur place et ne s'emprunte pas.") : Optional.empty();
    }

    public void reserverPourMoi(UUID ouvrageId) {
        reserver(lecteurs.connecte(), ouvrageId);
    }

    /** Pour un lecteur venu au guichet. */
    public void reserverPour(String matricule, UUID ouvrageId) {
        reserver(lecteurs.parMatricule(matricule), ouvrageId);
    }

    private void reserver(Lecteur l, UUID ouvrageId) {
        contexte.verrouiller(VERROU);
        expirer();
        Ouvrage o = ouvrage(ouvrageId);
        empechement(o).or(() -> lecteurs.empechement(l)).ifPresent(raison -> {
            throw new RegleGestionException(raison);
        });
        OuvrageDto etat = vue.ouvrages(List.of(o)).get(0);
        if (etat.exemplaires() == 0) {
            throw new RegleGestionException("Cet ouvrage n'a aucun exemplaire à prêter.");
        }
        if (etat.disponibles() > 0) {
            throw new RegleGestionException("Un exemplaire est disponible : il suffit de venir le prendre (cote " + o.getCote() + ").");
        }
        List<Reservation> siennes = reservationRepository.duLecteur(l.id(), VueBibliotheque.ACTIVES);
        if (siennes.stream().anyMatch(r -> r.getOuvrageId().equals(ouvrageId))) {
            throw new RegleGestionException("Cet ouvrage est déjà réservé pour ce lecteur.");
        }
        if (aDeja(l, ouvrageId)) {
            throw new RegleGestionException("Ce lecteur a déjà un exemplaire de cet ouvrage.");
        }
        int maximum = reglageService.reglage().getReservations();
        if (siennes.size() >= maximum) {
            throw new RegleGestionException(maximum == 0 ? "La bibliothèque ne prend pas de réservations." : "Réservations en cours : " + siennes.size() + ", le maximum est de " + maximum + ".");
        }
        reservationRepository.saveAndFlush(Reservation.builder().ouvrageId(ouvrageId).eleveId(l.eleveId()).enseignantId(l.enseignantId()).demandeeLe(LocalDateTime.now())
                .statut(StatutReservation.EN_ATTENTE).build());
    }

    boolean aDeja(Lecteur l, UUID ouvrageId) {
        List<UUID> siens = pretRepository.ouverts(l.id()).stream().map(Pret::getExemplaireId).toList();
        return exemplaireRepository.findAllById(siens).stream().anyMatch(e -> e.getOuvrageId().equals(ouvrageId));
    }

    public void annulerLaMienne(UUID id) {
        annuler(id, lecteurs.connecte());
    }

    public void annuler(UUID id) {
        annuler(id, null);
    }

    /** lecteur : la personne connectée ; absent quand la bibliothèque annule. */
    private void annuler(UUID id, Lecteur lecteur) {
        contexte.verrouiller(VERROU);
        Reservation r = reservationRepository.findById(id).filter(x -> lecteur == null || lecteur.id().equals(x.getEleveId()) || lecteur.id().equals(x.getEnseignantId()))
                .orElseThrow(() -> new ResourceNotFoundException("Réservation", id));
        securityService.verifierMemeEtablissement(r.getEtablissementId());
        if (!VueBibliotheque.ACTIVES.contains(r.getStatut())) {
            throw new RegleGestionException("Cette réservation est déjà terminée.");
        }
        clore(r, StatutReservation.ANNULEE);
        if (lecteur == null) {
            lecteurs.prevenir(lecteur(r), "Réservation annulée", "La bibliothèque a annulé votre réservation de « " + ouvrage(r.getOuvrageId()).getTitre() + " ».");
        }
    }

    /** Termine une réservation ; l'exemplaire mis de côté passe au lecteur suivant. */
    void clore(Reservation r, StatutReservation statut) {
        UUID exemplaire = r.getStatut() == StatutReservation.PRETE ? r.getExemplaireId() : null;
        r.setStatut(statut);
        reservationRepository.saveAndFlush(r);
        if (exemplaire != null) {
            attribuer(exemplaire);
        }
    }

    /** Met de côté un exemplaire libre pour le premier lecteur en attente. */
    Optional<Reservation> attribuer(UUID exemplaireId) {
        Exemplaire e = exemplaireRepository.findById(exemplaireId).orElseThrow();
        if (e.getEtat() != EtatExemplaire.EN_SERVICE || !pretRepository.findByExemplaireIdInAndRenduLeIsNull(List.of(exemplaireId)).isEmpty()
                || reservationRepository.findByExemplaireIdAndStatut(exemplaireId, StatutReservation.PRETE).isPresent()) {
            return Optional.empty();
        }
        Optional<Reservation> suivante = reservationRepository.findByOuvrageIdInAndStatutInOrderByDemandeeLe(List.of(e.getOuvrageId()), Set.of(StatutReservation.EN_ATTENTE)).stream().findFirst();
        suivante.ifPresent(r -> {
            r.setStatut(StatutReservation.PRETE);
            r.setExemplaireId(exemplaireId);
            r.setJusquAu(LocalDate.now().plusDays(reglageService.reglage().getMiseDeCoteJours()));
            reservationRepository.saveAndFlush(r);
            lecteurs.prevenir(lecteur(r), "Votre livre vous attend", "« " + ouvrage(r.getOuvrageId()).getTitre() + " » est mis de côté pour vous jusqu'au "
                    + r.getJusquAu().format(ControlePlanning.DATE) + ".");
        });
        return suivante;
    }

    /** Un exemplaire retiré ou perdu ne peut plus attendre son lecteur, qui garde son tour. */
    void liberer(UUID exemplaireId) {
        reservationRepository.findByExemplaireIdAndStatut(exemplaireId, StatutReservation.PRETE).ifPresent(r -> {
            r.setStatut(StatutReservation.EN_ATTENTE);
            r.setExemplaireId(null);
            r.setJusquAu(null);
            reservationRepository.saveAndFlush(r);
        });
    }

    /** Livres mis de côté que personne n'est venu prendre. */
    void expirer() {
        LocalDate jour = LocalDate.now();
        for (Reservation r : reservationRepository.findByEtablissementIdAndStatutInOrderByDemandeeLe(TenantContext.get(), Set.of(StatutReservation.PRETE))) {
            if (r.getJusquAu().isBefore(jour)) {
                clore(r, StatutReservation.EXPIREE);
                lecteurs.prevenir(lecteur(r), "Réservation expirée", "« " + ouvrage(r.getOuvrageId()).getTitre() + " » vous attendait jusqu'au " + r.getJusquAu().format(ControlePlanning.DATE) + ".");
            }
        }
    }

    private Lecteur lecteur(Reservation r) {
        return lecteurs.parId(r.getEleveId() == null ? List.of() : List.of(r.getEleveId()), r.getEnseignantId() == null ? List.of() : List.of(r.getEnseignantId())).values().iterator().next();
    }
}
