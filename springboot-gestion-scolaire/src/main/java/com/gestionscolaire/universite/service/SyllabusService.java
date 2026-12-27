package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.universite.model.Droit;
import com.gestionscolaire.universite.model.Ec;
import com.gestionscolaire.universite.model.Formation;
import com.gestionscolaire.universite.model.Maquette;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.Syllabus;
import com.gestionscolaire.universite.model.Ue;
import com.gestionscolaire.universite.repository.EcRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.MaquetteRepository;
import com.gestionscolaire.universite.repository.SyllabusRepository;
import com.gestionscolaire.universite.repository.UeRepository;
import com.gestionscolaire.universite.web.ProgrammeDtos.SyllabusDto;
import com.gestionscolaire.universite.web.ProgrammeDtos.SyllabusSaisieDto;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Programme détaillé de chaque EC (EF-MAQ-09). Il s'écrit à tout moment, même quand la maquette est validée : il décrit le
 * cours sans changer ni les crédits, ni les coefficients.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class SyllabusService {

    private final SyllabusRepository syllabusRepository;
    private final EcRepository ecRepository;
    private final UeRepository ueRepository;
    private final MaquetteRepository maquetteRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final StructureService structureService;
    private final ReferentielPlanning referentiel;
    private final ReferentielNotes referentielNotes;
    private final JustificatifService justificatifService;
    private final PlanningService planningService;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    @Transactional(readOnly = true)
    public SyllabusDto lire(UUID ecId) {
        Ec ec = visible(ecId);
        return presenter(ec, ueRepository.findById(ec.getUeId()).orElseThrow(), maquetteRepository.findById(ec.getMaquetteId()).orElseThrow(), syllabusRepository.findById(ecId).orElse(null), modifiable(ec));
    }

    public SyllabusDto enregistrer(UUID ecId, SyllabusSaisieDto dto) {
        Ec ec = visible(ecId);
        if (!modifiable(ec)) {
            throw new AccessDeniedException("Seul un enseignant de ce cours, ou la personne qui compose les maquettes, écrit son programme.");
        }
        Syllabus actuel = syllabusRepository.findById(ecId).orElse(null);
        Syllabus nouveau = Syllabus.builder().ecId(ecId).objectifs(AdmissionService.vide(dto.objectifs())).plan(AdmissionService.vide(dto.plan())).evaluation(AdmissionService.vide(dto.evaluation()))
                .bibliographie(AdmissionService.vide(dto.bibliographie())).modifieLe(LocalDateTime.now()).modifieParId(contexte.utilisateurId()).build();
        if (!nouveau.vide()) {
            syllabusRepository.saveAndFlush(nouveau);
        } else if (actuel != null) {
            syllabusRepository.delete(actuel);
            syllabusRepository.flush();
        }
        contexte.tracer("PROGRAMME_EC", "Ec", ecId, null, ec.getCode() + (nouveau.vide() ? " : programme retiré" : " : programme enregistré"));
        return lire(ecId);
    }

    @Transactional(readOnly = true)
    public PlanningService.Document fiche(UUID ecId) {
        return DocumentSyllabus.fiche(planningService.etablissement().getNom(), lire(ecId));
    }

    @Transactional(readOnly = true)
    public PlanningService.Document livret(UUID maquetteId) {
        Maquette maquette = maquetteRepository.findById(maquetteId).orElseThrow(() -> new ResourceNotFoundException("Maquette", maquetteId));
        securityService.verifierMemeEtablissement(maquette.getEtablissementId());
        Formation formation = structureService.formation(maquette.getFormationId());
        Map<UUID, Ue> ues = ueRepository.findByMaquetteIdOrderBySemestreAscCodeAsc(maquetteId).stream().collect(Collectors.toMap(Ue::getId, Function.identity()));
        List<Ec> ecs = ecRepository.findByMaquetteIdOrderByCodeAsc(maquetteId).stream()
                .sorted(Comparator.comparing((Ec ec) -> ues.get(ec.getUeId()).getSemestre()).thenComparing(ec -> ues.get(ec.getUeId()).getCode()).thenComparing(Ec::getCode)).toList();
        Map<UUID, Syllabus> programmes = syllabusRepository.findAllById(ecs.stream().map(Ec::getId).toList()).stream().collect(Collectors.toMap(Syllabus::getEcId, Function.identity()));
        return DocumentSyllabus.livret(planningService.etablissement().getNom(), formation.getIntitule(), formation.getCode(), maquette.getPromotion(),
                ecs.stream().map(ec -> presenter(ec, ues.get(ec.getUeId()), maquette, programmes.get(ec.getId()), false)).toList());
    }

    /** L'étudiant ne lit que les programmes de ses formations. */
    private Ec visible(UUID ecId) {
        Ec ec = referentiel.ec(ecId);
        if (contexte.utilisateur().getRole() == Role.ELEVE) {
            UUID formation = maquetteRepository.findById(ec.getMaquetteId()).orElseThrow().getFormationId();
            boolean sienne = referentielNotes.valide(ec) && inscriptionRepository.findByEleveId(justificatifService.etudiantConnecte().getId()).stream()
                    .anyMatch(i -> i.getStatut() == StatutInscription.VALIDEE && i.getFormationId().equals(formation));
            if (!sienne) {
                throw new ResourceNotFoundException("EC", ecId);
            }
        }
        return ec;
    }

    private boolean modifiable(Ec ec) {
        Utilisateur utilisateur = contexte.utilisateur();
        if (utilisateur.getRole() == Role.ENSEIGNANT) {
            Set<String> siens = referentielNotes.miens().stream().map(ReferentielNotes.Cours::code).collect(Collectors.toSet());
            return siens.contains(ReferentielNotes.code(ec));
        }
        return contexte.peut(Droit.MAQUETTES_GERER);
    }

    private SyllabusDto presenter(Ec ec, Ue ue, Maquette maquette, Syllabus s, boolean modifiable) {
        int controle = ReferentielNotes.poidsControleContinu(ec, maquette);
        Syllabus contenu = s == null ? new Syllabus() : s;
        return new SyllabusDto(ec.getId(), ec.getCode(), ec.getIntitule(), structureService.formation(maquette.getFormationId()).getIntitule(), ue.getCode() + " " + ue.getIntitule(), ue.getSemestre(),
                ue.getCredits(), ec.getCoefficient(), ec.getHeuresCm(), ec.getHeuresTd(), ec.getHeuresTp(), ec.getHeuresTpe(), controle, 100 - controle,
                contenu.getObjectifs(), contenu.getPlan(), contenu.getEvaluation(), contenu.getBibliographie(), contenu.getModifieLe(), contexte.nomComplet(contenu.getModifieParId()), modifiable);
    }
}
