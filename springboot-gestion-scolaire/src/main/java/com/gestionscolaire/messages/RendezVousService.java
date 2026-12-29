package com.gestionscolaire.messages;

import com.gestionscolaire.dto.MessagesDtos.*;
import com.gestionscolaire.exception.*;
import com.gestionscolaire.messages.MessagesFamilles.*;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Rendez-vous, convocations et réunions de parents, avec la réponse de chacun (COM-10). */
@Service
@RequiredArgsConstructor
@Transactional
public class RendezVousService {

    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("EEEE dd/MM", Locale.FRENCH), HEURE = DateTimeFormatter.ofPattern("HH'h'mm");
    private static final String LIEN = "/ecole/messages/rendez-vous", LIEN_PARENT = "/espace-eleve/rendez-vous";
    private static final String ECOLE = "ECOLE", PARENT = "PARENT";
    private static final Set<StatutRendezVous> OUVERTS = EnumSet.of(StatutRendezVous.PROPOSE, StatutRendezVous.CONFIRME, StatutRendezVous.REPORTE);
    private static final int EN_COURS_PAR_PARENT = 5;

    private final RendezVousRepository repository;
    private final EleveRepository eleveRepository;
    private final EleveTuteurRepository lienRepository;
    private final InscriptionRepository inscriptionRepository;
    private final ClasseRepository classeRepository;
    private final MessagesFamilles messages;
    private final AnnoncesEcoleService annonces;
    private final NotificationInterneService notifications;
    private final ResponsablesMessages responsables;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public List<RendezVousDto> lister(LocalDate du, LocalDate au) {
        if (au.isBefore(du) || du.plusYears(1).isBefore(au)) {
            throw new RegleGestionException("Choisissez une période d'un an au plus.");
        }
        return repository.findByEtablissementIdAndDateHeureBetweenOrderByDateHeure(TenantContext.get(), du.atStartOfDay(), au.plusDays(1).atStartOfDay()).stream().map(RendezVousService::presenter).toList();
    }

    /** Renvoie le nombre de familles invitées. */
    public int proposer(RendezVousSaisiDto dto) {
        aVenir(dto.dateHeure());
        if ((dto.eleveId() == null) == (dto.classeId() == null)) {
            throw new RegleGestionException("Choisissez un élève ou une classe.");
        }
        List<UUID> eleves;
        if (dto.eleveId() != null) {
            eleves = List.of(eleveRepository.findById(dto.eleveId()).orElseThrow(() -> new ResourceNotFoundException("Élève", dto.eleveId())).getId());
        } else {
            classeRepository.findById(dto.classeId()).orElseThrow(() -> new ResourceNotFoundException("Classe", dto.classeId()));
            eleves = inscriptionRepository.findAdmis(dto.classeId()).stream().map(i -> i.getEleve().getId()).toList();
        }
        // Un parent qui a deux enfants dans la classe reçoit une seule invitation.
        Map<UUID, EleveTuteur> parents = new LinkedHashMap<>();
        for (UUID eleve : eleves) {
            lienRepository.findByEleveIdOrderByTuteurPrincipalDescId(eleve).stream().findFirst().ifPresent(l -> parents.putIfAbsent(l.getTuteur().getId(), l));
        }
        if (parents.isEmpty()) {
            throw new RegleGestionException(dto.eleveId() == null ? "Aucun parent n'est enregistré pour cette classe." : "Aucun parent n'est enregistré pour cet élève.");
        }
        Ecole ecole = messages.ecole();
        if (parents.size() > AnnoncesEcoleService.SANS_CONFIRMATION) {
            AnnoncesEcoleService.confirmer(annonces.estimer(ecole, parents.values().stream().map(EleveTuteur::getTuteur).toList(), type(dto.type()),
                    valeurs(parents.values().iterator().next().getEleve(), dto.dateHeure(), dto.objet())), dto.confirme());
        }
        UUID moi = auteur.id();
        for (EleveTuteur l : parents.values()) {
            RendezVous r = repository.save(RendezVous.builder().tuteur(l.getTuteur()).eleve(l.getEleve()).type(dto.type()).dateHeure(dto.dateHeure()).objet(dto.objet().trim()).demandePar(ECOLE)
                    .statut(StatutRendezVous.PROPOSE).creeParId(moi).creeLe(LocalDateTime.now()).build());
            ecrire(ecole, r);
        }
        return parents.size();
    }

    private void ecrire(Ecole ecole, RendezVous r) {
        messages.envoyer(ecole, new Message(r.getTuteur(), r.getEleve(), type(r.getType()), type(r.getType()).getLibelle(), valeurs(r.getEleve(), r.getDateHeure(), r.getObjet()), LIEN_PARENT, null));
    }

    private static TypeMessageFamille type(TypeRendezVous type) {
        return TypeMessageFamille.valueOf(type.name());
    }

    private static Map<String, String> valeurs(Eleve e, LocalDateTime quand, String objet) {
        return Map.of("enfant", e.getPrenom() + " " + e.getNom().charAt(0) + ".", "jour", JOUR.format(quand), "heure", HEURE.format(quand), "objet", objet.trim().replaceAll("[.!?]+$", ""));
    }

    private static void aVenir(LocalDateTime quand) {
        if (!quand.isAfter(LocalDateTime.now()) || quand.isAfter(LocalDateTime.now().plusYears(1))) {
            throw new RegleGestionException("Choisissez une date à venir, dans l'année.");
        }
    }

    /** L'école confirme, annule, propose une autre date, ou note qui est venu. */
    public RendezVousDto suivre(UUID id, SuiteRendezVousDto dto) {
        RendezVous r = trouver(id);
        if (!OUVERTS.contains(r.getStatut()) && !(dto.statut() == StatutRendezVous.HONORE || dto.statut() == StatutRendezVous.ABSENT) || r.getStatut() == StatutRendezVous.ANNULE) {
            throw new RegleGestionException("Ce rendez-vous est terminé.");
        }
        r.setReponse(dto.reponse() == null || dto.reponse().isBlank() ? null : dto.reponse().trim());
        if (dto.dateHeure() != null) {
            aVenir(dto.dateHeure());
            r.setDateHeure(dto.dateHeure());
            r.setDemandePar(ECOLE);
            r.setStatut(StatutRendezVous.PROPOSE);
            r.setReponduLe(null);
            ecrire(messages.ecole(), r);
            return presenter(r);
        }
        switch (dto.statut()) {
            case HONORE, ABSENT -> {
                if (r.getDateHeure().isAfter(LocalDateTime.now())) {
                    throw new RegleGestionException("Ce rendez-vous n'a pas encore eu lieu.");
                }
            }
            case CONFIRME -> {
                aVenir(r.getDateHeure());
                if (r.getDemandePar().equals(PARENT)) {
                    ecrire(messages.ecole(), r);
                }
            }
            case ANNULE -> {
                if (r.getDateHeure().isAfter(LocalDateTime.now())) {
                    messages.envoyer(new Message(r.getTuteur(), r.getEleve(), TypeMessageFamille.ANNONCE, "Rendez-vous annulé", Map.of("texte", "le rendez-vous du " + JOUR.format(r.getDateHeure()) + " à "
                            + HEURE.format(r.getDateHeure()) + " au sujet de " + r.getEleve().getPrenom() + " est annulé." + (r.getReponse() == null ? "" : " " + r.getReponse())), LIEN_PARENT, null));
                }
            }
            default -> throw new RegleGestionException("Choisissez une suite : confirmé, venu, pas venu, annulé ou une autre date.");
        }
        r.setStatut(dto.statut());
        return presenter(r);
    }

    private RendezVous trouver(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Rendez-vous", id));
    }

    @Transactional(readOnly = true)
    public List<RendezVousDto> lesMiens() {
        return repository.findByTuteurUtilisateurIdOrderByDateHeureDesc(auteur.id()).stream().map(RendezVousService::presenter).toList();
    }

    public RendezVousDto repondre(UUID id, ReponseRendezVousDto dto) {
        RendezVous r = trouver(id);
        Utilisateur compte = r.getTuteur().getUtilisateur();
        if (compte == null || !compte.getId().equals(auteur.id())) {
            throw new AccessDeniedException("Ce rendez-vous n'est pas le vôtre.");
        }
        if (!OUVERTS.contains(r.getStatut()) || !r.getDateHeure().isAfter(LocalDateTime.now())) {
            throw new RegleGestionException("Ce rendez-vous est passé ou annulé.");
        }
        boolean demandeParMoi = r.getDemandePar().equals(PARENT);
        if (demandeParMoi && dto.accepte()) {
            throw new RegleGestionException("C'est à l'école de confirmer votre demande.");
        }
        r.setStatut(dto.accepte() ? StatutRendezVous.CONFIRME : demandeParMoi ? StatutRendezVous.ANNULE : StatutRendezVous.REPORTE);
        r.setReponse(dto.reponse() == null || dto.reponse().isBlank() ? null : dto.reponse().trim());
        r.setReponduLe(LocalDateTime.now());
        // Pour une réunion, l'école lit la liste : pas un message par parent qui vient.
        if (r.getType() != TypeRendezVous.REUNION || !dto.accepte()) {
            responsables.prevenir(dto.accepte() ? "Rendez-vous confirmé" : demandeParMoi ? "Demande de rendez-vous annulée" : "Rendez-vous à reporter", r.getTuteur().getPrenom() + " " + r.getTuteur().getNom() + ", le "
                    + JOUR.format(r.getDateHeure()) + " à " + HEURE.format(r.getDateHeure()) + ", pour " + r.getEleve().getPrenom() + "." + (r.getReponse() == null ? "" : " « " + r.getReponse() + " »"), LIEN);
        }
        return presenter(r);
    }

    public RendezVousDto demander(DemandeRendezVousDto dto) {
        aVenir(dto.dateHeure());
        UUID moi = auteur.id();
        EleveTuteur lien = lienRepository.findByTuteurUtilisateurId(moi).stream().filter(l -> l.getEleve().getId().equals(dto.eleveId())).findFirst()
                .orElseThrow(() -> new AccessDeniedException("Cet élève n'est pas rattaché à votre compte."));
        if (repository.findByTuteurUtilisateurIdOrderByDateHeureDesc(moi).stream().filter(r -> r.getDemandePar().equals(PARENT) && r.getStatut() == StatutRendezVous.PROPOSE).count() >= EN_COURS_PAR_PARENT) {
            throw new RegleGestionException("Vous avez déjà " + EN_COURS_PAR_PARENT + " demandes en attente de réponse.");
        }
        RendezVous r = repository.save(RendezVous.builder().tuteur(lien.getTuteur()).eleve(lien.getEleve()).type(TypeRendezVous.RENDEZ_VOUS).dateHeure(dto.dateHeure()).objet(dto.objet().trim()).demandePar(PARENT)
                .statut(StatutRendezVous.PROPOSE).creeParId(moi).creeLe(LocalDateTime.now()).build());
        responsables.prevenir("Demande de rendez-vous", lien.getTuteur().getPrenom() + " " + lien.getTuteur().getNom() + " demande un rendez-vous le " + JOUR.format(dto.dateHeure()) + " à " + HEURE.format(dto.dateHeure())
                + " au sujet de " + lien.getEleve().getPrenom() + " " + lien.getEleve().getNom() + " : " + dto.objet().trim(), LIEN);
        return presenter(r);
    }

    /** La veille : un rappel gratuit, dans l'application. */
    public void rappeler() {
        LocalDate demain = LocalDate.now().plusDays(1);
        for (RendezVous r : repository.findByEtablissementIdAndDateHeureBetweenOrderByDateHeure(TenantContext.get(), demain.atStartOfDay(), demain.plusDays(1).atStartOfDay())) {
            Utilisateur compte = r.getTuteur().getUtilisateur();
            if (compte != null && (r.getStatut() == StatutRendezVous.CONFIRME || r.getStatut() == StatutRendezVous.PROPOSE && r.getDemandePar().equals(ECOLE))) {
                notifications.signaler(compte, "Rendez-vous demain", "Demain à " + HEURE.format(r.getDateHeure()) + " à l'école, au sujet de " + r.getEleve().getPrenom() + " : " + r.getObjet(), LIEN_PARENT, null);
            }
        }
    }

    private static RendezVousDto presenter(RendezVous r) {
        return new RendezVousDto(r.getId(), r.getEleve().getId(), r.getEleve().getPrenom() + " " + r.getEleve().getNom(), r.getTuteur().getPrenom() + " " + r.getTuteur().getNom(), r.getTuteur().getTelephone(), r.getType(),
                r.getDateHeure(), r.getObjet(), r.getDemandePar().equals(PARENT), r.getStatut(), r.getReponse(), r.getReponduLe());
    }
}
