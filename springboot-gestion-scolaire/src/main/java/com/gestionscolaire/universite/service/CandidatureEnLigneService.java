package com.gestionscolaire.universite.service;

import com.gestionscolaire.controller.VitrinePubliqueController;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.gateway.EmailGateway;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.repository.EtablissementRepository;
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

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Candidature déposée par le candidat (EF-ADM-02). Il n'a pas de compte DoniSo : il revient à son dossier
 * avec son numéro et un code de 60 bits tiré au hasard, trop long pour être deviné. L'établissement est
 * posé dans TenantContext par le contrôleur, puisque l'appel ne porte aucun jeton.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class CandidatureEnLigneService {

    /** Sans I, O, 0 ni 1, que l'on confond en recopiant. */
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int LONGUEUR_CODE = 12;
    /** Garde-fou contre un robot : au-delà, les dossiers existants restent accessibles. */
    private static final int OUVERTURES_PAR_HEURE = 200;
    private static final SecureRandom HASARD = new SecureRandom();

    private final EtablissementRepository etablissementRepository;
    private final CampagneRepository campagneRepository;
    private final CampagnePieceRepository pieceRepository;
    private final CandidatureRepository candidatureRepository;
    private final AdmissionService admissionService;
    private final AnneeUniversitaireService anneeService;
    private final StructureService structureService;
    private final EmailGateway emailGateway;
    private final ContexteUniversite contexte;

    // --- Adresse publique ---

    /** Université désignée par une adresse publique : son nom en minuscules avec des tirets, ou son identifiant. */
    @Transactional(readOnly = true)
    public UUID universite(String identifiant) {
        Optional<Etablissement> trouvee;
        try {
            trouvee = etablissementRepository.findById(UUID.fromString(identifiant));
        } catch (IllegalArgumentException pasUnUuid) {
            List<Etablissement> homonymes = universites(VitrinePubliqueController.slugifier(identifiant));
            trouvee = homonymes.size() == 1 ? Optional.of(homonymes.get(0)) : Optional.empty();
        }
        return trouvee.filter(CandidatureEnLigneService::estUniversiteActive).map(Etablissement::getId)
                .orElseThrow(() -> new ResourceNotFoundException("Cette page de candidature n'existe pas."));
    }

    /** Le nom si aucune autre université ne le porte, sinon l'identifiant. */
    @Transactional(readOnly = true)
    public String identifiantPublic() {
        Etablissement universite = etablissementRepository.findById(TenantContext.get()).orElseThrow();
        String nom = VitrinePubliqueController.slugifier(universite.getNom());
        return !nom.isEmpty() && universites(nom).size() == 1 ? nom : universite.getId().toString();
    }

    private List<Etablissement> universites(String nom) {
        return etablissementRepository.findAll().stream().filter(CandidatureEnLigneService::estUniversiteActive)
                .filter(e -> VitrinePubliqueController.slugifier(e.getNom()).equals(nom)).toList();
    }

    private static boolean estUniversiteActive(Etablissement e) {
        return e.isStatutActif() && e.getProfil().moduleActif(Module.LMD);
    }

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
        return new AccueilDto(nomUniversite(), campagnes);
    }

    public AccesDto ouvrir(OuvertureDto dto) {
        Campagne campagne = campagneRepository.findById(dto.campagneId())
                .filter(c -> c.isEnLigne() && c.getEtablissementId().equals(TenantContext.get()))
                .orElseThrow(() -> new ResourceNotFoundException("Campagne", dto.campagneId()));
        if (candidatureRepository.countByCampagneIdAndEnLigneTrueAndCreeeLeAfter(campagne.getId(), LocalDateTime.now().minusHours(1))
                >= OUVERTURES_PAR_HEURE) {
            throw new RegleGestionException("Trop de dossiers viennent d'être ouverts pour cette formation : réessayez dans une heure.");
        }
        String code = tirerCode();
        Candidature candidature = admissionService.creerEnLigne(campagne.getId(), new CandidatureSaisieDto(dto.nom(), dto.prenom(), null, null,
                null, null, dto.telephone(), dto.email(), null, null, null, null, null, null, null, null, null, null, null), empreinte(code));
        if (candidature.getEmail() != null) {
            emailGateway.envoyer(candidature.getEmail(), "Votre candidature " + candidature.getNumero(), "Bonjour " + candidature.getPrenom() + " "
                    + candidature.getNom() + ",\n\nVotre dossier est ouvert. Pour le reprendre :\nNuméro : " + candidature.getNumero()
                    + "\nCode d'accès : " + code + "\n\nIl n'est pas encore envoyé : complétez-le avant la fin de la campagne.\n\n" + nomUniversite());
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
        String code = tirerCode();
        candidature.setCodeEmpreinte(empreinte(code));
        candidatureRepository.save(candidature);
        contexte.tracer("NOUVEAU_CODE_CANDIDATURE", "Candidature", candidatureId, null, candidature.getNumero());
        return new AccesDto(candidature.getNumero(), code);
    }

    // --- Aides ---

    private Candidature authentifier(String numero, String code) {
        return candidatureRepository.findByEtablissementIdAndNumeroAndEnLigneTrue(TenantContext.get(), numero.trim().toUpperCase(Locale.ROOT))
                .filter(c -> MessageDigest.isEqual(c.getCodeEmpreinte().getBytes(StandardCharsets.US_ASCII),
                        empreinte(code).getBytes(StandardCharsets.US_ASCII)))
                .orElseThrow(() -> new RegleGestionException("Numéro de dossier ou code d'accès incorrect."));
    }

    private Candidature brouillon(String numero, String code) {
        Candidature candidature = authentifier(numero, code);
        if (candidature.getStatut() != StatutCandidature.BROUILLON) {
            throw new RegleGestionException("Votre dossier est déjà envoyé : il ne se modifie plus.");
        }
        return candidature;
    }

    private static String tirerCode() {
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < LONGUEUR_CODE; i++) {
            if (i > 0 && i % 4 == 0) {
                code.append('-');
            }
            code.append(ALPHABET.charAt(HASARD.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }

    private static String empreinte(String code) {
        String saisi = code.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(saisi.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Un inconnu ne rattache pas son dossier à un étudiant existant : l'agent le fait s'il y a lieu. */
    private static CandidatureSaisieDto sansMatricule(CandidatureSaisieDto d) {
        return new CandidatureSaisieDto(d.nom(), d.prenom(), d.dateNaissance(), d.lieuNaissance(), d.sexe(), d.nationalite(), d.telephone(),
                d.email(), d.adresse(), d.garantNom(), d.garantLien(), d.garantTelephone(), d.diplome(), d.diplomeNumero(), d.diplomeSerie(),
                d.diplomeAnnee(), d.diplomeMention(), d.diplomeMoyenne(), null);
    }

    private String nomUniversite() {
        return etablissementRepository.findById(TenantContext.get()).map(Etablissement::getNom).orElseThrow();
    }

    private static DossierDto toDto(CandidatureDto c) {
        return new DossierDto(c.numero(), c.statut(), c.campagne().formationIntitule(), c.campagne().niveau(), c.campagne().fin(),
                c.campagne().ouverte(), sansMatricule(c.dossier()), c.pieces(), c.manques(), c.motifDecision());
    }
}
