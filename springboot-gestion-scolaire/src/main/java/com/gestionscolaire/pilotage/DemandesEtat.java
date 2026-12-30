package com.gestionscolaire.pilotage;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.dto.PilotageEcoleDtos.*;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.frais.Francs;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.EtatDemande;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.repository.EtatDemandeRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.service.NotificationInterneService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

/** États que le CAP ou l'académie demande : préremplis, relus, puis figés quand la direction les a envoyés (AUT-19). */
@Component
@RequiredArgsConstructor
@Transactional
public class DemandesEtat {

    private static final String LIEN = "/ecole/statistiques/etats";

    private final EtatDemandeRepository repository;
    private final AnneeScolaireRepository anneeRepository;
    private final EtatsOfficiels etats;
    private final NotificationInterneService notifications;
    private final AuteurCourant auteur;
    private final ObjectMapper json;

    @Transactional(readOnly = true)
    public List<EtatDemandeDto> lister() {
        return repository.findByEtablissementIdOrderByDateSituationDesc(TenantContext.get()).stream().map(DemandesEtat::presenter).toList();
    }

    @Transactional(readOnly = true)
    public EtatStatistiqueDto apercu(UUID anneeId, LocalDate au) {
        AnneeScolaire annee = annee(anneeId);
        verifier(annee, au);
        return etats.calculer(annee, au);
    }

    /** Les chiffres envoyés, ou ceux du moment si rien n'est encore parti. */
    @Transactional(readOnly = true)
    public EtatStatistiqueDto lire(UUID id) {
        EtatDemande e = demande(id);
        if (e.getContenu() == null) {
            return calculer(e);
        }
        try {
            return json.readValue(e.getContenu(), EtatStatistiqueDto.class);
        } catch (JsonProcessingException x) {
            throw new IllegalStateException("État illisible : " + id, x);
        }
    }

    public UUID demander(EtatDemandeSaisieDto dto) {
        AnneeScolaire annee = annee(dto.anneeId());
        if (dto.dateSituation().isBefore(annee.getDateDebut())) {
            throw new RegleGestionException("L'année " + annee.getLibelle() + " commence le " + Francs.DATE.format(annee.getDateDebut()) + ". Choisissez une date après.");
        }
        if (dto.aRendreLe() != null && dto.aRendreLe().isBefore(dto.dateSituation())) {
            throw new RegleGestionException("La date pour rendre l'état ne peut pas être avant la date des chiffres.");
        }
        EtatDemande e = repository.save(EtatDemande.builder().anneeScolaire(annee).destinataire(dto.destinataire()).objet(dto.objet() == null || dto.objet().isBlank() ? null : dto.objet().trim()).dateSituation(dto.dateSituation()).aRendreLe(dto.aRendreLe()).build());
        auteur.tracer("ETAT_DEMANDE", "EtatDemande", e.getId(), null, dto.destinataire() + ", au " + Francs.DATE.format(dto.dateSituation()));
        return e.getId();
    }

    /** Fige les chiffres : ce qui est parti reste lisible tel quel. */
    public void transmettre(UUID id, TransmissionDto dto) {
        EtatDemande e = demande(id);
        if (e.getTransmisLe() != null) {
            throw new RegleGestionException("Cet état est déjà noté comme envoyé.");
        }
        try {
            e.setContenu(json.writeValueAsString(calculer(e)));
        } catch (JsonProcessingException x) {
            throw new IllegalStateException("État impossible à garder : " + id, x);
        }
        e.setTransmisLe(LocalDateTime.now());
        e.setTransmisPar(auteur.utilisateur());
        e.setRemarque(dto.remarque() == null || dto.remarque().isBlank() ? null : dto.remarque().trim());
        auteur.tracer("ETAT_TRANSMIS", "EtatDemande", id, null, e.getDestinataire() + ", au " + Francs.DATE.format(e.getDateSituation()));
    }

    public void supprimer(UUID id) {
        EtatDemande e = demande(id);
        if (e.getTransmisLe() != null) {
            throw new RegleGestionException("Un état envoyé se garde.");
        }
        repository.delete(e);
        auteur.tracer("ETAT_RETIRE", "EtatDemande", id, e.getDestinataire() + ", au " + Francs.DATE.format(e.getDateSituation()), null);
    }

    /** Chaque matin : une semaine avant la date, puis la veille. */
    public void rappeler() {
        LocalDate jour = LocalDate.now();
        for (EtatDemande e : repository.aEnvoyer(TenantContext.get())) {
            long reste = e.getARendreLe() == null ? -1 : ChronoUnit.DAYS.between(jour, e.getARendreLe());
            int palier = reste < 0 || reste > 7 ? 0 : reste <= 1 ? 1 : 7;
            if (palier > 0 && (e.getDernierRappel() == null || e.getDernierRappel() > palier)) {
                e.setDernierRappel(palier);
                notifications.signalerALaDirection("État à envoyer", "L'état pour " + e.getDestinataire().libelle() + " est à rendre le " + Francs.DATE.format(e.getARendreLe()) + ". Il est déjà rempli : relisez-le, puis envoyez-le.", LIEN);
            }
        }
    }

    private EtatStatistiqueDto calculer(EtatDemande e) {
        verifier(e.getAnneeScolaire(), e.getDateSituation());
        return etats.calculer(e.getAnneeScolaire(), e.getDateSituation());
    }

    private static void verifier(AnneeScolaire annee, LocalDate au) {
        if (au.isAfter(LocalDate.now())) {
            throw new RegleGestionException("Les chiffres au " + Francs.DATE.format(au) + " seront connus ce jour-là.");
        }
        if (au.isBefore(annee.getDateDebut())) {
            throw new RegleGestionException("L'année " + annee.getLibelle() + " commence le " + Francs.DATE.format(annee.getDateDebut()) + ". Choisissez une date après.");
        }
    }

    private AnneeScolaire annee(UUID id) {
        return anneeRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Année scolaire", id));
    }

    private EtatDemande demande(UUID id) {
        return repository.findByIdAndEtablissementId(id, TenantContext.get()).orElseThrow(() -> new ResourceNotFoundException("État", id));
    }

    private static EtatDemandeDto presenter(EtatDemande e) {
        return new EtatDemandeDto(e.getId(), e.getDestinataire(), e.getObjet(), e.getAnneeScolaire().getId(), e.getAnneeScolaire().getLibelle(), e.getDateSituation(), e.getARendreLe(), e.getRemarque(), e.getTransmisLe(),
                e.getTransmisPar() == null ? null : e.getTransmisPar().getPrenom() + " " + e.getTransmisPar().getNom());
    }
}
