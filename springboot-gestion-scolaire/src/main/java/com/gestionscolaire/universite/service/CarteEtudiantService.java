package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.CarteEleve;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.pdf.CartePdfGenerator;
import com.gestionscolaire.regles.ModeleCarte;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.storage.StorageService;
import com.gestionscolaire.universite.model.CarteEtudiant;
import com.gestionscolaire.universite.model.EtatCarte;
import com.gestionscolaire.universite.model.Formation;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.Situation;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.repository.CarteEtudiantRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.web.CarteEtudiantDtos.CarteDto;
import com.gestionscolaire.universite.web.CarteEtudiantDtos.CartesDto;
import com.gestionscolaire.universite.web.CarteEtudiantDtos.ControleCarte;
import com.gestionscolaire.universite.web.CarteEtudiantDtos.ControleDto;
import com.gestionscolaire.universite.web.CarteEtudiantDtos.SuiviCarte;
import com.gestionscolaire.universite.web.UniversiteDto.FormationDto;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.File;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Cartes d'étudiant (EF-DOS-03, EF-DOS-04, PR-09, PR-11). Une carte dépend d'une inscription validée ; ce que dit
 * son QR code est relu dans le dossier à chaque contrôle, sans rien recopier au moment d'une sortie ou d'une annulation.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class CarteEtudiantService {

    private final CarteEtudiantRepository carteRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final EleveRepository eleveRepository;
    private final EtablissementRepository etablissementRepository;
    private final AnneeUniversitaireService anneeService;
    private final StructureService structureService;
    private final StorageService storageService;
    private final SecurityService securityService;
    private final SituationService situationService;
    private final AccesPublic accesPublic;
    private final ContexteUniversite contexte;

    /** Adresse du site : celle que le QR code ouvre sur le téléphone de la personne qui contrôle. */
    @Value("${app.frontend-url}")
    private String adresseDuSite;

    // --- Suivi ---

    @Transactional(readOnly = true)
    public CartesDto lister(UUID anneeId, String recherche, UUID formationId, Set<SuiviCarte> suivis, int page) {
        List<CarteDto> toutes = cartes(anneeId);
        List<CarteDto> trouvees = toutes.stream().filter(c -> (formationId == null || formationId.equals(c.formationId())) && (suivis == null || suivis.isEmpty() || suivis.contains(c.suivi()))
                && PageListe.correspond(recherche, c.nom(), c.prenom(), c.matricule())).toList();
        return new CartesDto(adresse(), universite().isCarteAfficherPhoto(), PageListe.formations(toutes, CarteDto::formationId, CarteDto::formationIntitule), trouvees.size(), PageListe.page(trouvees, page));
    }

    /** Cartes à éditer ou à refaire pour l'année. */
    long aImprimer(UUID anneeId) {
        return cartes(anneeId).stream().filter(c -> c.suivi() != SuiviCarte.IMPRIMEE).count();
    }

    private List<CarteDto> cartes(UUID anneeId) {
        AnneeScolaire annee = anneeService.annee(anneeId);
        List<InscriptionUniversitaire> inscriptions = contexte.perimetre().inscriptions(inscriptionRepository.findByAnneeIdAndStatut(anneeId, StatutInscription.VALIDEE));
        Map<UUID, Eleve> eleves = situationService.presents(eleveRepository.findAllById(
                inscriptions.stream().map(InscriptionUniversitaire::getEleveId).distinct().toList()));
        Map<UUID, FormationDto> formations = structureService.formations().stream().collect(Collectors.toMap(FormationDto::id, Function.identity()));
        // Lues de la plus ancienne à la plus récente : la dernière l'emporte.
        Map<UUID, CarteEtudiant> dernieres = carteRepository.findByInscriptionIdInOrderByVersion(
                        inscriptions.stream().map(InscriptionUniversitaire::getId).toList()).stream()
                .collect(Collectors.toMap(CarteEtudiant::getInscriptionId, Function.identity(), (ancienne, recente) -> recente));
        return inscriptions.stream().filter(i -> eleves.containsKey(i.getEleveId())).map(i -> {
            Eleve e = eleves.get(i.getEleveId());
            String formation = formations.get(i.getFormationId()).intitule();
            CarteEtudiant c = dernieres.get(i.getId());
            return new CarteDto(i.getId(), e.getId(), e.getMatricule(), e.getNom(), e.getPrenom(), i.getFormationId(), formation, i.getNiveau(),
                    photo(e) != null, suivi(c, contenu(e, formation, i.getNiveau(), annee)), c == null ? null : c.getVersion(),
                    c == null ? null : c.getCode(), c == null ? null : c.getEditeeLe());
        }).sorted(Comparator.comparing(CarteDto::nom, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(CarteDto::prenom, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    private static SuiviCarte suivi(CarteEtudiant derniere, String contenuActuel) {
        if (derniere == null || derniere.getEtat() == EtatCarte.ANNULEE) {
            return SuiviCarte.A_IMPRIMER;
        }
        if (derniere.getEtat() == EtatCarte.PERDUE) {
            return SuiviCarte.PERDUE;
        }
        return derniere.getContenu().equals(contenuActuel) ? SuiviCarte.IMPRIMEE : SuiviCarte.A_REIMPRIMER;
    }

    /** Ce qui est imprimé. La taille de la photo suffit à reconnaître une photo remplacée, qui garde le même nom de fichier. */
    private String contenu(Eleve e, String formation, int niveau, AnneeScolaire annee) {
        File photo = photo(e);
        return String.join("\n", e.getMatricule(), e.getNom(), e.getPrenom(), String.valueOf(e.getDateNaissance()), formation,
                String.valueOf(niveau), annee.getLibelle(), annee.getDateFin().toString(), photo == null ? "" : photo.getName() + " " + photo.length());
    }

    /** Fichier de la photo, null si l'étudiant n'en a pas ou si le fichier a disparu. */
    private File photo(Eleve e) {
        if (e.getPhoto() == null || e.getPhoto().isBlank()) {
            return null;
        }
        File fichier = storageService.resoudre(e.getPhoto()).toFile();
        return fichier.isFile() ? fichier : null;
    }

    // --- Édition ---

    /**
     * Un seul PDF pour les cartes choisies. Une carte encore à jour ressort à l'identique (feuille abîmée, imprimante en
     * panne) ; sinon une nouvelle est créée avec un nouveau code, et l'ancienne cesse d'être valable.
     */
    public InscriptionUniversitaireService.Document editer(List<UUID> inscriptionIds) {
        Etablissement universite = universite();
        List<InscriptionUniversitaire> inscriptions = inscriptionIds.stream().distinct().sorted().map(this::verrouiller).toList();
        Map<UUID, Eleve> eleves = inscriptions.stream().map(this::etudiant)
                .collect(Collectors.toMap(Eleve::getId, Function.identity(), (a, b) -> a));
        if (universite.isCarteAfficherPhoto()) {
            List<String> sansPhoto = eleves.values().stream().filter(e -> photo(e) == null).map(e -> e.getPrenom() + " " + e.getNom()).sorted().toList();
            if (!sansPhoto.isEmpty()) {
                throw new RegleGestionException("Ajoutez d'abord la photo de " + sansPhoto.stream().limit(5).collect(Collectors.joining(", "))
                        + (sansPhoto.size() > 5 ? " et de " + (sansPhoto.size() - 5) + " autre(s)" : "") + ".");
            }
        }
        List<InscriptionUniversitaire> ordre = new ArrayList<>(inscriptions);
        ordre.sort(Comparator.comparing((InscriptionUniversitaire i) -> structureService.formation(i.getFormationId()).getCode())
                .thenComparing(InscriptionUniversitaire::getNiveau)
                .thenComparing(i -> eleves.get(i.getEleveId()).getNom(), String.CASE_INSENSITIVE_ORDER)
                .thenComparing(i -> eleves.get(i.getEleveId()).getPrenom(), String.CASE_INSENSITIVE_ORDER));
        List<CartePdfGenerator.Porteur> porteurs = ordre.stream().map(i -> porteur(i, eleves.get(i.getEleveId()))).toList();
        String logo = universite.getLogo() == null ? null : storageService.resoudre(universite.getLogo()).toAbsolutePath().toString();
        String nom = porteurs.size() == 1 ? "carte-" + porteurs.get(0).carte().getEleve().getMatricule() : "cartes-etudiant";
        return new InscriptionUniversitaireService.Document(nom + ".pdf",
                CartePdfGenerator.genererLot(porteurs, universite, logo, ModeleCarte.ETUDIANT));
    }

    private Eleve etudiant(InscriptionUniversitaire i) {
        Eleve eleve = eleveRepository.findById(i.getEleveId()).orElseThrow(() -> new ResourceNotFoundException("Étudiant", i.getEleveId()));
        situationService.exigerPresent(eleve);
        if (i.getStatut() != StatutInscription.VALIDEE) {
            throw new RegleGestionException("L'inscription de " + eleve.getPrenom() + " " + eleve.getNom() + " n'est pas validée.");
        }
        if (anneeService.nonCloturee(i.getAnneeId()).getDateFin().isBefore(LocalDate.now())) {
            throw new RegleGestionException("Cette année académique est terminée : la carte serait déjà expirée.");
        }
        return eleve;
    }

    private CartePdfGenerator.Porteur porteur(InscriptionUniversitaire i, Eleve eleve) {
        AnneeScolaire annee = anneeService.annee(i.getAnneeId());
        Formation formation = structureService.formation(i.getFormationId());
        CarteEtudiant carte = carteAJour(i, contenu(eleve, formation.getIntitule(), i.getNiveau(), annee), eleve.getMatricule());
        File photo = photo(eleve);
        // Le dessin est celui des cartes des écoles : cet objet ne fait que le remplir, il n'est pas enregistré.
        CarteEleve modele = CarteEleve.builder().eleve(eleve).anneeScolaire(annee).qrCodeValeur(adresse() + carte.getCode())
                .dateValidite(annee.getDateFin()).build();
        return new CartePdfGenerator.Porteur(modele, formation.getCode(), "Année " + i.getNiveau() + ", " + formation.getIntitule(),
                photo == null ? null : photo.getAbsolutePath());
    }

    private CarteEtudiant carteAJour(InscriptionUniversitaire i, String contenu, String matricule) {
        CarteEtudiant derniere = derniere(i.getId());
        if (suivi(derniere, contenu) == SuiviCarte.IMPRIMEE) {
            return derniere;
        }
        if (derniere != null && derniere.getEtat() == EtatCarte.ACTIVE) {
            derniere.setEtat(EtatCarte.REMPLACEE);
            carteRepository.saveAndFlush(derniere);
        }
        CarteEtudiant carte = carteRepository.saveAndFlush(CarteEtudiant.builder().inscriptionId(i.getId())
                .version(derniere == null ? 1 : derniere.getVersion() + 1).code(AccesPublic.tirerCode()).etat(EtatCarte.ACTIVE)
                .contenu(contenu).editeeLe(LocalDateTime.now()).editeeParId(contexte.utilisateurId()).build());
        contexte.tracer("EDITION_CARTE", "CarteEtudiant", carte.getId(), null, matricule + " version " + carte.getVersion());
        return carte;
    }

    /** Le code de la carte perdue devient aussitôt invalide (EF-DOS-04). */
    public void declarerPerdue(UUID inscriptionId) {
        verrouiller(inscriptionId);
        CarteEtudiant carte = derniere(inscriptionId);
        if (carte == null || carte.getEtat() != EtatCarte.ACTIVE) {
            throw new RegleGestionException("Cet étudiant n'a pas de carte en cours.");
        }
        carte.setEtat(EtatCarte.PERDUE);
        carteRepository.save(carte);
        contexte.tracer("PERTE_CARTE", "CarteEtudiant", carte.getId(), null, "version " + carte.getVersion());
    }

    /** Une sortie annule les cartes en cours (PR-09). */
    void annuler(List<UUID> inscriptionIds) {
        List<CarteEtudiant> actives = carteRepository.findByInscriptionIdInOrderByVersion(inscriptionIds).stream()
                .filter(c -> c.getEtat() == EtatCarte.ACTIVE).toList();
        actives.forEach(c -> c.setEtat(EtatCarte.ANNULEE));
        carteRepository.saveAll(actives);
    }

    private CarteEtudiant derniere(UUID inscriptionId) {
        List<CarteEtudiant> cartes = carteRepository.findByInscriptionIdInOrderByVersion(List.of(inscriptionId));
        return cartes.isEmpty() ? null : cartes.get(cartes.size() - 1);
    }

    /** Deux agents qui éditent la même carte se suivent : le second retrouve celle du premier. */
    private InscriptionUniversitaire verrouiller(UUID id) {
        InscriptionUniversitaire inscription = inscriptionRepository.verrouiller(id)
                .orElseThrow(() -> new ResourceNotFoundException("Inscription", id));
        securityService.verifierMemeEtablissement(inscription.getEtablissementId());
        return inscription;
    }

    // --- Contrôle ---

    /** Réponse à la personne qui scanne la carte, sans compte. */
    @Transactional(readOnly = true)
    public ControleDto controler(String code) {
        CarteEtudiant carte = carteRepository.findByCode(code.trim().toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new ResourceNotFoundException("Cette carte n'existe pas."));
        return accesPublic.dans(carte.getEtablissementId().toString(), () -> {
            InscriptionUniversitaire i = inscriptionRepository.findById(carte.getInscriptionId()).orElseThrow();
            // Absent si son dossier est à la corbeille.
            Eleve eleve = eleveRepository.findById(i.getEleveId()).orElseThrow(() -> new ResourceNotFoundException("Cette carte n'existe plus."));
            AnneeScolaire annee = anneeService.annee(i.getAnneeId());
            return new ControleDto(etat(carte, i, situationService.situation(eleve), annee), accesPublic.nomUniversite(), eleve.getMatricule(), eleve.getNom(),
                    eleve.getPrenom(), structureService.formation(i.getFormationId()).getIntitule(), i.getNiveau(), annee.getLibelle(), annee.getDateFin());
        });
    }

    private static ControleCarte etat(CarteEtudiant carte, InscriptionUniversitaire i, Situation situation, AnneeScolaire annee) {
        if (carte.getEtat() == EtatCarte.PERDUE) {
            return ControleCarte.PERDUE;
        }
        if (situation != Situation.PRESENT) {
            return situation == Situation.SORTI ? ControleCarte.SORTI : ControleCarte.SUSPENDU;
        }
        if (i.getStatut() != StatutInscription.VALIDEE || carte.getEtat() == EtatCarte.ANNULEE) {
            return ControleCarte.ANNULEE;
        }
        if (carte.getEtat() == EtatCarte.REMPLACEE) {
            return ControleCarte.REMPLACEE;
        }
        return annee.getDateFin().isBefore(LocalDate.now()) ? ControleCarte.EXPIREE : ControleCarte.VALABLE;
    }

    // --- Aides ---

    private String adresse() {
        return adresseDuSite.replaceAll("/+$", "") + "/#/carte/";
    }

    private Etablissement universite() {
        return etablissementRepository.findById(TenantContext.get()).orElseThrow();
    }
}
