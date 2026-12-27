package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.storage.StorageService;
import com.gestionscolaire.universite.model.Contrat;
import com.gestionscolaire.universite.model.DossierEnseignant;
import com.gestionscolaire.universite.model.EtatLigne;
import com.gestionscolaire.universite.model.RegleService;
import com.gestionscolaire.universite.model.Seance;
import com.gestionscolaire.universite.repository.ContratRepository;
import com.gestionscolaire.universite.repository.DossierEnseignantRepository;
import com.gestionscolaire.universite.repository.EtatLigneRepository;
import com.gestionscolaire.universite.repository.SeanceRepository;
import com.gestionscolaire.universite.web.VacationDtos.ArretContratDto;
import com.gestionscolaire.universite.web.VacationDtos.ContratDto;
import com.gestionscolaire.universite.web.VacationDtos.ContratSaisieDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Contrats des enseignants, du modèle à signer à l'alerte de fin (EF-ENS-08). */
@Service
@RequiredArgsConstructor
@Transactional
public class ContratService {

    private static final String DOSSIER = "universite/contrats";

    private final ContratRepository contratRepository;
    private final DossierEnseignantRepository dossierRepository;
    private final EnseignantRepository enseignantRepository;
    private final EtatLigneRepository ligneRepository;
    private final SeanceRepository seanceRepository;
    private final ReglageVacationService reglages;
    private final ServiceEnseignants service;
    private final ReferentielPlanning referentiel;
    private final PlanningService planningService;
    private final PieceDeposee pieceDeposee;
    private final StorageService storageService;
    private final AlertePresence alerte;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    List<ContratDto> lister(UUID enseignantId) {
        return contratRepository.findByEnseignantIdOrderByDebutDesc(enseignantId).stream().map(this::toDto).toList();
    }

    /** Deux contrats d'un même enseignant ne se recouvrent pas : une heure n'a qu'un prix. */
    public void creer(UUID enseignantId, ContratSaisieDto dto) {
        Enseignant enseignant = referentiel.enseignantActif(enseignantId);
        if (!dossierRepository.existsById(enseignantId)) {
            throw new RegleGestionException("Renseignez d'abord le statut de cet enseignant dans son dossier.");
        }
        if (dto.fin() != null && dto.fin().isBefore(dto.debut())) {
            throw new RegleGestionException("La fin du contrat doit suivre son début.");
        }
        String numero = contexte.numeroSuivant("CTR", contratRepository::dernierNumero);
        contratRepository.findByEnseignantIdOrderByDebutDesc(enseignantId).stream()
                .filter(c -> (dto.fin() == null || !c.getDebut().isAfter(dto.fin())) && (c.dernierJour() == null || !c.dernierJour().isBefore(dto.debut()))).findFirst()
                .ifPresent(c -> {
                    throw new RegleGestionException("Le contrat " + c.getNumero() + " couvre déjà une partie de ces dates.");
                });
        Contrat c = contratRepository.saveAndFlush(Contrat.builder().enseignantId(enseignantId).numero(numero).objet(dto.objet().trim()).debut(dto.debut()).fin(dto.fin())
                .heures(dto.heures()).taux(dto.taux()).creeLe(LocalDateTime.now()).build());
        contexte.tracer("CREATION_CONTRAT", "Contrat", c.getId(), null, ReferentielPlanning.nom(enseignant) + " : " + numero + " du " + c.getDebut() + " au " + c.getFin()
                + (c.getTaux() == null ? "" : ", " + VueFinance.montant(c.getTaux()) + " l'heure"));
    }

    /** Dépôt du contrat signé ; un nouveau dépôt remplace l'ancien. */
    public UUID signer(UUID id, MultipartFile fichier) {
        Contrat c = contrat(id);
        String avant = c.getNomFichier();
        c.setFichier(pieceDeposee.ranger(DOSSIER, fichier));
        c.setNomFichier(PieceDeposee.nomAffichable(fichier.getOriginalFilename(), "contrat"));
        contexte.tracer("DEPOT_CONTRAT_SIGNE", "Contrat", id, avant, c.getNomFichier());
        return c.getEnseignantId();
    }

    public UUID arreter(UUID id, ArretContratDto dto) {
        Contrat c = contrat(id);
        contexte.verrouiller(EtatVacationService.VERROU);
        if (c.getArreteLe() != null) {
            throw new RegleGestionException("Ce contrat est déjà arrêté.");
        }
        if (dto.dernierJour().isBefore(c.getDebut()) || c.getFin() != null && !dto.dernierJour().isBefore(c.getFin())) {
            throw new RegleGestionException("Le dernier jour doit se situer pendant le contrat, avant sa fin prévue.");
        }
        List<UUID> payees = ligneRepository.findByContratIdAndActiveTrue(id).stream().map(EtatLigne::getSeanceId).toList();
        if (seanceRepository.findAllById(payees).stream().map(Seance::getDebut).anyMatch(d -> d.toLocalDate().isAfter(dto.dernierJour()))) {
            throw new RegleGestionException("Des heures données après cette date sont déjà dans un état de vacation.");
        }
        c.setArreteLe(dto.dernierJour());
        c.setMotif(dto.motif().trim());
        contexte.tracer("ARRET_CONTRAT", "Contrat", id, "fin " + c.getFin(), "arrêté le " + c.getArreteLe() + " ; " + c.getMotif());
        return c.getEnseignantId();
    }

    /** Une erreur de saisie, tant que le contrat n'est ni signé ni utilisé. */
    public UUID supprimer(UUID id) {
        Contrat c = contrat(id);
        if (!supprimable(c)) {
            throw new RegleGestionException("Ce contrat est signé ou déjà utilisé : arrêtez-le en indiquant le motif.");
        }
        contratRepository.delete(c);
        contratRepository.flush();
        contexte.tracer("SUPPRESSION_CONTRAT", "Contrat", id, c.getNumero(), null);
        return c.getEnseignantId();
    }

    @Transactional(readOnly = true)
    public AdmissionService.Fichier signe(UUID id) {
        Contrat c = contrat(id);
        if (c.getFichier() == null) {
            throw new ResourceNotFoundException("Le contrat signé n'est pas encore déposé.");
        }
        return new AdmissionService.Fichier(c.getNomFichier(), c.getFichier(), storageService.lire(c.getFichier()));
    }

    @Transactional(readOnly = true)
    public PlanningService.Document document(UUID id) {
        Contrat c = contrat(id);
        return document(c);
    }

    @Transactional(readOnly = true)
    public PlanningService.Document leMien(UUID id) {
        Contrat c = contrat(id);
        if (!c.getEnseignantId().equals(referentiel.moi().getId())) {
            throw new ResourceNotFoundException("Contrat", id);
        }
        return document(c);
    }

    private PlanningService.Document document(Contrat c) {
        Enseignant enseignant = enseignantRepository.findById(c.getEnseignantId()).orElseThrow();
        DossierEnseignant dossier = dossierRepository.findById(c.getEnseignantId()).orElseThrow();
        RegleService regle = reglages.regles().get(dossier.getStatut());
        return DocumentVacation.contrat(planningService.etablissement(), enseignant, dossier, c, regle.getRetenue(), reglages.prix(dossier.getGrade(), c.getDebut()));
    }

    /** Une seule alerte par contrat, sauf si la suite est déjà signée ou préparée. */
    public void signalerFins() {
        LocalDate jour = LocalDate.now();
        for (Contrat c : contratRepository.findByEtablissementIdAndAlerteLeIsNullAndArreteLeIsNullAndFinBetween(TenantContext.get(), jour,
                jour.plusDays(service.reglage().getAlerteJours()))) {
            Enseignant enseignant = enseignantRepository.findById(c.getEnseignantId()).orElseThrow();
            boolean suivi = contratRepository.findByEnseignantIdOrderByDebutDesc(c.getEnseignantId()).stream().anyMatch(x -> x.getDebut().isAfter(c.getFin()));
            c.setAlerteLe(LocalDateTime.now());
            if (suivi) {
                continue;
            }
            String fin = c.getFin().format(ControlePlanning.DATE);
            String message = "Le contrat " + c.getNumero() + " de " + ReferentielPlanning.nom(enseignant) + " finit le " + fin + ".";
            String lien = "/universite/vacations/enseignants/" + c.getEnseignantId();
            alerte.prevenirPourInfo(Role.ADMINISTRATEUR, "Contrat bientôt terminé", message, lien);
            alerte.prevenirPourInfo(Role.SECRETARIAT, "Contrat bientôt terminé", message, lien);
            if (enseignant.getUtilisateur() != null) {
                alerte.creer(enseignant.getUtilisateur(), TypeNotificationInterne.INFO, "Contrat bientôt terminé", "Votre contrat " + c.getNumero() + " finit le " + fin + ".",
                        "/espace-enseignant/heures");
            }
        }
    }

    ContratDto toDto(Contrat c) {
        LocalDate jour = LocalDate.now();
        return new ContratDto(c.getId(), c.getNumero(), c.getObjet(), c.getDebut(), c.getFin(), c.getHeures(), ServiceEnseignants.heures(ligneRepository.minutesPayees(c.getId())),
                c.getTaux(), c.getNomFichier(), c.getArreteLe(), c.getMotif(), c.couvre(jour), finProche(c, service.reglage().getAlerteJours()), supprimable(c));
    }

    static boolean finProche(Contrat c, int jours) {
        LocalDate jour = LocalDate.now();
        return c.couvre(jour) && c.dernierJour() != null && !c.dernierJour().isAfter(jour.plusDays(jours));
    }

    private boolean supprimable(Contrat c) {
        return c.getFichier() == null && !ligneRepository.existsByContratId(c.getId());
    }

    private Contrat contrat(UUID id) {
        Contrat c = contratRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Contrat", id));
        securityService.verifierMemeEtablissement(c.getEtablissementId());
        return c;
    }
}
