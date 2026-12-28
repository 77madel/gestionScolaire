package com.gestionscolaire.universite.service;

import com.gestionscolaire.universite.model.Droit;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.EleveService;
import com.gestionscolaire.universite.model.Depart;
import com.gestionscolaire.universite.model.EtatDocument;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.MotifDepart;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.TypeDepart;
import com.gestionscolaire.universite.model.TypeDocument;
import com.gestionscolaire.universite.repository.DepartRepository;
import com.gestionscolaire.universite.repository.DocumentOfficielRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.web.DepartDtos.DepartDto;
import com.gestionscolaire.universite.web.DepartDtos.DepartSaisieDto;
import com.gestionscolaire.universite.web.DepartDtos.EtudiantTrouveDto;
import com.gestionscolaire.universite.web.DepartDtos.RetourDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Sorties, suspensions et réintégrations (EF-DOS-05, EF-DOS-06, PR-09, PR-10). Un départ retire l'étudiant des groupes et,
 * tant qu'il dure, des effectifs, des cartes et des inscriptions (cf. SituationService). Ses inscriptions et ses versements
 * restent dans son dossier.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class DepartService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final int SUSPENSION_MAXIMALE_ANNEES = 3;

    private final DepartRepository departRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final EleveRepository eleveRepository;
    private final DocumentOfficielRepository documentRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final EleveService eleveService;
    private final AnneeUniversitaireService anneeService;
    private final StructureService structureService;
    private final GroupeService groupeService;
    private final CarteEtudiantService carteService;
    private final SituationService situationService;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    @Transactional(readOnly = true)
    public List<DepartDto> lister() {
        List<Depart> departs = contexte.perimetre().parEtudiant(departRepository.findByEtablissementIdOrderByDateEffetDescSaisiLeDesc(TenantContext.get()), Depart::getEleveId);
        Map<UUID, Eleve> eleves = eleveRepository.findAllById(departs.stream().map(Depart::getEleveId).distinct().toList()).stream()
                .collect(Collectors.toMap(Eleve::getId, Function.identity()));
        return departs.stream().filter(d -> eleves.containsKey(d.getEleveId())).map(d -> toDto(d, eleves.get(d.getEleveId()))).toList();
    }

    @Transactional(readOnly = true)
    public EtudiantTrouveDto chercher(String matricule) {
        Eleve eleve = eleveRepository.findByMatricule(matricule.trim()).filter(e -> e.getEtablissementId().equals(TenantContext.get()))
                .orElseThrow(() -> new RegleGestionException("Aucun étudiant ne porte le matricule " + matricule.trim() + "."));
        contexte.exigerVisible(eleve);
        Optional<InscriptionUniversitaire> derniere = derniereInscription(eleve.getId());
        return new EtudiantTrouveDto(eleve.getId(), eleve.getMatricule(), eleve.getNom(), eleve.getPrenom(), situationService.situation(eleve),
                derniere.map(i -> structureService.formation(i.getFormationId()).getIntitule()).orElse(null),
                derniere.map(InscriptionUniversitaire::getNiveau).orElse(null),
                derniere.map(i -> anneeService.annee(i.getAnneeId()).getLibelle()).orElse(null),
                derniere.map(i -> premierJour(i, eleve.getId())).orElse(null));
    }

    public DepartDto enregistrer(DepartSaisieDto dto) {
        Eleve eleve = eleveService.findById(dto.eleveId());
        situationService.exigerPresent(eleve);
        InscriptionUniversitaire derniere = derniereInscription(eleve.getId())
                .orElseThrow(() -> new RegleGestionException("Cet étudiant n'a aucune inscription."));
        verifier(dto, premierJour(derniere, eleve.getId()));
        if (dto.motif() == MotifDepart.DIPLOME && documentRepository.findByEleveIdInAndEtat(List.of(eleve.getId()), EtatDocument.VALIDE).stream().noneMatch(d -> d.getType() == TypeDocument.DIPLOME)) {
            throw new RegleGestionException("Aucun diplôme de cet étudiant n'est au registre.");
        }

        boolean sortie = dto.type() == TypeDepart.SORTIE;
        Depart depart = departRepository.saveAndFlush(Depart.builder().eleveId(eleve.getId()).type(dto.type()).motif(dto.motif())
                .dateEffet(dto.dateEffet()).retourPrevu(dto.retourPrevu()).decision(dto.decision().trim())
                .saisiParId(contexte.utilisateurId()).saisiLe(LocalDateTime.now())
                .compteFerme(sortie && dto.motif().fermeLeCompte() && changerCompte(eleve, false)).build());

        List<InscriptionUniversitaire> inscriptions = inscriptionRepository.findByEleveId(eleve.getId());
        // Les groupes d'une année close gardent leur composition.
        inscriptions.stream().filter(i -> anneeService.estOuverte(i.getAnneeId())).forEach(i -> groupeService.libererPlaces(i.getId()));
        if (sortie) {
            eleve.setStatutScolarite(StatutScolarite.SORTI);
            eleveRepository.save(eleve);
            carteService.annuler(inscriptions.stream().map(InscriptionUniversitaire::getId).toList());
        }
        contexte.tracer(sortie ? "SORTIE_ETUDIANT" : "SUSPENSION_ETUDIANT", "Eleve", eleve.getId(), null, eleve.getMatricule()
                + (sortie ? " " + dto.motif() : "") + " le " + dto.dateEffet() + " ; " + depart.getDecision());
        return toDto(depart, eleve);
    }

    private void verifier(DepartSaisieDto dto, LocalDate premierJour) {
        LocalDate jour = LocalDate.now();
        if (dto.dateEffet().isBefore(premierJour) || dto.dateEffet().isAfter(jour)) {
            throw new RegleGestionException("La date se place entre le " + premierJour.format(DATE) + " et aujourd'hui.");
        }
        if (dto.type() == TypeDepart.SORTIE) {
            if (dto.motif() == null || dto.retourPrevu() != null) {
                throw new RegleGestionException("Indiquez le motif de la sortie.");
            }
            if (dto.motif() == MotifDepart.EXCLUSION) {
                contexte.exiger(Droit.DEPARTS_DECIDER, "L'exclusion d'un étudiant");
            }
        } else if (dto.motif() != null || dto.retourPrevu() == null || !dto.retourPrevu().isAfter(dto.dateEffet())
                || dto.retourPrevu().isAfter(jour.plusYears(SUSPENSION_MAXIMALE_ANNEES))) {
            throw new RegleGestionException("Indiquez la date de retour prévue, après le début et dans les " + SUSPENSION_MAXIMALE_ANNEES + " ans.");
        }
    }

    /** Le retour est toujours une décision, même quand la suspension est arrivée à son terme. */
    public DepartDto reintegrer(UUID id, RetourDto dto) {
        Depart depart = departRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Départ", id));
        securityService.verifierMemeEtablissement(depart.getEtablissementId());
        if (depart.getDateRetour() != null) {
            throw new RegleGestionException("Cet étudiant est déjà réintégré.");
        }
        if (dto.date().isBefore(depart.getDateEffet()) || dto.date().isAfter(LocalDate.now())) {
            throw new RegleGestionException("La date de retour se place entre le " + depart.getDateEffet().format(DATE) + " et aujourd'hui.");
        }
        Eleve eleve = eleveService.findById(depart.getEleveId());
        situationService.exigerNonArchive(eleve);
        depart.setDateRetour(dto.date());
        depart.setRetourDecision(dto.decision().trim());
        depart.setRetourParId(contexte.utilisateurId());
        departRepository.saveAndFlush(depart);
        if (depart.getType() == TypeDepart.SORTIE) {
            eleve.setStatutScolarite(StatutScolarite.ACTIF);
            eleveRepository.save(eleve);
            if (depart.isCompteFerme()) {
                changerCompte(eleve, true);
            }
        }
        contexte.tracer("REINTEGRATION_ETUDIANT", "Eleve", eleve.getId(), depart.getType() + " du " + depart.getDateEffet(),
                eleve.getMatricule() + " le " + dto.date() + " ; " + depart.getRetourDecision());
        return toDto(depart, eleve);
    }

    /** Ouvre ou ferme le compte de l'étudiant, s'il en a un ; dit si quelque chose a changé. */
    private boolean changerCompte(Eleve eleve, boolean actif) {
        Utilisateur compte = eleve.getUtilisateur();
        if (compte == null || Boolean.valueOf(actif).equals(compte.getStatutActif())) {
            return false;
        }
        compte.setStatutActif(actif);
        utilisateurRepository.save(compte);
        return true;
    }

    private Optional<InscriptionUniversitaire> derniereInscription(UUID eleveId) {
        return inscriptionRepository.findByEleveId(eleveId).stream().filter(i -> i.getStatut() != StatutInscription.ANNULEE)
                .max(Comparator.comparing(InscriptionUniversitaire::getDateInscription));
    }

    /** Un départ suit la dernière inscription, et le dernier retour. */
    private LocalDate premierJour(InscriptionUniversitaire derniere, UUID eleveId) {
        return Stream.concat(Stream.of(derniere.getDateInscription()), departRepository.findByEleveId(eleveId).stream()
                .map(Depart::getDateRetour).filter(d -> d != null)).max(Comparator.naturalOrder()).orElseThrow();
    }

    private DepartDto toDto(Depart d, Eleve e) {
        return new DepartDto(d.getId(), e.getMatricule(), e.getNom(), e.getPrenom(), d.getType(), d.getMotif(), d.getDateEffet(), d.getRetourPrevu(),
                d.getDecision(), contexte.nomComplet(d.getSaisiParId()), d.getDateRetour(), d.getRetourDecision(), contexte.nomComplet(d.getRetourParId()));
    }
}
