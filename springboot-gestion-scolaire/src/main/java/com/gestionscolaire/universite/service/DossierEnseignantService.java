package com.gestionscolaire.universite.service;

import com.gestionscolaire.universite.model.Droit;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.model.enums.StatutCompte;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.storage.StorageService;
import com.gestionscolaire.universite.model.Contrat;
import com.gestionscolaire.universite.model.DossierEnseignant;
import com.gestionscolaire.universite.model.PieceEnseignant;
import com.gestionscolaire.universite.model.RegleService;
import com.gestionscolaire.universite.model.StatutEnseignant;
import com.gestionscolaire.universite.model.TypePieceEnseignant;
import com.gestionscolaire.universite.repository.ContratRepository;
import com.gestionscolaire.universite.repository.DossierEnseignantRepository;
import com.gestionscolaire.universite.repository.PieceEnseignantRepository;
import com.gestionscolaire.universite.service.ServiceEnseignants.Ligne;
import com.gestionscolaire.universite.web.VacationDtos.DossierDto;
import com.gestionscolaire.universite.web.VacationDtos.EnseignantServiceDto;
import com.gestionscolaire.universite.web.VacationDtos.FicheEnseignantDto;
import com.gestionscolaire.universite.web.VacationDtos.LigneServiceDto;
import com.gestionscolaire.universite.web.VacationDtos.PieceEnseignantDto;
import com.gestionscolaire.universite.web.VacationDtos.VolumesDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;

/** Dossier et service des enseignants : statut, pièces, charge de l'année (EF-ENS-01 à 03, 05). */
@Service
@RequiredArgsConstructor
@Transactional
public class DossierEnseignantService {

    private static final String DOSSIER = "universite/enseignants";

    private final EnseignantRepository enseignantRepository;
    private final DossierEnseignantRepository dossierRepository;
    private final PieceEnseignantRepository pieceRepository;
    private final ContratRepository contratRepository;
    private final ReglageVacationService reglages;
    private final ServiceEnseignants service;
    private final ReferentielPlanning referentiel;
    private final ContratService contrats;
    private final EtatVacationService etats;
    private final AnneeUniversitaireService anneeService;
    private final PlanningService planningService;
    private final PieceDeposee pieceDeposee;
    private final StorageService storageService;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    /** Les enseignants en activité, et ceux qui ont eu des cours cette année-là. */
    @Transactional(readOnly = true)
    public List<EnseignantServiceDto> lister(UUID anneeId) {
        anneeService.annee(anneeId);
        UUID etablissementId = TenantContext.get();
        Map<UUID, List<Ligne>> lignes = service.lignes(anneeId);
        Map<UUID, DossierEnseignant> dossiers = dossierRepository.findByEtablissementId(etablissementId).stream()
                .collect(Collectors.toMap(DossierEnseignant::getEnseignantId, Function.identity()));
        Map<UUID, List<PieceEnseignant>> pieces = pieceRepository.findByEtablissementIdOrderByDeposeeLeAsc(etablissementId).stream()
                .collect(Collectors.groupingBy(PieceEnseignant::getEnseignantId));
        Map<UUID, List<Contrat>> parEnseignant = contratRepository.findByEtablissementIdOrderByDebutDesc(etablissementId).stream()
                .collect(Collectors.groupingBy(Contrat::getEnseignantId));
        Map<StatutEnseignant, RegleService> regles = reglages.regles();
        boolean complet = gereLesDossiers();
        return enseignantRepository.findByEtablissementId(etablissementId).stream().filter(e -> e.getStatut() == StatutCompte.ACTIF || lignes.containsKey(e.getId()))
                .sorted(Comparator.comparing(Enseignant::getNom, String.CASE_INSENSITIVE_ORDER).thenComparing(Enseignant::getPrenom))
                .map(e -> toDto(e, dossiers.get(e.getId()), regles, lignes.getOrDefault(e.getId(), List.of()), pieces.getOrDefault(e.getId(), List.of()),
                        parEnseignant.getOrDefault(e.getId(), List.of()), complet)).toList();
    }

    @Transactional(readOnly = true)
    public FicheEnseignantDto fiche(UUID enseignantId, UUID anneeId) {
        return fiche(enseignant(enseignantId), anneeId, gereLesDossiers());
    }

    @Transactional(readOnly = true)
    public FicheEnseignantDto laMienne(UUID anneeId) {
        return fiche(referentiel.moi(), anneeId, true);
    }

    /** Fiche de service. */
    @Transactional(readOnly = true)
    public PlanningService.Document document(UUID enseignantId, UUID anneeId) {
        return document(enseignant(enseignantId), anneeId);
    }

    @Transactional(readOnly = true)
    public PlanningService.Document leMien(UUID anneeId) {
        return document(referentiel.moi(), anneeId);
    }

    private PlanningService.Document document(Enseignant e, UUID anneeId) {
        return DocumentVacation.service(planningService.etablissement(), anneeService.annee(anneeId).getLibelle(), fiche(e, anneeId, false), service.reglage());
    }

    private FicheEnseignantDto fiche(Enseignant e, UUID anneeId, boolean complet) {
        anneeService.annee(anneeId);
        UUID id = e.getId();
        List<Ligne> lignes = service.lignes(anneeId).getOrDefault(id, List.of());
        DossierEnseignant d = dossierRepository.findById(id).orElse(null);
        List<PieceEnseignant> pieces = pieceRepository.findByEnseignantIdOrderByDeposeeLeAsc(id);
        return new FicheEnseignantDto(toDto(e, d, reglages.regles(), lignes, pieces, contratRepository.findByEnseignantIdOrderByDebutDesc(id), complet),
                lignes.stream().map(l -> new LigneServiceDto(l.ec().getCode(), l.ec().getIntitule(), l.type(), l.groupes(), l.derogation(), volumes(List.of(l)))).toList(),
                !complet || d == null ? null : new DossierDto(d.getStatut(), d.getGrade(), d.getDiplome(), d.getOrganisme(), d.getAdresse(), d.getPaiement(), d.getHeuresDues(), d.getHeuresMax()),
                complet ? pieces.stream().map(p -> new PieceEnseignantDto(p.getId(), p.getType(), p.getNomFichier(), p.getDeposeeLe())).toList() : null,
                complet ? contrats.lister(id) : null, complet ? etats.lister(id, anneeId) : null);
    }

    private EnseignantServiceDto toDto(Enseignant e, DossierEnseignant d, Map<StatutEnseignant, RegleService> regles, List<Ligne> lignes, List<PieceEnseignant> pieces,
                                       List<Contrat> contrats, boolean complet) {
        RegleService regle = d == null ? null : regles.get(d.getStatut());
        List<TypePieceEnseignant> manquantes = new ArrayList<>();
        if (complet && regle != null) {
            manquantes.addAll(regle.piecesDemandees());
            pieces.forEach(p -> manquantes.remove(p.getType()));
        }
        return new EnseignantServiceDto(e.getId(), ReferentielPlanning.nom(e), e.getMatriculeEnseignant(), e.getSpecialite(), e.getTelephone(), e.getEmail(),
                e.getStatut() == StatutCompte.ACTIF, d == null ? null : d.getStatut(), d == null ? null : d.getGrade(), volumes(lignes),
                ServiceEnseignants.heures(service.service(lignes, Ligne::prevues)), ServiceEnseignants.heures(service.service(lignes, Ligne::approuvees)),
                d == null ? null : ReglageVacationService.heuresDues(d, regle), d == null ? null : ReglageVacationService.heuresMax(d, regle),
                complet ? manquantes : null, complet && regle != null ? alerteContrat(contrats, regle) : null);
    }

    private String alerteContrat(List<Contrat> contrats, RegleService regle) {
        LocalDate jour = LocalDate.now();
        Contrat enCours = contrats.stream().filter(c -> c.couvre(jour)).findFirst().orElse(null);
        if (enCours == null) {
            return regle.isContratExige() ? "Aucun contrat en cours" : null;
        }
        boolean suivi = contrats.stream().anyMatch(c -> c.getDebut().isAfter(jour));
        return !suivi && ContratService.finProche(enCours, service.reglage().getAlerteJours()) ? "Contrat jusqu'au " + enCours.dernierJour().format(ControlePlanning.DATE) : null;
    }

    private static VolumesDto volumes(List<Ligne> lignes) {
        return new VolumesDto(somme(lignes, Ligne::prevues), somme(lignes, Ligne::faites), somme(lignes, Ligne::validees), somme(lignes, Ligne::approuvees));
    }

    private static double somme(List<Ligne> lignes, ToIntFunction<Ligne> volume) {
        return ServiceEnseignants.heures(lignes.stream().mapToInt(volume).sum());
    }

    // --- Dossier et pièces ---

    public void enregistrer(UUID enseignantId, DossierDto dto) {
        Enseignant e = enseignant(enseignantId);
        ReglageVacationService.verifierHeures(dto.heuresDues(), dto.heuresMax());
        DossierEnseignant d = dossierRepository.findById(enseignantId).orElse(null);
        String avant = d == null ? null : decrire(d);
        if (d == null) {
            d = DossierEnseignant.builder().enseignantId(enseignantId).build();
        }
        boolean vacataire = dto.statut() != StatutEnseignant.PERMANENT;
        d.setStatut(dto.statut());
        d.setGrade(AdmissionService.vide(dto.grade()));
        d.setDiplome(AdmissionService.vide(dto.diplome()));
        d.setOrganisme(vacataire ? AdmissionService.vide(dto.organisme()) : null);
        d.setAdresse(AdmissionService.vide(dto.adresse()));
        d.setPaiement(AdmissionService.vide(dto.paiement()));
        d.setHeuresDues(dto.heuresDues());
        d.setHeuresMax(dto.heuresMax());
        dossierRepository.saveAndFlush(d);
        contexte.tracer("DOSSIER_ENSEIGNANT", "DossierEnseignant", enseignantId, avant, ReferentielPlanning.nom(e) + " : " + decrire(d));
    }

    public void deposer(UUID enseignantId, TypePieceEnseignant type, MultipartFile fichier) {
        Enseignant e = enseignant(enseignantId);
        String chemin = pieceDeposee.ranger(DOSSIER, fichier);
        PieceEnseignant p = pieceRepository.saveAndFlush(PieceEnseignant.builder().enseignantId(enseignantId).type(type).fichier(chemin)
                .nomFichier(PieceDeposee.nomAffichable(fichier.getOriginalFilename(), "piece")).deposeeLe(LocalDateTime.now()).build());
        contexte.tracer("DEPOT_PIECE_ENSEIGNANT", "PieceEnseignant", p.getId(), null, ReferentielPlanning.nom(e) + " : " + type);
    }

    public UUID retirer(UUID pieceId) {
        PieceEnseignant p = piece(pieceId);
        pieceRepository.delete(p);
        pieceRepository.flush();
        contexte.tracer("RETRAIT_PIECE_ENSEIGNANT", "PieceEnseignant", pieceId, p.getType() + " " + p.getNomFichier(), null);
        return p.getEnseignantId();
    }

    @Transactional(readOnly = true)
    public AdmissionService.Fichier fichier(UUID pieceId) {
        PieceEnseignant p = piece(pieceId);
        return new AdmissionService.Fichier(p.getNomFichier(), p.getFichier(), storageService.lire(p.getFichier()));
    }

    private PieceEnseignant piece(UUID id) {
        PieceEnseignant p = pieceRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Pièce", id));
        securityService.verifierMemeEtablissement(p.getEtablissementId());
        return p;
    }

    private Enseignant enseignant(UUID id) {
        Enseignant e = enseignantRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Enseignant", id));
        securityService.verifierMemeEtablissement(e.getEtablissementId());
        return e;
    }

    /** Sans ce droit, un responsable pédagogique par exemple, on suit les heures sans voir les pièces, les contrats ni les montants. */
    private boolean gereLesDossiers() {
        return contexte.utilisateur().getRole() == Role.ENSEIGNANT || contexte.peut(Droit.CONTRATS_GERER);
    }

    private static String decrire(DossierEnseignant d) {
        return d.getStatut() + (d.getGrade() == null ? "" : ", " + d.getGrade()) + (d.getHeuresDues() == null ? "" : ", " + d.getHeuresDues() + " h dues")
                + (d.getHeuresMax() == null ? "" : ", " + d.getHeuresMax() + " h au plus") + (d.getPaiement() == null ? "" : ", payé sur " + d.getPaiement());
    }
}
