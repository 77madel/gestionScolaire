package com.gestionscolaire.donnees;

import com.gestionscolaire.documents.DocumentsScolairesService;
import com.gestionscolaire.documents.DossierEleveService;
import com.gestionscolaire.dto.DonneesEcoleDtos.*;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.DemandeDonnees;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.StatutDemandeDonnees;
import com.gestionscolaire.model.enums.TypeDemandeDonnees;
import com.gestionscolaire.repository.DemandeDonneesRepository;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.service.NotificationInterneService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Une famille demande à voir, corriger, refuser ou effacer ; la direction répond, et tout reste suivi (DCP-04). */
@Service
@RequiredArgsConstructor
@Transactional
public class DemandesDonnees {

    private static final int EN_ATTENTE_MAX = 3, TRAITEES_MONTREES = 100;
    private static final int JOURS_AVANT_RAPPEL = 7;
    /** Le dossier contient toute la scolarité : il ne reste pas ouvert sans fin. */
    private static final int JOURS_DU_DOSSIER = 30;
    private static final String LIEN = "/ecole/donnees", LIEN_FAMILLE = "/espace-eleve/donnees";

    private final DemandeDonneesRepository repository;
    private final EleveRepository eleveRepository;
    private final DossierEleveService dossiers;
    private final NotificationInterneService notifications;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public DemandesDonneesDto lister() {
        UUID ecole = TenantContext.get();
        return new DemandesDonneesDto(repository.findByEtablissementIdAndStatutOrderByRecueLe(ecole, StatutDemandeDonnees.RECUE).stream().map(DemandesDonnees::presenter).toList(),
                repository.findByEtablissementIdAndStatutNotOrderByTraiteeLeDesc(ecole, StatutDemandeDonnees.RECUE, PageRequest.of(0, TRAITEES_MONTREES)).stream().map(DemandesDonnees::presenter).toList());
    }

    /** Chacun ne voit que ses propres demandes. */
    @Transactional(readOnly = true)
    public List<DemandeDonneesDto> lesMiennes(UUID eleveId) {
        return repository.findByEleveIdAndDemandeurIdOrderByRecueLeDesc(eleveId, auteur.id()).stream().map(DemandesDonnees::presenter).toList();
    }

    public void demander(UUID eleveId, DemandeDonneesSaisieDto dto) {
        Utilisateur moi = auteur.utilisateur();
        List<DemandeDonnees> ouvertes = repository.findByEleveIdAndDemandeurIdOrderByRecueLeDesc(eleveId, moi.getId()).stream().filter(d -> d.getStatut() == StatutDemandeDonnees.RECUE).toList();
        if (ouvertes.stream().anyMatch(d -> d.getType() == TypeDemandeDonnees.ACCES && dto.type() == TypeDemandeDonnees.ACCES)) {
            throw new RegleGestionException("Vous avez déjà demandé à voir ces données. L'école va vous répondre.");
        }
        if (ouvertes.size() >= EN_ATTENTE_MAX) {
            throw new RegleGestionException("Vous avez déjà " + EN_ATTENTE_MAX + " demandes en attente. Attendez la réponse de l'école.");
        }
        DemandeDonnees d = enregistrer(eleve(eleveId), moi, moi.getPrenom() + " " + moi.getNom(), dto.type(), dto.message());
        notifications.signalerALaDirection("Demande sur les données", d.getDemandeurNom() + " demande à " + d.getType().libelle() + " de " + nom(d.getEleve()) + ".", LIEN);
    }

    public void enregistrerPapier(DemandePapierDto dto) {
        enregistrer(eleve(dto.eleveId()), null, dto.demandeur().trim(), dto.type(), dto.message());
    }

    private DemandeDonnees enregistrer(Eleve eleve, Utilisateur demandeur, String nom, TypeDemandeDonnees type, String message) {
        String texte = message == null || message.isBlank() ? null : message.trim();
        if (texte == null && type != TypeDemandeDonnees.ACCES) {
            throw new RegleGestionException("Écrivez quelle donnée est concernée.");
        }
        DemandeDonnees d = repository.save(DemandeDonnees.builder().eleve(eleve).demandeur(demandeur).demandeurNom(nom).type(type).message(texte).recueLe(LocalDateTime.now()).statut(StatutDemandeDonnees.RECUE).build());
        auteur.tracer("DEMANDE_DONNEES", "DemandeDonnees", d.getId(), null, type + ", " + nom(eleve) + ", par " + nom);
        return d;
    }

    public void repondre(UUID id, ReponseDonneesDto dto) {
        DemandeDonnees d = demande(id);
        if (d.getStatut() != StatutDemandeDonnees.RECUE) {
            throw new RegleGestionException("Cette demande a déjà une réponse.");
        }
        d.setStatut(dto.accepte() ? StatutDemandeDonnees.ACCEPTEE : StatutDemandeDonnees.REFUSEE);
        d.setReponse(dto.reponse().trim());
        d.setTraiteeLe(LocalDateTime.now());
        d.setTraiteePar(auteur.utilisateur());
        auteur.tracer("DEMANDE_DONNEES_" + d.getStatut(), "DemandeDonnees", id, null, d.getType() + ", " + nom(d.getEleve()) + " : " + d.getReponse());
        if (d.getDemandeur() != null) {
            notifications.signaler(d.getDemandeur(), "Réponse à votre demande", "L'école a " + (dto.accepte() ? "accepté" : "refusé") + " votre demande : " + d.getType().libelle() + " de " + nom(d.getEleve()) + ".", LIEN_FAMILLE, id);
        }
    }

    /** Remis à celui qui l'a demandé, et à lui seul. */
    public DocumentsScolairesService.Fichier dossier(UUID eleveId, UUID id) {
        DemandeDonnees d = demande(id);
        if (!d.getEleve().getId().equals(eleveId) || d.getDemandeur() == null || !d.getDemandeur().getId().equals(auteur.id())) {
            throw new ResourceNotFoundException("Demande", id);
        }
        if (!dossierOuvert(d)) {
            throw new RegleGestionException("Ce dossier n'est plus à télécharger. Faites une nouvelle demande.");
        }
        return dossiers.dossier(eleveId);
    }

    /** Chaque matin : une famille ne doit pas attendre sans réponse. */
    public void rappeler() {
        long attente = repository.countByEtablissementIdAndStatutAndRecueLeBefore(TenantContext.get(), StatutDemandeDonnees.RECUE, LocalDateTime.now().minusDays(JOURS_AVANT_RAPPEL));
        if (attente > 0) {
            notifications.signalerALaDirection("Demandes sans réponse", (attente == 1 ? "Une famille attend" : attente + " familles attendent") + " une réponse sur leurs données depuis plus d'une semaine.", LIEN);
        }
    }

    private static boolean dossierOuvert(DemandeDonnees d) {
        return d.getType() == TypeDemandeDonnees.ACCES && d.getStatut() == StatutDemandeDonnees.ACCEPTEE && d.getTraiteeLe().isAfter(LocalDateTime.now().minusDays(JOURS_DU_DOSSIER));
    }

    private DemandeDonnees demande(UUID id) {
        return repository.findByIdAndEtablissementId(id, TenantContext.get()).orElseThrow(() -> new ResourceNotFoundException("Demande", id));
    }

    private Eleve eleve(UUID id) {
        return eleveRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Élève", id));
    }

    private static String nom(Eleve e) {
        return e.getPrenom() + " " + e.getNom();
    }

    private static DemandeDonneesDto presenter(DemandeDonnees d) {
        Utilisateur par = d.getTraiteePar();
        return new DemandeDonneesDto(d.getId(), d.getEleve().getId(), nom(d.getEleve()), d.getDemandeurNom(), d.getDemandeur() == null, d.getType(), d.getMessage(), d.getRecueLe(), d.getStatut(), d.getReponse(), d.getTraiteeLe(),
                par == null ? null : par.getPrenom() + " " + par.getNom(), dossierOuvert(d));
    }
}
