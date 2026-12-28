package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.storage.StorageService;
import com.gestionscolaire.universite.model.Sanction;
import com.gestionscolaire.universite.model.TypeSanction;
import com.gestionscolaire.universite.repository.SanctionRepository;
import com.gestionscolaire.universite.web.DossierDtos.SanctionDto;
import com.gestionscolaire.universite.web.DossierDtos.SanctionSaisieDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Sanctions disciplinaires, réservées aux comptes habilités ; chaque lecture est au journal (EF-DOS-07, ENF-DCP-06). */
@Service
@RequiredArgsConstructor
@Transactional
public class SanctionService {

    private final SanctionRepository sanctionRepository;
    private final EleveRepository eleveRepository;
    private final PieceDeposee pieceDeposee;
    private final StorageService storageService;
    private final SecurityService securityService;
    private final AlertePresence alerte;
    private final DossierEtudiant dossiers;
    private final ContexteUniversite contexte;

    /** eleveId : null pour toute l'université. */
    public List<SanctionDto> lister(UUID eleveId) {
        if (eleveId == null) {
            contexte.tracer("CONSULTATION_SANCTIONS", "Etablissement", TenantContext.get(), null, "Liste des sanctions");
            return presenter(contexte.perimetre().parEtudiant(sanctionRepository.findByEtablissementIdOrderByDecideeLeDescSaisieLeDesc(TenantContext.get()), Sanction::getEleveId));
        }
        Eleve eleve = dossiers.lire(eleveId);
        contexte.tracer("CONSULTATION_SANCTIONS", "Eleve", eleveId, null, eleve.getMatricule());
        return presenter(sanctionRepository.findByEleveIdOrderByDecideeLeDescSaisieLeDesc(eleveId));
    }

    public SanctionDto saisir(SanctionSaisieDto dto) {
        Eleve eleve = dossiers.modifiable(dto.eleveId());
        String precision = AdmissionService.vide(dto.precision());
        if (dto.type() == TypeSanction.AUTRE && precision == null) {
            throw new RegleGestionException("Précisez la sanction.");
        }
        if (dto.type().aDesDates()) {
            if (dto.debut() == null || dto.fin() == null) {
                throw new RegleGestionException("Indiquez le début et la fin de cette sanction.");
            }
            if (dto.fin().isBefore(dto.debut())) {
                throw new RegleGestionException("La fin de la sanction vient avant son début.");
            }
        }
        boolean dates = dto.type().aDesDates();
        Sanction s = sanctionRepository.save(Sanction.builder().eleveId(eleve.getId()).type(dto.type()).precisionType(dto.type() == TypeSanction.AUTRE ? precision : null).instance(dto.instance().trim())
                .decideeLe(dto.decideeLe()).faits(dto.faits().trim()).decision(dto.decision().trim()).debut(dates ? dto.debut() : null).fin(dates ? dto.fin() : null)
                .saisieLe(LocalDateTime.now()).saisieParId(contexte.utilisateurId()).build());
        // Le journal, que d'autres lisent, ne dit ni les faits ni la décision.
        contexte.tracer("SAISIE_SANCTION", "Sanction", s.getId(), null, eleve.getMatricule());
        if (eleve.getUtilisateur() != null) {
            alerte.creer(eleve.getUtilisateur(), TypeNotificationInterne.INFO, "Décision disciplinaire", "Une décision disciplinaire est enregistrée dans ton dossier. Adresse-toi à la scolarité pour en prendre connaissance.",
                    "/espace-eleve/dossier");
        }
        return presenter(List.of(s)).get(0);
    }

    /** Décision signée ou procès-verbal du conseil. */
    public SanctionDto joindre(UUID id, MultipartFile fichier) {
        Sanction s = sanction(id);
        Eleve eleve = dossiers.modifiable(s.getEleveId());
        String chemin = pieceDeposee.ranger("universite-sanctions", fichier);
        if (s.getFichier() != null) {
            pieceDeposee.effacer(s.getFichier());
        }
        s.setFichier(chemin);
        s.setNomFichier(PieceDeposee.nomAffichable(fichier.getOriginalFilename(), "decision"));
        contexte.tracer("DOCUMENT_SANCTION", "Sanction", id, null, eleve.getMatricule());
        return presenter(List.of(s)).get(0);
    }

    public PieceEtudiantService.Fichier fichier(UUID id) {
        Sanction s = sanction(id);
        if (s.getFichier() == null) {
            throw new ResourceNotFoundException("Document", id);
        }
        contexte.tracer("CONSULTATION_SANCTIONS", "Sanction", id, null, dossiers.lire(s.getEleveId()).getMatricule());
        return new PieceEtudiantService.Fichier(s.getNomFichier(), s.getFichier(), storageService.lire(s.getFichier()));
    }

    public SanctionDto annuler(UUID id, String motif) {
        Sanction s = sanction(id);
        Eleve eleve = dossiers.modifiable(s.getEleveId());
        if (s.getAnnuleeLe() != null) {
            throw new RegleGestionException("Cette sanction est déjà annulée.");
        }
        s.setAnnuleeLe(LocalDateTime.now());
        s.setAnnuleeParId(contexte.utilisateurId());
        s.setAnnulationMotif(motif.trim());
        contexte.tracer("ANNULATION_SANCTION", "Sanction", id, null, eleve.getMatricule());
        if (eleve.getUtilisateur() != null) {
            alerte.creer(eleve.getUtilisateur(), TypeNotificationInterne.INFO, "Décision disciplinaire annulée", "Une décision disciplinaire de ton dossier est annulée.", "/espace-eleve/dossier");
        }
        return presenter(List.of(s)).get(0);
    }

    private Sanction sanction(UUID id) {
        Sanction s = sanctionRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Sanction", id));
        securityService.verifierMemeEtablissement(s.getEtablissementId());
        return s;
    }

    private List<SanctionDto> presenter(List<Sanction> sanctions) {
        Map<UUID, Eleve> eleves = eleveRepository.findAllById(sanctions.stream().map(Sanction::getEleveId).distinct().toList()).stream().collect(Collectors.toMap(Eleve::getId, Function.identity()));
        return sanctions.stream().filter(s -> eleves.containsKey(s.getEleveId())).map(s -> {
            Eleve e = eleves.get(s.getEleveId());
            return new SanctionDto(s.getId(), e.getId(), e.getMatricule(), DossierEtudiant.nom(e), s.getType(), s.getPrecisionType(), s.getInstance(), s.getDecideeLe(), s.getFaits(), s.getDecision(), s.getDebut(), s.getFin(),
                    s.getNomFichier(), s.getSaisieLe(), contexte.nomComplet(s.getSaisieParId()), s.getAnnuleeLe(), contexte.nomComplet(s.getAnnuleeParId()), s.getAnnulationMotif());
        }).toList();
    }
}
