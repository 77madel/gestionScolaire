package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.Ec;
import com.gestionscolaire.universite.model.Formation;
import com.gestionscolaire.universite.model.Maquette;
import com.gestionscolaire.universite.model.NatureUe;
import com.gestionscolaire.universite.model.ReglesEvaluation;
import com.gestionscolaire.universite.model.StatutMaquette;
import com.gestionscolaire.universite.model.Syllabus;
import com.gestionscolaire.universite.model.Ue;
import com.gestionscolaire.universite.repository.EcRepository;
import com.gestionscolaire.universite.repository.FormationRepository;
import com.gestionscolaire.universite.repository.MaquetteRepository;
import com.gestionscolaire.universite.repository.SyllabusRepository;
import com.gestionscolaire.universite.repository.UeRepository;
import com.gestionscolaire.universite.web.EvaluationDtos.DecisionReglesDto;
import com.gestionscolaire.universite.web.UniversiteDto.EcDto;
import com.gestionscolaire.universite.web.UniversiteDto.MaquetteDto;
import com.gestionscolaire.universite.web.UniversiteDto.MaquetteResumeDto;
import com.gestionscolaire.universite.web.UniversiteDto.ReglesDto;
import com.gestionscolaire.universite.web.UniversiteDto.SemestreDto;
import com.gestionscolaire.universite.web.UniversiteDto.UeDetailDto;
import com.gestionscolaire.universite.web.UniversiteDto.UeDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Maquettes LMD (EF-MAQ-01 à 04, 06 à 08, 10). Parcours : brouillon -> soumise -> validée, avec
 * retour possible en brouillon tant qu'elle n'est pas validée. Une maquette validée ne change plus.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class MaquetteService {

    private final MaquetteRepository maquetteRepository;
    private final UeRepository ueRepository;
    private final EcRepository ecRepository;
    private final SyllabusRepository syllabusRepository;
    private final FormationRepository formationRepository;
    private final StructureService structureService;
    private final ReglesNotes reglesNotes;
    private final EffetsJury effetsJury;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    @Transactional(readOnly = true)
    public List<MaquetteResumeDto> lister() {
        Map<UUID, Formation> formations = formationRepository.findByEtablissementIdOrderByCode(TenantContext.get())
                .stream().collect(Collectors.toMap(Formation::getId, Function.identity()));
        return contexte.perimetre().parFormation(maquetteRepository.findByEtablissementIdOrderByVersionDesc(TenantContext.get()), Maquette::getFormationId).stream()
                .map(m -> resume(m, formations.get(m.getFormationId()))).toList();
    }

    @Transactional(readOnly = true)
    public MaquetteDto detail(UUID id) {
        return toDto(maquette(id));
    }

    public MaquetteDto creer(UUID formationId, String promotion) {
        Formation formation = formationModifiable(formationId);
        Maquette maquette = maquetteRepository.save(Maquette.builder()
                .formationId(formationId).version(versionSuivante(formationId)).promotion(promotion.trim())
                .statut(StatutMaquette.BROUILLON)
                // Celles de l'université, à adapter pour cette formation tant que la maquette est en brouillon.
                .regles(reglesNotes.reglage().getRegles().toBuilder().build()).build());
        tracer("CREATION_MAQUETTE", maquette, formation);
        return toDto(maquette);
    }

    /** Copie indépendante d'une maquette, pour une nouvelle promotion (EF-MAQ-10). */
    public MaquetteDto dupliquer(UUID id, String promotion) {
        Maquette source = maquette(id);
        Formation formation = formationModifiable(source.getFormationId());
        Maquette copie = maquetteRepository.save(Maquette.builder()
                .formationId(source.getFormationId()).version(versionSuivante(source.getFormationId()))
                .promotion(promotion.trim()).statut(StatutMaquette.BROUILLON)
                .regles(source.getRegles().toBuilder().build()).build());
        Map<UUID, UUID> copieParUe = new HashMap<>();
        for (Ue ue : ueRepository.findByMaquetteIdOrderBySemestreAscCodeAsc(id)) {
            Ue nouvelle = ueRepository.save(Ue.builder().maquetteId(copie.getId()).semestre(ue.getSemestre())
                    .code(ue.getCode()).intitule(ue.getIntitule()).nature(ue.getNature()).credits(ue.getCredits())
                    .groupeOption(ue.getGroupeOption()).build());
            copieParUe.put(ue.getId(), nouvelle.getId());
            // Un prérequis est d'un semestre précédent : sa copie est déjà faite.
            nouvelle.getPrerequis().addAll(ue.getPrerequis().stream().map(copieParUe::get).toList());
        }
        for (Ec ec : ecRepository.findByMaquetteIdOrderByCodeAsc(id)) {
            Ec nouvel = ecRepository.save(Ec.builder().maquetteId(copie.getId()).ueId(copieParUe.get(ec.getUeId()))
                    .code(ec.getCode()).intitule(ec.getIntitule()).coefficient(ec.getCoefficient())
                    .heuresCm(ec.getHeuresCm()).heuresTd(ec.getHeuresTd()).heuresTp(ec.getHeuresTp())
                    .heuresTpe(ec.getHeuresTpe()).poidsControleContinu(ec.getPoidsControleContinu()).build());
            syllabusRepository.findById(ec.getId()).ifPresent(s -> syllabusRepository.save(s.toBuilder().ecId(nouvel.getId()).build()));
        }
        tracer("DUPLICATION_MAQUETTE", copie, formation);
        return toDto(copie);
    }

    public MaquetteDto modifierRegles(UUID id, ReglesDto regles) {
        Maquette maquette = brouillon(id);
        String avant = ReglesNotes.decrire(maquette.getRegles());
        maquette.setPromotion(regles.promotion().trim());
        maquette.setRegles(ReglesNotes.verifiees(regles.evaluation()));
        contexte.tracer("MODIFICATION_REGLES_MAQUETTE", "Maquette", id, avant, ReglesNotes.decrire(maquette.getRegles()));
        return toDto(maquetteRepository.save(maquette));
    }

    /**
     * Change les règles de calcul d'une maquette validée, sur décision motivée de la direction (RG-EVA-12). Les crédits
     * par semestre ne changent pas : ses UE ont été contrôlées avec eux.
     */
    public MaquetteDto deciderRegles(UUID id, DecisionReglesDto dto) {
        Maquette maquette = verrouiller(id);
        if (maquette.getStatut() != StatutMaquette.VALIDEE && maquette.getStatut() != StatutMaquette.ARCHIVEE) {
            throw new RegleGestionException("Cette maquette n'est pas encore validée : ses règles se modifient directement.");
        }
        effetsJury.exigerReglesLibres(maquette.getFormationId());
        ReglesEvaluation regles = ReglesNotes.verifiees(dto.regles());
        if (regles.getCreditsParSemestre() != maquette.getRegles().getCreditsParSemestre()) {
            throw new RegleGestionException("Les crédits par semestre d'une maquette validée ne changent plus : dupliquez-la pour une nouvelle promotion.");
        }
        String avant = ReglesNotes.decrire(maquette.getRegles());
        maquette.setRegles(regles);
        contexte.tracer("DECISION_REGLES_EVALUATION", "Maquette", id, avant, ReglesNotes.decrire(regles) + " ; " + dto.motif().trim());
        return toDto(maquetteRepository.save(maquette));
    }

    public void supprimer(UUID id) {
        Maquette maquette = brouillon(id);
        Formation formation = structureService.formation(maquette.getFormationId());
        ecRepository.deleteAll(ecRepository.findByMaquetteIdOrderByCodeAsc(id));
        ecRepository.flush();
        ueRepository.deleteAll(ueRepository.findByMaquetteIdOrderBySemestreAscCodeAsc(id));
        ueRepository.flush();
        maquetteRepository.delete(maquette);
        tracer("SUPPRESSION_MAQUETTE", maquette, formation);
    }

    // --- Circuit de validation (EF-MAQ-08) ---

    public MaquetteDto soumettre(UUID id) {
        Maquette maquette = brouillon(id);
        Formation formation = formationModifiable(maquette.getFormationId());
        verifierConforme(maquette, formation);
        maquette.setStatut(StatutMaquette.SOUMISE);
        maquette.setSoumiseParId(idUtilisateur());
        maquette.setSoumiseLe(LocalDateTime.now());
        maquette.setMotifRetour(null);
        tracer("SOUMISSION_MAQUETTE", maquette, formation);
        return toDto(maquetteRepository.save(maquette));
    }

    public MaquetteDto valider(UUID id) {
        Maquette maquette = verrouiller(id);
        exigerStatut(maquette, StatutMaquette.SOUMISE, "Seule une maquette soumise peut être validée.");
        Formation formation = structureService.formation(maquette.getFormationId());
        verifierConforme(maquette, formation);
        UUID valideur = idUtilisateur();
        if (valideur == null || valideur.equals(maquette.getSoumiseParId())) {
            throw new RegleGestionException("La personne qui soumet une maquette ne peut pas la valider elle-même : "
                    + "un autre compte doit le faire.");
        }
        maquette.setStatut(StatutMaquette.VALIDEE);
        maquette.setValideeParId(valideur);
        maquette.setValideeLe(LocalDateTime.now());
        tracer("VALIDATION_MAQUETTE", maquette, formation);
        return toDto(maquetteRepository.save(maquette));
    }

    public MaquetteDto retourner(UUID id, String motif) {
        Maquette maquette = verrouiller(id);
        exigerStatut(maquette, StatutMaquette.SOUMISE, "Seule une maquette soumise peut être renvoyée en brouillon.");
        maquette.setStatut(StatutMaquette.BROUILLON);
        maquette.setMotifRetour(motif.trim());
        contexte.tracer("RETOUR_MAQUETTE", "Maquette", id, null, motif.trim());
        return toDto(maquetteRepository.save(maquette));
    }

    /** Une maquette validée ne sert plus aux nouvelles promotions, mais reste consultable. */
    public MaquetteDto archiver(UUID id) {
        Maquette maquette = verrouiller(id);
        exigerStatut(maquette, StatutMaquette.VALIDEE, "Seule une maquette validée peut être archivée.");
        maquette.setStatut(StatutMaquette.ARCHIVEE);
        tracer("ARCHIVAGE_MAQUETTE", maquette, structureService.formation(maquette.getFormationId()));
        return toDto(maquetteRepository.save(maquette));
    }

    // --- UE et EC : chaque modification renvoie la maquette recalculée ---

    public MaquetteDto ajouterUe(UUID maquetteId, UeDto dto) {
        Maquette maquette = brouillon(maquetteId);
        Ue ue = new Ue();
        ue.setMaquetteId(maquetteId);
        appliquer(ue, dto, maquette);
        ue = ueRepository.save(ue);
        contexte.tracer("CREATION_UE", "Ue", ue.getId(), null, decrire(ue, codes(maquette)));
        return toDto(maquette);
    }

    public MaquetteDto modifierUe(UUID ueId, UeDto dto) {
        Ue ue = ue(ueId);
        Maquette maquette = brouillon(ue.getMaquetteId());
        String avant = decrire(ue, codes(maquette));
        appliquer(ue, dto, maquette);
        ueRepository.save(ue);
        contexte.tracer("MODIFICATION_UE", "Ue", ueId, avant, decrire(ue, codes(maquette)));
        return toDto(maquette);
    }

    public MaquetteDto supprimerUe(UUID ueId) {
        Ue ue = ue(ueId);
        Maquette maquette = brouillon(ue.getMaquetteId());
        List<Ue> suites = ueRepository.findByMaquetteIdOrderBySemestreAscCodeAsc(maquette.getId()).stream().filter(u -> u.getPrerequis().contains(ueId)).toList();
        if (!suites.isEmpty()) {
            throw new RegleGestionException("Cette UE est un prérequis de " + suites.stream().map(Ue::getCode).collect(Collectors.joining(", ")) + " : retirez-le d'abord.");
        }
        String decrite = decrire(ue, codes(maquette));
        ecRepository.deleteAll(ecRepository.findByUeId(ueId));
        ecRepository.flush();
        ueRepository.delete(ue);
        contexte.tracer("SUPPRESSION_UE", "Ue", ueId, decrite, null);
        return toDto(maquette);
    }

    public MaquetteDto ajouterEc(UUID ueId, EcDto dto) {
        Ue ue = ue(ueId);
        Maquette maquette = brouillon(ue.getMaquetteId());
        Ec ec = new Ec();
        ec.setMaquetteId(maquette.getId());
        ec.setUeId(ueId);
        appliquer(ec, dto, maquette);
        ec = ecRepository.save(ec);
        contexte.tracer("CREATION_EC", "Ec", ec.getId(), null, decrire(ec));
        return toDto(maquette);
    }

    public MaquetteDto modifierEc(UUID ecId, EcDto dto) {
        Ec ec = ec(ecId);
        Maquette maquette = brouillon(ec.getMaquetteId());
        String avant = decrire(ec);
        appliquer(ec, dto, maquette);
        ecRepository.save(ec);
        contexte.tracer("MODIFICATION_EC", "Ec", ecId, avant, decrire(ec));
        return toDto(maquette);
    }

    public MaquetteDto supprimerEc(UUID ecId) {
        Ec ec = ec(ecId);
        Maquette maquette = brouillon(ec.getMaquetteId());
        ecRepository.delete(ec);
        contexte.tracer("SUPPRESSION_EC", "Ec", ecId, decrire(ec), null);
        return toDto(maquette);
    }

    // --- Accès et règles ---

    private Maquette maquette(UUID id) {
        return controlerAcces(maquetteRepository.findById(id), id);
    }

    private Maquette verrouiller(UUID id) {
        return controlerAcces(maquetteRepository.verrouiller(id), id);
    }

    private Maquette controlerAcces(Optional<Maquette> trouvee, UUID id) {
        Maquette maquette = trouvee.orElseThrow(() -> new ResourceNotFoundException("Maquette", id));
        securityService.verifierMemeEtablissement(maquette.getEtablissementId());
        return maquette;
    }

    private Maquette brouillon(UUID id) {
        Maquette maquette = verrouiller(id);
        exigerStatut(maquette, StatutMaquette.BROUILLON, maquette.getStatut() == StatutMaquette.SOUMISE
                ? "Cette maquette attend la validation de la direction : elle n'est plus modifiable."
                : "Cette maquette est verrouillée : dupliquez-la pour créer une nouvelle version.");
        return maquette;
    }

    private static void exigerStatut(Maquette maquette, StatutMaquette attendu, String message) {
        if (maquette.getStatut() != attendu) {
            throw new RegleGestionException(message);
        }
    }

    private Formation formationModifiable(UUID formationId) {
        Formation formation = structureService.formation(formationId);
        if (formation.isArchivee()) {
            throw new RegleGestionException("La formation « " + formation.getIntitule() + " » est archivée.");
        }
        return formation;
    }

    private void verifierConforme(Maquette maquette, Formation formation) {
        List<String> anomalies = ControleMaquette.anomalies(formation.getNombreSemestres(),
                maquette.getRegles().getCreditsParSemestre(),
                ueRepository.findByMaquetteIdOrderBySemestreAscCodeAsc(maquette.getId()),
                ecRepository.findByMaquetteIdOrderByCodeAsc(maquette.getId()));
        if (!anomalies.isEmpty()) {
            throw new RegleGestionException("Maquette non conforme. " + String.join(" ", anomalies));
        }
    }

    private Ue ue(UUID id) {
        Ue ue = ueRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("UE", id));
        securityService.verifierMemeEtablissement(ue.getEtablissementId());
        return ue;
    }

    private Ec ec(UUID id) {
        Ec ec = ecRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("EC", id));
        securityService.verifierMemeEtablissement(ec.getEtablissementId());
        return ec;
    }

    private void appliquer(Ue ue, UeDto dto, Maquette maquette) {
        int nombreSemestres = structureService.formation(maquette.getFormationId()).getNombreSemestres();
        if (dto.semestre() > nombreSemestres) {
            throw new RegleGestionException("Cette formation compte " + nombreSemestres + " semestres.");
        }
        boolean optionnelle = dto.nature() == NatureUe.OPTIONNELLE;
        if (optionnelle && (dto.groupeOption() == null || dto.groupeOption().isBlank())) {
            throw new RegleGestionException("Indiquez le groupe d'options de cette UE : l'étudiant y choisira une seule UE.");
        }
        String code = dto.code().trim();
        verifierCodeLibre(ueRepository.idsUtilisantLeCode(maquette.getEtablissementId(), maquette.getFormationId(),
                maquette.getId(), code), ue.getId(), "UE", code);
        ue.setPrerequis(prerequis(ue, dto, maquette));
        ue.setSemestre(dto.semestre());
        ue.setCode(code);
        ue.setIntitule(dto.intitule().trim());
        ue.setNature(dto.nature());
        ue.setCredits(dto.credits());
        ue.setGroupeOption(optionnelle ? dto.groupeOption().trim() : null);
    }

    /** Ils se suivent dans l'ordre des semestres, ce qui empêche aussi une UE de dépendre d'elle-même. */
    private Set<UUID> prerequis(Ue ue, UeDto dto, Maquette maquette) {
        Map<UUID, Ue> ues = ueRepository.findByMaquetteIdOrderBySemestreAscCodeAsc(maquette.getId()).stream().collect(Collectors.toMap(Ue::getId, Function.identity()));
        Set<UUID> demandes = new HashSet<>(dto.prerequis() == null ? List.of() : dto.prerequis());
        for (UUID id : demandes) {
            Ue requise = ues.get(id);
            if (requise == null) {
                throw new RegleGestionException("Un prérequis n'est plus dans cette maquette : rechargez la page.");
            }
            if (requise.getSemestre() >= dto.semestre()) {
                throw new RegleGestionException("« " + requise.getCode() + " » est au semestre " + requise.getSemestre() + " : un prérequis se place dans un semestre précédent.");
            }
        }
        ues.values().stream().filter(u -> ue.getId() != null && u.getPrerequis().contains(ue.getId()) && u.getSemestre() <= dto.semestre()).findFirst().ifPresent(u -> {
            throw new RegleGestionException("Cette UE est un prérequis de « " + u.getCode() + " », au semestre " + u.getSemestre() + " : elle doit rester dans un semestre précédent.");
        });
        return demandes;
    }

    private Map<UUID, String> codes(Maquette maquette) {
        return ueRepository.findByMaquetteIdOrderBySemestreAscCodeAsc(maquette.getId()).stream().collect(Collectors.toMap(Ue::getId, Ue::getCode));
    }

    private void appliquer(Ec ec, EcDto dto, Maquette maquette) {
        String code = dto.code().trim();
        verifierCodeLibre(ecRepository.idsUtilisantLeCode(maquette.getEtablissementId(), maquette.getFormationId(),
                maquette.getId(), code), ec.getId(), "EC", code);
        ec.setCode(code);
        ec.setIntitule(dto.intitule().trim());
        ec.setCoefficient(dto.coefficient());
        ec.setHeuresCm(dto.heuresCm());
        ec.setHeuresTd(dto.heuresTd());
        ec.setHeuresTp(dto.heuresTp());
        ec.setHeuresTpe(dto.heuresTpe());
        ec.setPoidsControleContinu(dto.poidsControleContinu());
    }

    private static void verifierCodeLibre(List<UUID> utilisations, UUID soiMeme, String nature, String code) {
        if (utilisations.stream().anyMatch(id -> !id.equals(soiMeme))) {
            throw new RegleGestionException("Le code « " + code + " » est déjà utilisé par une autre " + nature
                    + " de cette maquette ou d'une autre formation.");
        }
    }

    private int versionSuivante(UUID formationId) {
        return maquetteRepository.findByFormationIdOrderByVersionDesc(formationId).stream()
                .findFirst().map(m -> m.getVersion() + 1).orElse(1);
    }

    private UUID idUtilisateur() {
        Utilisateur utilisateur = contexte.utilisateur();
        return utilisateur == null ? null : utilisateur.getId();
    }

    private void tracer(String action, Maquette m, Formation f) {
        contexte.tracer(action, "Maquette", m.getId(), null,
                f.getCode() + " v" + m.getVersion() + " (" + m.getPromotion() + ")");
    }

    private static String decrire(Ue ue, Map<UUID, String> codes) {
        return ue.getCode() + " " + ue.getIntitule() + ", S" + ue.getSemestre() + ", " + ue.getCredits() + " crédits"
                + (ue.getPrerequis().isEmpty() ? "" : ", prérequis " + ue.getPrerequis().stream().map(codes::get).sorted().collect(Collectors.joining(" ")));
    }

    private static String decrire(Ec ec) {
        return ec.getCode() + " " + ec.getIntitule() + ", coefficient " + ec.getCoefficient()
                + (ec.getPoidsControleContinu() == null ? "" : ", contrôle continu " + ec.getPoidsControleContinu() + " %");
    }

    static MaquetteResumeDto resume(Maquette m, Formation f) {
        return new MaquetteResumeDto(m.getId(), f.getId(), f.getCode(), f.getIntitule(), m.getVersion(),
                m.getPromotion(), m.getStatut());
    }

    private MaquetteDto toDto(Maquette m) {
        var formation = structureService.detailFormation(m.getFormationId());
        List<Ue> ues = ueRepository.findByMaquetteIdOrderBySemestreAscCodeAsc(m.getId());
        List<Ec> ecs = ecRepository.findByMaquetteIdOrderByCodeAsc(m.getId());
        Map<UUID, List<Ec>> ecsParUe = ecs.stream().collect(Collectors.groupingBy(Ec::getUeId));
        Set<UUID> decrits = syllabusRepository.findAllById(ecs.stream().map(Ec::getId).toList()).stream().map(Syllabus::getEcId).collect(Collectors.toSet());
        int dernierSemestre = Math.max(formation.nombreSemestres(),
                ues.stream().mapToInt(Ue::getSemestre).max().orElse(0));
        List<SemestreDto> semestres = IntStream.rangeClosed(1, dernierSemestre).mapToObj(numero -> {
            List<Ue> duSemestre = ues.stream().filter(u -> u.getSemestre() == numero).toList();
            List<UeDetailDto> details = duSemestre.stream()
                    .map(u -> toDto(u, ecsParUe.getOrDefault(u.getId(), List.of()), decrits)).toList();
            return new SemestreDto(numero, ControleMaquette.credits(duSemestre),
                    ControleMaquette.totalEtudiant(duSemestre, u -> heures(ecsParUe.getOrDefault(u.getId(), List.of()))),
                    details);
        }).toList();
        return new MaquetteDto(m.getId(), formation, m.getVersion(), m.getStatut(),
                new ReglesDto(m.getPromotion(), ReglesNotes.toDto(m.getRegles())),
                semestres, semestres.stream().mapToInt(SemestreDto::credits).sum(),
                semestres.stream().mapToInt(SemestreDto::heuresTotal).sum(),
                ControleMaquette.anomalies(formation.nombreSemestres(), m.getRegles().getCreditsParSemestre(), ues, ecs),
                contexte.nomComplet(m.getSoumiseParId()), m.getSoumiseLe(),
                contexte.nomComplet(m.getValideeParId()), m.getValideeLe(), m.getMotifRetour());
    }

    private static UeDetailDto toDto(Ue ue, List<Ec> ecs, Set<UUID> decrits) {
        return new UeDetailDto(new UeDto(ue.getId(), ue.getSemestre(), ue.getCode(), ue.getIntitule(), ue.getNature(),
                ue.getCredits(), ue.getGroupeOption(), List.copyOf(ue.getPrerequis())),
                ecs.stream().map(e -> new EcDto(e.getId(), e.getCode(), e.getIntitule(), e.getCoefficient(),
                        e.getHeuresCm(), e.getHeuresTd(), e.getHeuresTp(), e.getHeuresTpe(), e.getPoidsControleContinu(),
                        decrits.contains(e.getId()))).toList(),
                heures(ecs));
    }

    private static int heures(List<Ec> ecs) {
        return ecs.stream().mapToInt(e -> e.getHeuresCm() + e.getHeuresTd() + e.getHeuresTp() + e.getHeuresTpe()).sum();
    }
}
