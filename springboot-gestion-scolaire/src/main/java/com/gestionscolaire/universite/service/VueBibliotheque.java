package com.gestionscolaire.universite.service;

import com.gestionscolaire.universite.model.Droit;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.universite.model.Diffusion;
import com.gestionscolaire.universite.model.EtatExemplaire;
import com.gestionscolaire.universite.model.Exemplaire;
import com.gestionscolaire.universite.model.Memoire;
import com.gestionscolaire.universite.model.Ouvrage;
import com.gestionscolaire.universite.model.Pret;
import com.gestionscolaire.universite.model.Reservation;
import com.gestionscolaire.universite.model.StatutReservation;
import com.gestionscolaire.universite.repository.ExemplaireRepository;
import com.gestionscolaire.universite.repository.MemoireRepository;
import com.gestionscolaire.universite.repository.OuvrageRepository;
import com.gestionscolaire.universite.repository.PretRepository;
import com.gestionscolaire.universite.repository.ReservationRepository;
import com.gestionscolaire.universite.service.LecteursBibliotheque.Lecteur;
import com.gestionscolaire.universite.web.BibliothequeDtos.OuvrageDto;
import com.gestionscolaire.universite.web.BibliothequeDtos.PretDto;
import com.gestionscolaire.universite.web.BibliothequeDtos.ReservationDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Présente le catalogue, les prêts et les réservations. La disponibilité se calcule à chaque lecture (EF-BIB-02). */
@Component
@RequiredArgsConstructor
class VueBibliotheque {

    static final Set<StatutReservation> ACTIVES = Set.of(StatutReservation.EN_ATTENTE, StatutReservation.PRETE);

    private final OuvrageRepository ouvrageRepository;
    private final ExemplaireRepository exemplaireRepository;
    private final PretRepository pretRepository;
    private final ReservationRepository reservationRepository;
    private final MemoireRepository memoireRepository;
    private final LecteursBibliotheque lecteurs;
    private final ContexteUniversite contexte;

    /** Personnes qui tiennent la bibliothèque. */
    boolean personnel() {
        Utilisateur u = contexte.utilisateur();
        return u != null && u.getRole() == Role.BIBLIOTHECAIRE || contexte.peut(Droit.BIBLIOTHEQUE_GERER);
    }

    Diffusion diffusion(Ouvrage o) {
        return o.getMemoireId() == null ? o.getDiffusion() : memoireRepository.findById(o.getMemoireId()).orElseThrow().getDiffusion();
    }

    /** Un document confidentiel ne se télécharge jamais ; un document réservé à la lecture sur place s'ouvre au poste de la bibliothèque (EF-BIB-06). */
    static boolean telechargeable(Diffusion diffusion, boolean personnel) {
        return diffusion == Diffusion.LIBRE || diffusion == Diffusion.SUR_PLACE && personnel;
    }

    List<OuvrageDto> ouvrages(List<Ouvrage> ouvrages) {
        List<UUID> ids = ouvrages.stream().map(Ouvrage::getId).toList();
        Map<UUID, List<Exemplaire>> exemplaires = exemplaireRepository.findByOuvrageIdInOrderByCode(ids).stream().filter(e -> e.getEtat() == EtatExemplaire.EN_SERVICE)
                .collect(Collectors.groupingBy(Exemplaire::getOuvrageId));
        Map<UUID, Pret> prets = pretRepository.findByExemplaireIdInAndRenduLeIsNull(exemplaires.values().stream().flatMap(List::stream).map(Exemplaire::getId).toList()).stream()
                .collect(Collectors.toMap(Pret::getExemplaireId, Function.identity()));
        Map<UUID, List<Reservation>> reservations = reservationRepository.findByOuvrageIdInAndStatutInOrderByDemandeeLe(ids, ACTIVES).stream()
                .collect(Collectors.groupingBy(Reservation::getOuvrageId));
        Map<UUID, Diffusion> accords = memoireRepository.findAllById(ouvrages.stream().map(Ouvrage::getMemoireId).filter(Objects::nonNull).toList()).stream()
                .collect(Collectors.toMap(Memoire::getId, Memoire::getDiffusion));
        boolean personnel = personnel();
        return ouvrages.stream().map(o -> {
            List<Exemplaire> siens = exemplaires.getOrDefault(o.getId(), List.of());
            List<Reservation> demandes = reservations.getOrDefault(o.getId(), List.of());
            Set<UUID> misDeCote = demandes.stream().filter(r -> r.getStatut() == StatutReservation.PRETE).map(Reservation::getExemplaireId).collect(Collectors.toSet());
            int disponibles = (int) siens.stream().filter(e -> !prets.containsKey(e.getId()) && !misDeCote.contains(e.getId())).count();
            LocalDate retour = disponibles > 0 ? null : siens.stream().map(e -> prets.get(e.getId())).filter(Objects::nonNull).map(Pret::getEcheance)
                    .filter(d -> !d.isBefore(LocalDate.now())).min(LocalDate::compareTo).orElse(null);
            Diffusion diffusion = o.getMemoireId() == null ? o.getDiffusion() : accords.get(o.getMemoireId());
            boolean soutenu = o.getMemoireId() != null;
            boolean montrer = personnel || diffusion != Diffusion.CONFIDENTIEL;
            return new OuvrageDto(o.getId(), o.getGenre(), o.getTitre(), o.getAuteurs(), o.getSujets(), o.getCote(), o.getEditeur(), o.getAnnee(), o.getIsbn(),
                    montrer ? o.getResume() : null, o.isSurPlace(), personnel || diffusion == Diffusion.LIBRE ? o.getLien() : null, o.getNomFichier(),
                    (soutenu || o.getFichier() != null) && telechargeable(diffusion, personnel), diffusion, soutenu, o.isArchive(), siens.size(), disponibles, retour,
                    (int) demandes.stream().filter(r -> r.getStatut() == StatutReservation.EN_ATTENTE).count());
        }).toList();
    }

    List<PretDto> prets(List<Pret> prets, Function<Pret, String> refusProlongation) {
        Map<UUID, Exemplaire> exemplaires = exemplaireRepository.findAllById(prets.stream().map(Pret::getExemplaireId).distinct().toList()).stream()
                .collect(Collectors.toMap(Exemplaire::getId, Function.identity()));
        Map<UUID, Ouvrage> ouvrages = parId(exemplaires.values().stream().map(Exemplaire::getOuvrageId).distinct().toList());
        Map<UUID, Lecteur> noms = lecteurs.parId(prets.stream().map(Pret::getEleveId).toList(), prets.stream().map(Pret::getEnseignantId).toList());
        return prets.stream().map(p -> {
            Exemplaire e = exemplaires.get(p.getExemplaireId());
            Ouvrage o = ouvrages.get(e.getOuvrageId());
            Lecteur l = noms.get(p.getEleveId() == null ? p.getEnseignantId() : p.getEleveId());
            LocalDate fin = p.getRenduLe() == null ? LocalDate.now() : p.getRenduLe().toLocalDate();
            return new PretDto(p.getId(), o.getId(), o.getTitre(), o.getCote(), e.getCode(), l == null ? null : l.dto(), p.getSortiLe(), p.getEcheance(), p.getProlongations(),
                    Math.max(0, ChronoUnit.DAYS.between(p.getEcheance(), fin)), p.getRappeleLe(), p.getPerduLe(), p.getRenduLe(), p.getObservation(), refusProlongation.apply(p));
        }).toList();
    }

    List<ReservationDto> reservations(List<Reservation> reservations) {
        List<UUID> ouvrageIds = reservations.stream().map(Reservation::getOuvrageId).distinct().toList();
        Map<UUID, Ouvrage> ouvrages = parId(ouvrageIds);
        Map<UUID, Exemplaire> exemplaires = exemplaireRepository.findAllById(reservations.stream().map(Reservation::getExemplaireId).filter(Objects::nonNull).toList()).stream()
                .collect(Collectors.toMap(Exemplaire::getId, Function.identity()));
        Map<UUID, List<UUID>> attente = reservationRepository.findByOuvrageIdInAndStatutInOrderByDemandeeLe(ouvrageIds, Set.of(StatutReservation.EN_ATTENTE)).stream()
                .collect(Collectors.groupingBy(Reservation::getOuvrageId, Collectors.mapping(Reservation::getId, Collectors.toList())));
        Map<UUID, Lecteur> noms = lecteurs.parId(reservations.stream().map(Reservation::getEleveId).toList(), reservations.stream().map(Reservation::getEnseignantId).toList());
        return reservations.stream().map(r -> {
            Ouvrage o = ouvrages.get(r.getOuvrageId());
            Lecteur l = noms.get(r.getEleveId() == null ? r.getEnseignantId() : r.getEleveId());
            return new ReservationDto(r.getId(), o.getId(), o.getTitre(), o.getCote(), l == null ? null : l.dto(), r.getDemandeeLe(), r.getStatut(),
                    r.getStatut() == StatutReservation.EN_ATTENTE ? attente.get(o.getId()).indexOf(r.getId()) + 1 : null,
                    r.getExemplaireId() == null ? null : exemplaires.get(r.getExemplaireId()).getCode(), r.getJusquAu());
        }).toList();
    }

    private Map<UUID, Ouvrage> parId(List<UUID> ids) {
        return ouvrageRepository.findAllById(ids).stream().collect(Collectors.toMap(Ouvrage::getId, Function.identity()));
    }
}
