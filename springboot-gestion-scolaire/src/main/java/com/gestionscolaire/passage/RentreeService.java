package com.gestionscolaire.passage;

import com.gestionscolaire.dto.PassageDtos.*;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.messages.MessagesFamilles;
import com.gestionscolaire.messages.MessagesFamilles.Message;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.StatutDecision;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.model.enums.TypeMessageFamille;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.service.DecisionFinAnneeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/** Nouvelle année : une fois les classes copiées, les dossiers des élèves se préparent, puis la direction prévient les familles (automatisme 21). */
@Service
@RequiredArgsConstructor
public class RentreeService {

    private final AnneeScolaireRepository anneeRepository;
    private final ClasseRepository classeRepository;
    private final InscriptionRepository inscriptionRepository;
    private final DecisionFinAnneeRepository decisionRepository;
    private final TuteurRepository tuteurRepository;
    private final EleveTuteurRepository responsables;
    private final DecisionFinAnneeService decisions;
    private final MessagesFamilles messages;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public RentreeDto lire(UUID anneeId) {
        AnneeScolaire annee = annee(anneeId);
        AnneeScolaire precedente = precedente(annee).orElse(null);
        List<Inscription> dossiers = inscriptionRepository.nonRefusees(anneeId, TenantContext.get());
        int enAttente = 0, sansDecision = 0;
        if (precedente != null) {
            Map<UUID, StatutDecision> faites = new HashMap<>();
            decisionRepository.deLAnnee(precedente.getId(), TenantContext.get()).forEach(d -> faites.merge(d.getEleve().getId(), d.getStatut(), (a, b) -> b == StatutDecision.VALIDEE ? b : a));
            Set<UUID> inscrits = dossiers.stream().map(i -> i.getEleve().getId()).collect(Collectors.toSet());
            for (Inscription i : inscriptionRepository.findComptes(precedente.getId(), TenantContext.get())) {
                StatutDecision s = faites.get(i.getEleve().getId());
                if (i.getEleve().getStatutScolarite() == StatutScolarite.SORTI || inscrits.contains(i.getEleve().getId())) {
                    continue;
                }
                enAttente += s == StatutDecision.EN_ATTENTE ? 1 : 0;
                sansDecision += s == null ? 1 : 0;
            }
        }
        return new RentreeDto(anneeId, annee.getLibelle(), precedente == null ? null : precedente.getLibelle(), classeRepository.findByAnneeScolaireIdAndEtablissementId(anneeId, TenantContext.get()).size(), enAttente, sansDecision,
                aPreparer(annee, precedente).size(), dossiers.size(), (int) dossiers.stream().filter(i -> i.getStatut().estAdmis()).count(), aAnnoncer(anneeId).size(),
                dossiers.stream().map(Inscription::getReinscriptionAnnonceeLe).filter(Objects::nonNull).max(Comparator.naturalOrder()).orElse(null));
    }

    private Optional<AnneeScolaire> precedente(AnneeScolaire annee) {
        return anneeRepository.findByEtablissementId(TenantContext.get()).stream().filter(a -> a.getDateDebut().isBefore(annee.getDateDebut())).max(Comparator.comparing(AnneeScolaire::getDateDebut));
    }

    private List<DecisionFinAnnee> aPreparer(AnneeScolaire annee, AnneeScolaire precedente) {
        return precedente == null ? List.of() : decisions.findAReinscrire(annee.getId()).stream()
                .filter(d -> d.getAnneeScolaire().getId().equals(precedente.getId()) && d.getEleve().getStatutScolarite() != StatutScolarite.SORTI).toList();
    }

    /** Un dossier « en attente » par élève, dans la classe la moins remplie de son nouveau niveau. */
    public BilanDto preparer(UUID anneeId) {
        AnneeScolaire annee = annee(anneeId);
        AnneeScolaire precedente = precedente(annee).orElseThrow(() -> new RegleGestionException("Il n'y a pas d'année avant celle-ci."));
        if (classeRepository.findByAnneeScolaireIdAndEtablissementId(anneeId, TenantContext.get()).isEmpty()) {
            throw new RegleGestionException("Copiez d'abord les classes dans l'année " + annee.getLibelle() + ".");
        }
        int faits = 0;
        List<RefusDto> refus = new ArrayList<>();
        for (DecisionFinAnnee d : aPreparer(annee, precedente)) {
            String raison;
            try {
                raison = decisions.reinscrire(d.getId(), anneeId);
            } catch (RegleGestionException e) {
                raison = e.getMessage();
            }
            if (raison == null) {
                faits++;
            } else {
                refus.add(new RefusDto(CampagnePassage.nom(d.getEleve()), raison));
            }
        }
        auteur.tracer("REINSCRIPTIONS_PREPAREES", "AnneeScolaire", anneeId, null, faits + " dossier(s)");
        return new BilanDto(faits, refus);
    }

    private List<Inscription> aAnnoncer(UUID anneeId) {
        List<Inscription> dossiers = inscriptionRepository.nonRefusees(anneeId, TenantContext.get()).stream().filter(i -> i.getReinscriptionAnnonceeLe() == null && i.getStatut() == StatutDossier.EN_ATTENTE).toList();
        if (dossiers.isEmpty()) {
            return List.of();
        }
        // Seulement ceux qui étaient déjà là : un nouvel élève n'a pas à confirmer sa réinscription.
        Set<UUID> anciens = inscriptionRepository.findByEleveIdIn(dossiers.stream().map(i -> i.getEleve().getId()).toList()).stream().filter(i -> !i.getAnneeScolaire().getId().equals(anneeId)).map(i -> i.getEleve().getId()).collect(Collectors.toSet());
        Set<UUID> joignables = anciens.isEmpty() ? Set.of() : responsables.avecResponsable(anciens);
        return dossiers.stream().filter(i -> joignables.contains(i.getEleve().getId())).toList();
    }

    /** La famille reçoit la classe de l'enfant et l'invitation à confirmer. Sans confirmation, rend seulement le nombre et le coût. */
    @Transactional
    public AnnonceRentreeDto annoncer(UUID anneeId, boolean confirme) {
        AnneeScolaire annee = annee(anneeId);
        Map<Inscription, Message> envois = new LinkedHashMap<>();
        for (Inscription i : aAnnoncer(anneeId)) {
            tuteurRepository.findByEleveId(i.getEleve().getId()).stream().findFirst().ifPresent(t -> envois.put(i, new Message(t, i.getEleve(), TypeMessageFamille.REINSCRIPTION, "Réinscription",
                    Map.of("enfant", CampagnePassage.nom(i.getEleve()), "classe", i.getClasse().getNom(), "annee", annee.getLibelle()), "/espace-eleve/messages", null)));
        }
        BigDecimal cout = messages.cout(List.copyOf(envois.values()));
        if (envois.isEmpty()) {
            throw new RegleGestionException("Aucune famille à prévenir : préparez d'abord les dossiers.");
        }
        if (confirme) {
            envois.forEach((i, m) -> {
                messages.envoyer(m);
                i.setReinscriptionAnnonceeLe(LocalDateTime.now());
            });
            auteur.tracer("REINSCRIPTIONS_ANNONCEES", "AnneeScolaire", anneeId, null, envois.size() + " famille(s)");
        }
        return new AnnonceRentreeDto(envois.size(), cout, confirme);
    }

    private AnneeScolaire annee(UUID id) {
        return anneeRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Année scolaire", id));
    }
}
