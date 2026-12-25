package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.gateway.EmailGateway;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.Campagne;
import com.gestionscolaire.universite.model.Candidature;
import com.gestionscolaire.universite.model.EtatPiece;
import com.gestionscolaire.universite.model.StatutCandidature;
import com.gestionscolaire.universite.repository.CampagnePieceRepository;
import com.gestionscolaire.universite.repository.CampagneRepository;
import com.gestionscolaire.universite.repository.CandidatureRepository;
import com.gestionscolaire.universite.web.CandidatureEnLigneDto.AccesDto;
import com.gestionscolaire.universite.web.CandidatureEnLigneDto.AccueilDto;
import com.gestionscolaire.universite.web.CandidatureEnLigneDto.CampagnePubliqueDto;
import com.gestionscolaire.universite.web.CandidatureEnLigneDto.DossierDto;
import com.gestionscolaire.universite.web.CandidatureEnLigneDto.OuvertureDto;
import com.gestionscolaire.universite.web.ScolariteDto.CandidatureDto;
import com.gestionscolaire.universite.web.ScolariteDto.CandidatureSaisieDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Candidature déposée par le candidat (EF-ADM-02). Il n'a pas de compte DoniSo : il revient à son dossier
 * avec son numéro et un code (cf. AccesPublic, qui pose aussi l'établissement dans TenantContext).
 */
@Service
@RequiredArgsConstructor
@Transactional
public class CandidatureEnLigneService {

    /** Garde-fou contre un robot : au-delà, les dossiers existants restent accessibles. */
    private static final int OUVERTURES_PAR_HEURE = 200;

    private final CampagneRepository campagneRepository;
    private final CampagnePieceRepository pieceRepository;
    private final CandidatureRepository candidatureRepository;
    private final AdmissionService admissionService;
    private final AnneeUniversitaireService anneeService;
    private final StructureService structureService;
    private final EmailGateway emailGateway;
    private final AccesPublic accesPublic;
    private final ContexteUniversite contexte;

    // --- Candidat ---

    @Transactional(readOnly = true)
    public AccueilDto accueil() {
        LocalDate jour = LocalDate.now();
        List<CampagnePubliqueDto> campagnes = campagneRepository
                .findByEtablissementIdAndEnLigneTrueAndDebutLessThanEqualAndFinGreaterThanEqual(TenantContext.get(), jour, jour).stream()
                .filter(c -> !anneeService.estCloturee(c.getAnneeId()))
                .map(c -> new CampagnePubliqueDto(c.getId(), structureService.formation(c.getFormationId()).getIntitule(), c.getNiveau(),
                        anneeService.annee(c.getAnneeId()).getLibelle(), c.getFin(),
                        pieceRepository.findByCampagneIdOrderByIntitule(c.getId()).stream()
                                .map(p -> p.getIntitule() + (p.isObligatoire() ? "" : " (facultatif)")).toList()))
                .sorted(Comparator.comparing(CampagnePubliqueDto::formation).thenComparing(CampagnePubliqueDto::niveau)).toList();
        return new AccueilDto(accesPublic.nomUniversite(), campagnes);
    }

    public AccesDto ouvrir(OuvertureDto dto) {
        Campagne campagne = campagneRepository.findById(dto.campagneId())
                .filter(c -> c.isEnLigne() && c.getEtablissementId().equals(TenantContext.get()))
                .orElseThrow(() -> new ResourceNotFoundException("Campagne", dto.campagneId()));
        if (candidatureRepository.countByCampagneIdAndEnLigneTrueAndCreeeLeAfter(campagne.getId(), LocalDateTime.now().minusHours(1))
                >= OUVERTURES_PAR_HEURE) {
            throw new RegleGestionException("Trop de dossiers viennent d'être ouverts pour cette formation : réessayez dans une heure.");
        }
        String code = AccesPublic.tirerCode();
        Candidature candidature = admissionService.creerEnLigne(campagne.getId(), new CandidatureSaisieDto(dto.nom(), dto.prenom(), null, null,
                null, null, dto.telephone(), dto.email(), null, null, null, null, null, null, null, null, null, null, null), AccesPublic.empreinte(code));
        if (candidature.getEmail() != null) {
            emailGateway.envoyer(candidature.getEmail(), "Votre candidature " + candidature.getNumero(), "Bonjour " + candidature.getPrenom() + " "
                    + candidature.getNom() + ",\n\nVotre dossier est ouvert. Pour le reprendre :\nNuméro : " + candidature.getNumero()
                    + "\nCode d'accès : " + code + "\n\nIl n'est pas encore envoyé : complétez-le avant la fin de la campagne.\n\n" + accesPublic.nomUniversite());
        }
        return new AccesDto(candidature.getNumero(), code);
    }

    @Transactional(readOnly = true)
    public DossierDto dossier(String numero, String code) {
        return toDto(admissionService.detail(authentifier(numero, code).getId()));
    }

    public DossierDto enregistrer(String numero, String code, CandidatureSaisieDto dto) {
        return toDto(admissionService.modifier(brouillon(numero, code).getId(), sansMatricule(dto)));
    }

    /** Une pièce se dépose tant que le dossier n'est pas envoyé ; ensuite, seule une pièce rejetée se remplace. */
    public DossierDto deposer(String numero, String code, UUID pieceId, MultipartFile fichier) {
        Candidature candidature = authentifier(numero, code);
        boolean rejetee = candidature.getStatut() == StatutCandidature.SOUMISE && admissionService.detail(candidature.getId()).pieces().stream()
                .anyMatch(p -> p.pieceId().equals(pieceId) && p.etat() == EtatPiece.REJETEE);
        if (candidature.getStatut() != StatutCandidature.BROUILLON && !rejetee) {
            throw new RegleGestionException("Votre dossier est envoyé : cette pièce ne se remplace plus.");
        }
        return toDto(admissionService.deposerPiece(candidature.getId(), pieceId, fichier));
    }

    public DossierDto envoyer(String numero, String code) {
        // Les ressemblances avec d'autres dossiers sont signalées à l'agent qui examine, pas au candidat.
        return toDto(admissionService.soumettre(brouillon(numero, code).getId(), true));
    }

    // --- Agent ---

    public AccesDto nouveauCode(UUID candidatureId) {
        Candidature candidature = admissionService.candidature(candidatureId);
        if (!candidature.isEnLigne()) {
            throw new RegleGestionException("Ce dossier a été saisi par l'université : il n'a pas de code d'accès.");
        }
        String code = AccesPublic.tirerCode();
        candidature.setCodeEmpreinte(AccesPublic.empreinte(code));
        candidatureRepository.save(candidature);
        contexte.tracer("NOUVEAU_CODE_CANDIDATURE", "Candidature", candidatureId, null, candidature.getNumero());
        return new AccesDto(candidature.getNumero(), code);
    }

    // --- Aides ---

    private Candidature authentifier(String numero, String code) {
        return candidatureRepository.findByEtablissementIdAndNumeroAndEnLigneTrue(TenantContext.get(), numero.trim().toUpperCase(Locale.ROOT))
                .filter(c -> AccesPublic.correspond(code, c.getCodeEmpreinte()))
                .orElseThrow(() -> new RegleGestionException("Numéro de dossier ou code d'accès incorrect."));
    }

    private Candidature brouillon(String numero, String code) {
        Candidature candidature = authentifier(numero, code);
        if (candidature.getStatut() != StatutCandidature.BROUILLON) {
            throw new RegleGestionException("Votre dossier est déjà envoyé : il ne se modifie plus.");
        }
        return candidature;
    }

    /** Un inconnu ne rattache pas son dossier à un étudiant existant : l'agent le fait s'il y a lieu. */
    private static CandidatureSaisieDto sansMatricule(CandidatureSaisieDto d) {
        return new CandidatureSaisieDto(d.nom(), d.prenom(), d.dateNaissance(), d.lieuNaissance(), d.sexe(), d.nationalite(), d.telephone(),
                d.email(), d.adresse(), d.garantNom(), d.garantLien(), d.garantTelephone(), d.diplome(), d.diplomeNumero(), d.diplomeSerie(),
                d.diplomeAnnee(), d.diplomeMention(), d.diplomeMoyenne(), null);
    }

    private static DossierDto toDto(CandidatureDto c) {
        return new DossierDto(c.numero(), c.statut(), c.campagne().formationIntitule(), c.campagne().niveau(), c.campagne().fin(),
                c.campagne().ouverte(), sansMatricule(c.dossier()), c.pieces(), c.manques(), c.motifDecision());
    }
}
