package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.storage.StorageService;
import com.gestionscolaire.universite.model.Candidature;
import com.gestionscolaire.universite.model.CandidaturePiece;
import com.gestionscolaire.universite.model.EtatPiece;
import com.gestionscolaire.universite.model.PieceEtudiant;
import com.gestionscolaire.universite.model.Situation;
import com.gestionscolaire.universite.model.TypeMessage;
import com.gestionscolaire.universite.repository.ArchiveDossierRepository;
import com.gestionscolaire.universite.repository.CampagnePieceRepository;
import com.gestionscolaire.universite.repository.CandidaturePieceRepository;
import com.gestionscolaire.universite.repository.CandidatureRepository;
import com.gestionscolaire.universite.repository.PieceEtudiantRepository;
import com.gestionscolaire.universite.web.DossierDtos.EtatValidite;
import com.gestionscolaire.universite.web.DossierDtos.PieceARenouvelerDto;
import com.gestionscolaire.universite.web.DossierDtos.PieceDossierDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Pièces numérisées du dossier et leur fin de validité (EF-DOS-08). */
@Service
@RequiredArgsConstructor
@Transactional
public class PieceEtudiantService {

    static final String DOSSIER = "universite-dossiers";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final PieceEtudiantRepository pieceRepository;
    private final CandidatureRepository candidatureRepository;
    private final CandidaturePieceRepository candidaturePieceRepository;
    private final CampagnePieceRepository campagnePieceRepository;
    private final ArchiveDossierRepository archiveRepository;
    private final EleveRepository eleveRepository;
    private final SituationService situationService;
    private final PieceDeposee pieceDeposee;
    private final StorageService storageService;
    private final SecurityService securityService;
    private final Contacts contacts;
    private final Messagerie messagerie;
    private final DossierEtudiant dossiers;
    private final ContexteUniversite contexte;

    @Transactional(readOnly = true)
    public List<PieceDossierDto> lister(UUID eleveId) {
        dossiers.lire(eleveId);
        int alerte = dossiers.reglage().getAlerteJours();
        List<PieceDossierDto> pieces = new ArrayList<>(pieceRepository.findByEleveIdOrderByDeposeeLeDesc(eleveId).stream()
                .map(p -> new PieceDossierDto(p.getId(), p.getLibelle(), p.getNomFichier(), p.getValableJusquAu(), etat(p, alerte), p.getDeposeeLe(), contexte.nomComplet(p.getDeposeeParId()), false)).toList());
        for (Candidature c : candidatureRepository.findByEleveIdInOrderByNumeroAsc(List.of(eleveId))) {
            for (CandidaturePiece p : candidaturePieceRepository.findByCandidatureId(c.getId())) {
                if (p.getEtat() != EtatPiece.REJETEE) {
                    String libelle = campagnePieceRepository.findById(p.getPieceId()).map(x -> x.getIntitule()).orElse(p.getNomFichier());
                    pieces.add(new PieceDossierDto(p.getId(), libelle, p.getNomFichier(), null, EtatValidite.SANS_FIN, c.getCreeeLe(), null, true));
                }
            }
        }
        return pieces;
    }

    private static EtatValidite etat(PieceEtudiant p, int alerteJours) {
        LocalDate jour = LocalDate.now();
        if (p.getRemplaceeLe() != null) {
            return EtatValidite.REMPLACEE;
        }
        if (p.getValableJusquAu() == null) {
            return EtatValidite.SANS_FIN;
        }
        return p.getValableJusquAu().isBefore(jour) ? EtatValidite.EXPIREE : p.getValableJusquAu().isAfter(jour.plusDays(alerteJours)) ? EtatValidite.VALABLE : EtatValidite.BIENTOT;
    }

    /** Une pièce du même nom prend la place de la précédente, qui reste au dossier. */
    public List<PieceDossierDto> deposer(UUID eleveId, String libelle, LocalDate jusquAu, MultipartFile fichier) {
        Eleve eleve = dossiers.modifiable(eleveId);
        String nom = AdmissionService.vide(libelle);
        if (nom == null || nom.length() > 100) {
            throw new RegleGestionException("Donnez un nom à cette pièce, en 100 caractères au plus.");
        }
        pieceRepository.findByEleveIdOrderByDeposeeLeDesc(eleveId).stream().filter(p -> p.getRemplaceeLe() == null && DossierEtudiant.cle(p.getLibelle()).equals(DossierEtudiant.cle(nom)))
                .forEach(p -> p.setRemplaceeLe(LocalDateTime.now()));
        PieceEtudiant piece = pieceRepository.save(PieceEtudiant.builder().eleveId(eleveId).libelle(nom).fichier(pieceDeposee.ranger(DOSSIER, fichier))
                .nomFichier(PieceDeposee.nomAffichable(fichier.getOriginalFilename(), nom)).valableJusquAu(jusquAu).deposeeLe(LocalDateTime.now()).deposeeParId(contexte.utilisateurId()).build());
        contexte.tracer("AJOUT_PIECE_DOSSIER", "Eleve", eleveId, null, decrire(eleve, piece));
        return lister(eleveId);
    }

    public List<PieceDossierDto> changerValidite(UUID id, LocalDate jusquAu) {
        PieceEtudiant piece = piece(id);
        Eleve eleve = dossiers.modifiable(piece.getEleveId());
        String avant = decrire(eleve, piece);
        if (!Objects.equals(piece.getValableJusquAu(), jusquAu)) {
            piece.setValableJusquAu(jusquAu);
            piece.setRappeleeLe(null);
            contexte.tracer("VALIDITE_PIECE_DOSSIER", "Eleve", eleve.getId(), avant, decrire(eleve, piece));
        }
        return lister(eleve.getId());
    }

    /** Une pièce qui prouve un changement d'identité reste au dossier. */
    public void retirer(UUID id) {
        PieceEtudiant piece = piece(id);
        Eleve eleve = dossiers.modifiable(piece.getEleveId());
        if (pieceRepository.prouveUneModification(id)) {
            throw new RegleGestionException("Cette pièce prouve un changement d'identité : elle reste au dossier.");
        }
        pieceRepository.delete(piece);
        pieceDeposee.effacer(piece.getFichier());
        contexte.tracer("RETRAIT_PIECE_DOSSIER", "Eleve", eleve.getId(), decrire(eleve, piece), null);
    }

    public record Fichier(String nom, String chemin, byte[] contenu) {
    }

    /** Lit une pièce du dossier ou de la candidature de l'étudiant. */
    @Transactional(readOnly = true)
    public Fichier fichier(UUID eleveId, UUID id) {
        dossiers.lire(eleveId);
        PieceEtudiant piece = pieceRepository.findById(id).filter(p -> p.getEleveId().equals(eleveId)).orElse(null);
        if (piece != null) {
            return new Fichier(piece.getNomFichier(), piece.getFichier(), storageService.lire(piece.getFichier()));
        }
        CandidaturePiece depot = candidaturePieceRepository.findById(id)
                .filter(p -> candidatureRepository.findById(p.getCandidatureId()).filter(c -> eleveId.equals(c.getEleveId())).isPresent())
                .orElseThrow(() -> new ResourceNotFoundException("Pièce", id));
        return new Fichier(depot.getNomFichier(), depot.getFichier(), storageService.lire(depot.getFichier()));
    }

    /** Pièces expirées ou proches de l'être, des étudiants présents ou suspendus. */
    @Transactional(readOnly = true)
    public List<PieceARenouvelerDto> aRenouveler() {
        int alerte = dossiers.reglage().getAlerteJours();
        List<PieceEtudiant> pieces = contexte.perimetre().parEtudiant(echeantes(alerte), PieceEtudiant::getEleveId);
        Map<UUID, Eleve> eleves = suivis(pieces);
        Map<UUID, Contacts.Personne> personnes = contacts.etudiants(eleves.values()).stream().collect(Collectors.toMap(Contacts.Personne::eleveId, Function.identity()));
        return pieces.stream().filter(p -> eleves.containsKey(p.getEleveId())).map(p -> {
            Contacts.Personne x = personnes.get(p.getEleveId());
            return new PieceARenouvelerDto(p.getId(), p.getEleveId(), x.matricule(), x.nomComplet(), x.telephone(), p.getLibelle(), p.getValableJusquAu(), etat(p, alerte), p.getRappeleeLe());
        }).toList();
    }

    /** Chaque matin : l'étudiant présent est prévenu une fois par pièce. */
    public void rappeler() {
        List<PieceEtudiant> pieces = echeantes(dossiers.reglage().getAlerteJours()).stream().filter(p -> p.getRappeleeLe() == null).toList();
        Map<UUID, Eleve> presents = situationService.presents(suivis(pieces).values());
        for (PieceEtudiant p : pieces) {
            Eleve eleve = presents.get(p.getEleveId());
            if (eleve != null) {
                boolean finie = p.getValableJusquAu().isBefore(LocalDate.now());
                messagerie.etudiant(eleve, new Messagerie.Avis(TypeMessage.DOSSIER, TypeNotificationInterne.INFO, "Pièce à renouveler",
                        "Ta pièce « " + p.getLibelle() + " » " + (finie ? "n'est plus valable depuis le " : "n'est valable que jusqu'au ") + p.getValableJusquAu().format(DATE) + ". Apporte la nouvelle à la scolarité.",
                        "/espace-eleve/dossier"));
                p.setRappeleeLe(LocalDateTime.now());
            }
        }
    }

    private List<PieceEtudiant> echeantes(int alerteJours) {
        return pieceRepository.findByEtablissementIdAndRemplaceeLeIsNullAndValableJusquAuLessThanEqualOrderByValableJusquAu(TenantContext.get(), LocalDate.now().plusDays(alerteJours));
    }

    /** Étudiants de ces pièces, sauf les sortis et les dossiers archivés. */
    private Map<UUID, Eleve> suivis(List<PieceEtudiant> pieces) {
        List<Eleve> eleves = eleveRepository.findAllById(pieces.stream().map(PieceEtudiant::getEleveId).distinct().toList());
        List<UUID> archives = archiveRepository.findAllById(eleves.stream().map(Eleve::getId).toList()).stream().map(a -> a.getEleveId()).toList();
        Map<UUID, Situation> situations = situationService.situations(eleves);
        return eleves.stream().filter(e -> situations.get(e.getId()) != Situation.SORTI && !archives.contains(e.getId())).collect(Collectors.toMap(Eleve::getId, Function.identity()));
    }

    private PieceEtudiant piece(UUID id) {
        PieceEtudiant piece = pieceRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Pièce", id));
        securityService.verifierMemeEtablissement(piece.getEtablissementId());
        return piece;
    }

    private static String decrire(Eleve eleve, PieceEtudiant p) {
        return eleve.getMatricule() + " ; " + p.getLibelle() + (p.getValableJusquAu() == null ? "" : ", valable jusqu'au " + p.getValableJusquAu().format(DATE));
    }
}
