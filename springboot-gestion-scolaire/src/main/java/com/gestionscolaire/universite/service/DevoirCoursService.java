package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.storage.StorageService;
import com.gestionscolaire.universite.model.DepotDevoir;
import com.gestionscolaire.universite.model.DevoirCours;
import com.gestionscolaire.universite.repository.DepotDevoirRepository;
import com.gestionscolaire.universite.repository.DevoirCoursRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.service.EspaceCours.Acces;
import com.gestionscolaire.universite.service.ReferentielNotes.Cours;
import com.gestionscolaire.universite.web.CoursDtos.DevoirDetailDto;
import com.gestionscolaire.universite.web.CoursDtos.DevoirSaisieDto;
import com.gestionscolaire.universite.web.CoursDtos.EspaceCoursDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/** Devoirs donnés par l'enseignant et travaux remis par ses étudiants (EF-CRS-05). */
@Service
@RequiredArgsConstructor
@Transactional
public class DevoirCoursService {

    private static final String DOSSIER = "universite-devoirs";
    private static final String PREFIXE = "DEV";

    private final DevoirCoursRepository devoirRepository;
    private final DepotDevoirRepository depotRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final EleveRepository eleveRepository;
    private final EspaceCours espace;
    private final CoursUniversitaireService cours;
    private final AnnonceCours annonce;
    private final AnneeUniversitaireService anneeService;
    private final PlanningService planningService;
    private final PieceDeposee pieceDeposee;
    private final StorageService storageService;
    private final AlertePresence alerte;
    private final ContexteUniversite contexte;

    // --- Enseignant ---

    public EspaceCoursDto creer(UUID anneeId, UUID ecId, DevoirSaisieDto dto) {
        Cours c = espace.enseignement(anneeId, ecId).cours();
        anneeService.nonCloturee(anneeId);
        DevoirCours d = DevoirCours.builder().anneeId(anneeId).ecCode(c.code()).auteurId(contexte.utilisateurId()).creeLe(LocalDateTime.now()).publieLe(LocalDateTime.now()).build();
        remplir(c, d, dto);
        contexte.tracer("AJOUT_DEVOIR", "DevoirCours", d.getId(), null, decrire(d));
        annonce.annoncer(c, d);
        return cours.detail(c);
    }

    public DevoirDetailDto modifier(UUID id, DevoirSaisieDto dto) {
        contexte.verrouiller(PREFIXE + id);
        DevoirCours d = devoir(id);
        Cours c = espace.modifiable(d);
        if (!Objects.equals(d.getGroupeId(), dto.groupeId()) && depotRepository.existsByDevoirId(id)) {
            throw new RegleGestionException("Des étudiants ont déjà remis ce devoir : il ne change plus de groupe.");
        }
        String avant = decrire(d);
        LocalDateTime limite = d.getLimite();
        remplir(c, d, dto);
        contexte.tracer("MODIFICATION_DEVOIR", "DevoirCours", id, avant, decrire(d));
        if (d.getAnnonceLe() != null && !d.getLimite().equals(limite)) {
            // Le rappel de la veille suit la nouvelle date.
            d.setRappeleLe(d.getLimite().isBefore(LocalDateTime.now().plusHours(24)) ? LocalDateTime.now() : null);
            annonce.reporter(c, d);
        }
        annonce.annoncer(c, d);
        return cours.detail(c, d);
    }

    private void remplir(Cours c, DevoirCours d, DevoirSaisieDto dto) {
        LocalDateTime maintenant = LocalDateTime.now();
        espace.verifierCible(c, d, dto.groupeId(), null);
        LocalDateTime publieLe = dto.publieLe() != null ? dto.publieLe() : d.getPublieLe().isAfter(maintenant) ? maintenant : d.getPublieLe();
        if (d.getAnnonceLe() != null && publieLe.isAfter(maintenant)) {
            throw new RegleGestionException("Les étudiants ont déjà ce devoir : il ne peut plus être masqué.");
        }
        if (!dto.limite().equals(d.getLimite()) && !dto.limite().isAfter(maintenant)) {
            throw new RegleGestionException("La date limite est déjà passée.");
        }
        if (!dto.limite().isAfter(publieLe)) {
            throw new RegleGestionException("La date limite doit suivre la publication.");
        }
        ContenuCoursService.verifierDansLAnnee(c, publieLe.toLocalDate(), "La date de publication");
        ContenuCoursService.verifierDansLAnnee(c, dto.limite().toLocalDate(), "La date limite");
        d.setTitre(dto.titre().trim());
        d.setConsigne(AdmissionService.vide(dto.consigne()));
        d.setGroupeId(dto.groupeId());
        d.setPublieLe(publieLe);
        d.setLimite(dto.limite());
        d.setRetardAccepte(Boolean.TRUE.equals(dto.retardAccepte()));
        if (dto.fichier() != null && !dto.fichier().isEmpty()) {
            PieceDeposee.FichierCours f = pieceDeposee.rangerPourCours(ContenuCoursService.DOSSIER, dto.fichier(), cours.tailles().getSupportMo());
            d.setFichier(f.chemin());
            d.setNomFichier(f.nom());
            d.setPoids(f.poids());
        }
        if (d.getConsigne() == null && d.getFichier() == null) {
            throw new RegleGestionException("Écrivez la consigne ou joignez le sujet.");
        }
        devoirRepository.saveAndFlush(d);
    }

    public EspaceCoursDto retirer(UUID id) {
        contexte.verrouiller(PREFIXE + id);
        DevoirCours d = devoir(id);
        Cours c = espace.modifiable(d);
        if (depotRepository.existsByDevoirId(id)) {
            throw new RegleGestionException("Des étudiants ont déjà remis ce devoir : il ne se retire plus.");
        }
        devoirRepository.delete(d);
        devoirRepository.flush();
        contexte.tracer("RETRAIT_DEVOIR", "DevoirCours", id, decrire(d), null);
        return cours.detail(c);
    }

    @Transactional(readOnly = true)
    public DevoirDetailDto detail(UUID id) {
        DevoirCours d = devoir(id);
        return cours.detail(espace.enseignement(d).cours(), d);
    }

    public DevoirDetailDto repondre(UUID depotId, String retour) {
        DepotDevoir depot = depot(depotId);
        contexte.verrouiller(PREFIXE + depot.getDevoirId());
        DevoirCours d = devoir(depot.getDevoirId());
        Cours c = espace.modifiable(d);
        String avant = depot.getRetour();
        depot.setRetour(retour.trim());
        depot.setRetourLe(LocalDateTime.now());
        depotRepository.saveAndFlush(depot);
        contexte.tracer("RETOUR_DEVOIR", "DepotDevoir", depotId, avant, depot.getNumero() + " ; " + depot.getRetour());
        Utilisateur compte = eleve(depot).getUtilisateur();
        if (compte != null) {
            alerte.creer(compte, TypeNotificationInterne.DEVOIR, "Réponse à votre travail", "Votre enseignant a répondu à « " + d.getTitre() + " » en " + c.ec().getIntitule() + ".", lien(c));
        }
        return cours.detail(c, d);
    }

    // --- Étudiant ---

    public EspaceCoursDto remettre(UUID devoirId, String commentaire, MultipartFile fichier) {
        // Le nombre de dépôts et la date limite ne changent pas pendant celui-ci.
        contexte.verrouiller(PREFIXE + devoirId);
        DevoirCours d = devoir(devoirId);
        Acces a = visible(d);
        DepotDevoir ancien = depotRepository.findByDevoirIdAndInscriptionId(devoirId, a.inscription().getId()).orElse(null);
        String refus = CoursUniversitaireService.refus(d, ancien);
        if (refus != null) {
            throw new RegleGestionException(refus);
        }
        String precision = AdmissionService.vide(commentaire);
        if (precision != null && precision.length() > 500) {
            throw new RegleGestionException("Le commentaire dépasse 500 caractères.");
        }
        PieceDeposee.FichierCours f = pieceDeposee.rangerPourCours(DOSSIER, fichier, cours.tailles().getDepotMo());
        String numero = contexte.numeroSuivant(PREFIXE, depotRepository::dernierNumero);
        String avant = ancien == null ? null : decrire(ancien);
        DepotDevoir depot = ancien == null ? DepotDevoir.builder().devoirId(devoirId).inscriptionId(a.inscription().getId()).build() : ancien;
        LocalDateTime maintenant = LocalDateTime.now();
        depot.setNumero(numero);
        depot.setFichier(f.chemin());
        depot.setNomFichier(f.nom());
        depot.setPoids(f.poids());
        depot.setEmpreinte(f.empreinte());
        depot.setCommentaire(precision);
        depot.setDeposeLe(maintenant);
        depot.setEnRetard(maintenant.isAfter(d.getLimite()));
        depotRepository.saveAndFlush(depot);
        contexte.tracer("DEPOT_DEVOIR", "DepotDevoir", depot.getId(), avant, decrire(depot));
        return cours.detail(a);
    }

    @Transactional(readOnly = true)
    public PlanningService.Document accuse(UUID depotId) {
        DepotDevoir depot = mien(depotId);
        DevoirCours d = devoir(depot.getDevoirId());
        return DocumentCours.accuse(planningService.etablissement(), espace.suivi(d).cours(), eleve(depot), d, depot);
    }

    // --- Fichiers ---

    @Transactional(readOnly = true)
    public AdmissionService.Fichier sujet(UUID id, boolean etudiant) {
        DevoirCours d = devoir(id);
        if (etudiant) {
            visible(d);
        } else {
            espace.enseignement(d);
        }
        if (d.getFichier() == null) {
            throw new ResourceNotFoundException("Sujet", id);
        }
        return new AdmissionService.Fichier(d.getNomFichier(), d.getFichier(), storageService.lire(d.getFichier()));
    }

    /** Le matricule ouvre le nom du fichier : l'enseignant range les copies sans les renommer. */
    @Transactional(readOnly = true)
    public AdmissionService.Fichier travail(UUID depotId) {
        DepotDevoir depot = depot(depotId);
        espace.enseignement(devoir(depot.getDevoirId()));
        return new AdmissionService.Fichier(eleve(depot).getMatricule() + "_" + depot.getNomFichier(), depot.getFichier(), storageService.lire(depot.getFichier()));
    }

    @Transactional(readOnly = true)
    public AdmissionService.Fichier monTravail(UUID depotId) {
        DepotDevoir depot = mien(depotId);
        return new AdmissionService.Fichier(depot.getNomFichier(), depot.getFichier(), storageService.lire(depot.getFichier()));
    }

    // --- Commun ---

    /** Le devoir s'adresse à l'étudiant connecté et sa date de publication est passée. */
    private Acces visible(DevoirCours d) {
        Acces a = espace.suivi(d);
        if (d.getPublieLe().isAfter(LocalDateTime.now())) {
            throw new ResourceNotFoundException("Devoir", d.getId());
        }
        return a;
    }

    private DepotDevoir mien(UUID depotId) {
        DepotDevoir depot = depot(depotId);
        if (!espace.suivi(devoir(depot.getDevoirId())).inscription().getId().equals(depot.getInscriptionId())) {
            throw new ResourceNotFoundException("Travail", depotId);
        }
        return depot;
    }

    private Eleve eleve(DepotDevoir depot) {
        return eleveRepository.findById(inscriptionRepository.findById(depot.getInscriptionId()).orElseThrow().getEleveId()).orElseThrow();
    }

    private DevoirCours devoir(UUID id) {
        return devoirRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Devoir", id));
    }

    private DepotDevoir depot(UUID id) {
        return depotRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Travail", id));
    }

    private static String lien(Cours c) {
        return "/espace-eleve/cours/" + c.annee().getId() + "/" + c.ec().getId();
    }

    private static String decrire(DevoirCours d) {
        return d.getEcCode() + " ; " + d.getTitre() + " ; à remettre avant le " + d.getLimite().format(AnnonceCours.INSTANT) + (d.isRetardAccepte() ? " ; retard accepté" : "");
    }

    private static String decrire(DepotDevoir d) {
        return d.getNumero() + " ; " + d.getNomFichier() + " ; " + d.getEmpreinte() + (d.isEnRetard() ? " ; en retard" : "");
    }
}
