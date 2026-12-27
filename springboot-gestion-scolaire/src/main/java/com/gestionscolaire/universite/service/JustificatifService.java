package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.storage.StorageService;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.Justificatif;
import com.gestionscolaire.universite.model.StatutJustificatif;
import com.gestionscolaire.universite.model.TypeMessage;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.JustificatifRepository;
import com.gestionscolaire.universite.service.CalculAssiduite.Ligne;
import com.gestionscolaire.universite.web.PresenceDtos.DecisionJustificatifDto;
import com.gestionscolaire.universite.web.PresenceDtos.JustificatifDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Justificatifs d'absence : dépôt par l'étudiant ou au guichet, décision de la scolarité (EF-PRE-05). */
@Service
@RequiredArgsConstructor
@Transactional
public class JustificatifService {

    /** Au-delà, il ne s'agit plus d'absences mais d'une suspension d'études. */
    private static final int DUREE_MAX_JOURS = 90;
    private static final int ANCIENNETE_MAX_JOURS = 365;

    private final JustificatifRepository justificatifRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final EleveRepository eleveRepository;
    private final PieceDeposee pieceDeposee;
    private final StorageService storageService;
    private final CalculAssiduite calcul;
    private final AlertePresence alerte;
    private final Messagerie messagerie;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    /** Ceux qui attendent une décision d'abord, puis les plus récents. */
    @Transactional(readOnly = true)
    public List<JustificatifDto> lister() {
        return presenter(contexte.perimetre().parEtudiant(justificatifRepository.findByEtablissementIdOrderByDeposeLeDesc(TenantContext.get()), Justificatif::getEleveId)).stream()
                .sorted(Comparator.comparing(j -> j.statut() != StatutJustificatif.DEPOSE)).toList();
    }

    @Transactional(readOnly = true)
    public List<JustificatifDto> miens() {
        return presenter(justificatifRepository.findByEleveIdIn(List.of(etudiantConnecte().getId()))).stream()
                .sorted(Comparator.comparing(JustificatifDto::deposeLe).reversed()).toList();
    }

    /** Dépôt depuis l'espace de l'étudiant : le document est exigé et la scolarité décide. */
    public JustificatifDto deposer(LocalDate debut, LocalDate fin, String motif, MultipartFile fichier) {
        Eleve eleve = etudiantConnecte();
        if (fichier == null || fichier.isEmpty()) {
            throw new RegleGestionException("Joignez le document qui justifie votre absence.");
        }
        Justificatif j = creer(eleve, debut, fin, motif, fichier);
        alerte.prevenir(Role.SECRETARIAT, "Justificatif d'absence à examiner", eleve.getPrenom() + " " + eleve.getNom() + " (" + eleve.getMatricule()
                + ") a déposé un justificatif pour " + dates(j) + ".", "/universite/justificatifs");
        return presenter(List.of(j)).get(0);
    }

    /** Papier remis au guichet : la personne qui le reçoit l'enregistre, puis il est décidé comme les autres. */
    public JustificatifDto enregistrer(String matricule, LocalDate debut, LocalDate fin, String motif, MultipartFile fichier) {
        Eleve eleve = eleveRepository.findByMatricule(matricule.trim()).filter(e -> e.getEtablissementId().equals(TenantContext.get()))
                .orElseThrow(() -> new RegleGestionException("Aucun étudiant ne porte le matricule " + matricule.trim() + "."));
        contexte.exigerVisible(eleve);
        return presenter(List.of(creer(eleve, debut, fin, motif, fichier))).get(0);
    }

    public JustificatifDto decider(UUID id, DecisionJustificatifDto dto) {
        Justificatif j = justificatif(id);
        StatutJustificatif statut = dto.accepte() ? StatutJustificatif.ACCEPTE : StatutJustificatif.REFUSE;
        if (statut == j.getStatut()) {
            throw new RegleGestionException("Ce justificatif est déjà " + (dto.accepte() ? "accepté." : "refusé."));
        }
        String motif = AdmissionService.vide(dto.motif());
        if (motif == null && (!dto.accepte() || j.getStatut() != StatutJustificatif.DEPOSE)) {
            throw new RegleGestionException("Indiquez le motif de cette décision.");
        }
        contexte.tracer("DECISION_JUSTIFICATIF", "Justificatif", id, j.getStatut().name(), statut + (motif == null ? "" : " ; " + motif));
        j.setStatut(statut);
        j.setDecisionMotif(motif);
        j.setDecideLe(LocalDateTime.now());
        j.setDecideParId(contexte.utilisateurId());
        justificatifRepository.saveAndFlush(j);
        eleveRepository.findById(j.getEleveId()).ifPresent(e -> messagerie.etudiant(e, new Messagerie.Avis(TypeMessage.ABSENCE, TypeNotificationInterne.ABSENCE,
                dto.accepte() ? "Justificatif accepté" : "Justificatif refusé", "Votre justificatif pour " + dates(j)
                        + (dto.accepte() ? " est accepté." : " est refusé.") + (motif == null ? "" : " Motif : " + motif), "/espace-eleve/absences")));
        return presenter(List.of(j)).get(0);
    }

    @Transactional(readOnly = true)
    public AdmissionService.Fichier fichier(UUID id) {
        return lire(justificatif(id));
    }

    @Transactional(readOnly = true)
    public AdmissionService.Fichier monFichier(UUID id) {
        Justificatif j = justificatif(id);
        if (!j.getEleveId().equals(etudiantConnecte().getId())) {
            throw new ResourceNotFoundException("Justificatif", id);
        }
        return lire(j);
    }

    Eleve etudiantConnecte() {
        return eleveRepository.findByUtilisateurId(contexte.utilisateurId())
                .orElseThrow(() -> new RegleGestionException("Ce compte n'est rattaché à aucun dossier d'étudiant."));
    }

    // --- Outils ---

    private Justificatif creer(Eleve eleve, LocalDate debut, LocalDate fin, String motif, MultipartFile fichier) {
        LocalDate jour = LocalDate.now();
        if (debut.isAfter(jour) || debut.isBefore(jour.minusDays(ANCIENNETE_MAX_JOURS))) {
            throw new RegleGestionException("Le premier jour d'absence ne peut pas être dans le futur, ni dater de plus d'un an.");
        }
        if (fin.isBefore(debut) || ChronoUnit.DAYS.between(debut, fin) > DUREE_MAX_JOURS) {
            throw new RegleGestionException("Le dernier jour d'absence suit le premier, de " + DUREE_MAX_JOURS + " jours au plus.");
        }
        String raison = AdmissionService.vide(motif);
        if (raison == null || raison.length() > 500) {
            throw new RegleGestionException("Indiquez la raison de l'absence, en 500 caractères au plus.");
        }
        boolean joint = fichier != null && !fichier.isEmpty();
        Justificatif j = justificatifRepository.saveAndFlush(Justificatif.builder().eleveId(eleve.getId()).debut(debut).fin(fin).motif(raison)
                .fichier(joint ? pieceDeposee.ranger("universite-justificatifs", fichier) : null)
                .nomFichier(joint ? PieceDeposee.nomAffichable(fichier.getOriginalFilename(), "justificatif") : null)
                .statut(StatutJustificatif.DEPOSE).deposeLe(LocalDateTime.now()).deposeParId(contexte.utilisateurId()).build());
        contexte.tracer("DEPOT_JUSTIFICATIF", "Justificatif", j.getId(), null, eleve.getMatricule() + ", " + dates(j));
        return j;
    }

    private AdmissionService.Fichier lire(Justificatif j) {
        if (j.getFichier() == null) {
            throw new RegleGestionException("Aucun document n'est joint à ce justificatif.");
        }
        return new AdmissionService.Fichier(j.getNomFichier(), j.getFichier(), storageService.lire(j.getFichier()));
    }

    private Justificatif justificatif(UUID id) {
        Justificatif j = justificatifRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Justificatif", id));
        securityService.verifierMemeEtablissement(j.getEtablissementId());
        return j;
    }

    private List<JustificatifDto> presenter(Collection<Justificatif> justificatifs) {
        List<UUID> eleveIds = justificatifs.stream().map(Justificatif::getEleveId).distinct().toList();
        Map<UUID, Eleve> eleves = eleveRepository.findAllById(eleveIds).stream().collect(Collectors.toMap(Eleve::getId, Function.identity()));
        List<InscriptionUniversitaire> inscriptions = inscriptionRepository.findByEleveIdIn(eleveIds);
        Map<UUID, List<Ligne>> lignes = calcul.lignes(inscriptions);
        Map<UUID, List<LocalDate>> absences = inscriptions.stream().collect(Collectors.groupingBy(InscriptionUniversitaire::getEleveId,
                Collectors.flatMapping(i -> lignes.getOrDefault(i.getId(), List.of()).stream().filter(Ligne::absent)
                        .map(l -> l.seance().getDebut().toLocalDate()), Collectors.toList())));
        return justificatifs.stream().filter(j -> eleves.containsKey(j.getEleveId())).map(j -> {
            Eleve e = eleves.get(j.getEleveId());
            return new JustificatifDto(j.getId(), e.getId(), e.getMatricule(), e.getNom(), e.getPrenom(), j.getDebut(), j.getFin(), j.getMotif(), j.getNomFichier(),
                    j.getStatut(), j.getDeposeLe(), j.getDecisionMotif(), j.getDecideLe(), contexte.nomComplet(j.getDecideParId()),
                    absences.getOrDefault(e.getId(), List.of()).stream().filter(j::couvre).count());
        }).toList();
    }

    private static String dates(Justificatif j) {
        return j.getDebut().equals(j.getFin()) ? "le " + j.getDebut().format(ControlePlanning.DATE)
                : "la période du " + j.getDebut().format(ControlePlanning.DATE) + " au " + j.getFin().format(ControlePlanning.DATE);
    }
}
