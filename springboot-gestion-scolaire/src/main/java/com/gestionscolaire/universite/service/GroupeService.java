package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.universite.model.Formation;
import com.gestionscolaire.universite.model.Groupe;
import com.gestionscolaire.universite.model.GroupeMembre;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.repository.AffectationCoursRepository;
import com.gestionscolaire.universite.repository.CahierTexteRepository;
import com.gestionscolaire.universite.repository.DevoirCoursRepository;
import com.gestionscolaire.universite.repository.SupportCoursRepository;
import com.gestionscolaire.universite.repository.GroupeMembreRepository;
import com.gestionscolaire.universite.repository.GroupeRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.SeanceGroupeRepository;
import com.gestionscolaire.universite.web.ScolariteDto.AffectationDto;
import com.gestionscolaire.universite.web.ScolariteDto.GroupeDetailDto;
import com.gestionscolaire.universite.web.ScolariteDto.GroupeDto;
import com.gestionscolaire.universite.web.ScolariteDto.GroupeModificationDto;
import com.gestionscolaire.universite.web.ScolariteDto.GroupeSaisieDto;
import com.gestionscolaire.universite.web.ScolariteDto.MembreDto;
import com.gestionscolaire.universite.web.ScolariteDto.RepartitionDto;
import com.gestionscolaire.universite.web.ScolariteDto.RepartitionResultatDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Groupes de CM, TD et TP et affectation des inscrits (EF-STR-06, EF-INS-07). */
@Service
@RequiredArgsConstructor
@Transactional
public class GroupeService {

    private final GroupeRepository groupeRepository;
    private final GroupeMembreRepository membreRepository;
    private final AffectationCoursRepository affectationRepository;
    private final SupportCoursRepository supportRepository;
    private final CahierTexteRepository cahierRepository;
    private final DevoirCoursRepository devoirRepository;
    private final SeanceGroupeRepository seanceGroupeRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final EleveRepository eleveRepository;
    private final AnneeUniversitaireService anneeService;
    private final StructureService structureService;
    private final SituationService situationService;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    @Transactional(readOnly = true)
    public List<GroupeDto> lister(UUID anneeId) {
        anneeService.annee(anneeId);
        List<Groupe> groupes = contexte.perimetre().parFormation(groupeRepository.findByAnneeIdOrderByFormationIdAscSemestreAscTypeAscCodeAsc(anneeId), Groupe::getFormationId);
        Map<UUID, Long> effectifs = effectifs(groupes);
        return groupes.stream().map(g -> toDto(g, effectifs.getOrDefault(g.getId(), 0L))).toList();
    }

    @Transactional(readOnly = true)
    public GroupeDetailDto detail(UUID id) {
        Groupe groupe = groupe(id);
        List<Groupe> semblables = groupeRepository
                .findByAnneeIdOrderByFormationIdAscSemestreAscTypeAscCodeAsc(groupe.getAnneeId()).stream()
                .filter(g -> memeEnseignement(g, groupe)).toList();
        List<GroupeMembre> tous = membres(semblables);
        List<InscriptionUniversitaire> inscrits = inscrits(groupe);
        Map<UUID, Eleve> eleves = eleveRepository.findAllById(
                        inscrits.stream().map(InscriptionUniversitaire::getEleveId).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(Eleve::getId, Function.identity()));
        Map<UUID, GroupeMembre> affectations = tous.stream()
                .collect(Collectors.toMap(GroupeMembre::getInscriptionId, Function.identity(), (a, b) -> a));
        List<MembreDto> membres = inscrits.stream()
                .filter(i -> affectations.containsKey(i.getId()) && affectations.get(i.getId()).getGroupeId().equals(id))
                .map(i -> membre(i, eleves, affectations.get(i.getId()).getDerogation())).filter(Objects::nonNull)
                .sorted(PAR_NOM).toList();
        List<MembreDto> sansGroupe = inscrits.stream().filter(i -> !affectations.containsKey(i.getId()))
                .map(i -> membre(i, eleves, null)).filter(Objects::nonNull).sorted(PAR_NOM).toList();
        return new GroupeDetailDto(toDto(groupe, membres.size()), membres, sansGroupe);
    }

    public GroupeDto creer(GroupeSaisieDto dto) {
        anneeService.nonCloturee(dto.anneeId());
        Formation formation = structureService.formationActive(dto.formationId());
        if (dto.semestre() > formation.getNombreSemestres()) {
            throw new RegleGestionException("« " + formation.getIntitule() + " » s'arrête au semestre "
                    + formation.getNombreSemestres() + ".");
        }
        Groupe groupe = Groupe.builder().anneeId(dto.anneeId()).formationId(dto.formationId()).semestre(dto.semestre())
                .type(dto.type()).code(dto.code().trim()).capacite(dto.capacite()).build();
        verifierCodeLibre(groupe, groupe.getCode());
        groupe = groupeRepository.save(groupe);
        contexte.tracer("CREATION_GROUPE", "Groupe", groupe.getId(), null, decrire(groupe));
        return toDto(groupe, 0);
    }

    public GroupeDto modifier(UUID id, GroupeModificationDto dto) {
        Groupe groupe = groupeModifiable(id);
        String avant = decrire(groupe);
        String code = dto.code().trim();
        if (!groupe.getCode().equalsIgnoreCase(code)) {
            verifierCodeLibre(groupe, code);
        }
        int effectif = membres(List.of(groupe)).size();
        if (dto.capacite() < effectif && dto.capacite() < groupe.getCapacite()) {
            throw new RegleGestionException("Le groupe compte déjà " + effectif + " étudiants : l'effectif maximal ne peut pas être inférieur.");
        }
        groupe.setCode(code);
        groupe.setCapacite(dto.capacite());
        contexte.tracer("MODIFICATION_GROUPE", "Groupe", id, avant, decrire(groupe));
        return toDto(groupeRepository.save(groupe), effectif);
    }

    public void supprimer(UUID id) {
        Groupe groupe = groupeModifiable(id);
        if (membreRepository.existsByGroupeId(id)) {
            throw new RegleGestionException("Le groupe « " + groupe.getCode() + " » contient des étudiants : retirez-les d'abord.");
        }
        if (affectationRepository.existsByGroupeId(id) || seanceGroupeRepository.existsByGroupeId(id)) {
            throw new RegleGestionException("Le groupe « " + groupe.getCode() + " » a déjà des enseignants ou des séances : il ne peut pas être supprimé.");
        }
        if (supportRepository.existsByGroupeId(id) || cahierRepository.existsByGroupeId(id) || devoirRepository.existsByGroupeId(id)) {
            throw new RegleGestionException("Le groupe « " + groupe.getCode() + " » a des documents de cours ou des devoirs : il ne peut pas être supprimé.");
        }
        groupeRepository.delete(groupe);
        contexte.tracer("SUPPRESSION_GROUPE", "Groupe", id, decrire(groupe), null);
    }

    /** Affecte ou déplace un étudiant ; au-delà de l'effectif maximal, un motif de dérogation est exigé. */
    public GroupeDetailDto affecter(UUID id, AffectationDto dto) {
        Groupe groupe = groupeModifiable(id);
        List<Groupe> semblables = groupeRepository.verrouillerEnseignement(groupe.getAnneeId(), groupe.getFormationId(),
                groupe.getSemestre(), groupe.getType());
        InscriptionUniversitaire inscription = inscrits(groupe).stream().filter(i -> i.getId().equals(dto.inscriptionId()))
                .findFirst().orElseThrow(() -> new RegleGestionException(
                        "Seul un étudiant dont l'inscription est validée dans cette formation et ce niveau peut être affecté."));
        List<GroupeMembre> membres = membres(semblables);
        List<GroupeMembre> actuels = membres.stream().filter(m -> m.getInscriptionId().equals(inscription.getId())).toList();
        if (actuels.stream().anyMatch(m -> m.getGroupeId().equals(id))) {
            return detail(id);
        }
        String derogation = dto.derogation() == null || dto.derogation().isBlank() ? null : dto.derogation().trim();
        boolean complet = membres.stream().filter(m -> m.getGroupeId().equals(id)).count() >= groupe.getCapacite();
        if (complet && derogation == null) {
            throw new RegleGestionException("Le groupe « " + groupe.getCode() + " » est complet (" + groupe.getCapacite()
                    + " places). Un motif de dérogation est exigé.");
        }
        membreRepository.deleteAll(actuels);
        membreRepository.flush();
        membreRepository.saveAndFlush(GroupeMembre.builder().groupeId(id).inscriptionId(inscription.getId())
                .derogation(complet ? derogation : null).build());
        contexte.tracer(complet ? "DEROGATION_GROUPE" : "AFFECTATION_GROUPE", "InscriptionUniversitaire", inscription.getId(),
                null, decrire(groupe) + (complet ? " ; dérogation : " + derogation : ""));
        return detail(id);
    }

    public GroupeDetailDto retirer(UUID id, UUID inscriptionId) {
        Groupe groupe = groupeModifiable(id);
        membreRepository.deleteAll(membreRepository.findByInscriptionId(inscriptionId).stream()
                .filter(m -> m.getGroupeId().equals(id)).toList());
        membreRepository.flush();
        contexte.tracer("RETRAIT_GROUPE", "InscriptionUniversitaire", inscriptionId, decrire(groupe), null);
        return detail(id);
    }

    /** Place chaque inscrit sans groupe, par ordre alphabétique, dans le groupe le moins rempli. */
    public RepartitionResultatDto repartir(RepartitionDto dto) {
        anneeService.nonCloturee(dto.anneeId());
        structureService.formation(dto.formationId());
        List<Groupe> groupes = groupeRepository.verrouillerEnseignement(dto.anneeId(), dto.formationId(), dto.semestre(), dto.type());
        if (groupes.isEmpty()) {
            throw new RegleGestionException("Créez d'abord les groupes de " + dto.type() + " du semestre " + dto.semestre() + ".");
        }
        List<GroupeMembre> membres = membres(groupes);
        Set<UUID> places = membres.stream().map(GroupeMembre::getInscriptionId).collect(Collectors.toSet());
        Map<UUID, Integer> effectifs = new HashMap<>();
        groupes.forEach(g -> effectifs.put(g.getId(), 0));
        membres.forEach(m -> effectifs.merge(m.getGroupeId(), 1, Integer::sum));
        List<InscriptionUniversitaire> aPlacer = inscrits(groupes.get(0)).stream().filter(i -> !places.contains(i.getId())).toList();
        Map<UUID, Eleve> eleves = eleveRepository.findAllById(aPlacer.stream().map(InscriptionUniversitaire::getEleveId).toList())
                .stream().collect(Collectors.toMap(Eleve::getId, Function.identity()));
        int affectes = 0;
        int sansPlace = 0;
        for (MembreDto etudiant : aPlacer.stream().map(i -> membre(i, eleves, null)).filter(Objects::nonNull).sorted(PAR_NOM).toList()) {
            Groupe choisi = groupes.stream().filter(g -> effectifs.get(g.getId()) < g.getCapacite())
                    .min(Comparator.comparingDouble(g -> (double) effectifs.get(g.getId()) / g.getCapacite())).orElse(null);
            if (choisi == null) {
                sansPlace++;
                continue;
            }
            membreRepository.save(GroupeMembre.builder().groupeId(choisi.getId()).inscriptionId(etudiant.inscriptionId()).build());
            effectifs.merge(choisi.getId(), 1, Integer::sum);
            affectes++;
        }
        contexte.tracer("REPARTITION_GROUPES", "Formation", dto.formationId(), null, dto.type() + " semestre " + dto.semestre()
                + " : " + affectes + " affectés, " + sansPlace + " sans place");
        return new RepartitionResultatDto(affectes, sansPlace);
    }

    /** Groupes d'une inscription, affichés sur sa fiche. */
    List<GroupeDto> groupesDe(UUID inscriptionId) {
        List<Groupe> groupes = groupeRepository.findAllById(membreRepository.findByInscriptionId(inscriptionId).stream()
                .map(GroupeMembre::getGroupeId).toList());
        Map<UUID, Long> effectifs = effectifs(groupes);
        return groupes.stream().sorted(Comparator.comparingInt(Groupe::getSemestre).thenComparing(Groupe::getType))
                .map(g -> toDto(g, effectifs.getOrDefault(g.getId(), 0L))).toList();
    }

    /** Une inscription annulée ou un départ libère ses places. */
    void libererPlaces(UUID inscriptionId) {
        membreRepository.deleteAll(membreRepository.findByInscriptionId(inscriptionId));
    }

    private static final Comparator<MembreDto> PAR_NOM = Comparator.comparing(MembreDto::nom, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(MembreDto::prenom, String.CASE_INSENSITIVE_ORDER).thenComparing(MembreDto::matricule);

    private Groupe groupe(UUID id) {
        Groupe groupe = groupeRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Groupe", id));
        securityService.verifierMemeEtablissement(groupe.getEtablissementId());
        return groupe;
    }

    private Groupe groupeModifiable(UUID id) {
        Groupe groupe = groupe(id);
        anneeService.nonCloturee(groupe.getAnneeId());
        return groupe;
    }

    private void verifierCodeLibre(Groupe g, String code) {
        if (groupeRepository.existsByAnneeIdAndFormationIdAndSemestreAndTypeAndCodeIgnoreCase(
                g.getAnneeId(), g.getFormationId(), g.getSemestre(), g.getType(), code)) {
            throw new RegleGestionException("Le groupe de " + g.getType() + " « " + code + " » existe déjà pour ce semestre.");
        }
    }

    private static boolean memeEnseignement(Groupe a, Groupe b) {
        return a.getFormationId().equals(b.getFormationId()) && a.getSemestre() == b.getSemestre() && a.getType() == b.getType();
    }

    private List<InscriptionUniversitaire> inscrits(Groupe g) {
        List<InscriptionUniversitaire> validees = inscriptionRepository.findByAnneeIdAndFormationIdAndNiveauAndStatut(
                g.getAnneeId(), g.getFormationId(), (g.getSemestre() + 1) / 2, StatutInscription.VALIDEE);
        // Une année close se relit telle qu'elle était, départs compris.
        if (!anneeService.estOuverte(g.getAnneeId())) {
            return validees;
        }
        Map<UUID, Eleve> presents = situationService.presents(eleveRepository.findAllById(
                validees.stream().map(InscriptionUniversitaire::getEleveId).distinct().toList()));
        return validees.stream().filter(i -> presents.containsKey(i.getEleveId())).toList();
    }

    private List<GroupeMembre> membres(List<Groupe> groupes) {
        return groupes.isEmpty() ? List.of() : membreRepository.findByGroupeIdIn(groupes.stream().map(Groupe::getId).toList());
    }

    private Map<UUID, Long> effectifs(List<Groupe> groupes) {
        return membres(groupes).stream().collect(Collectors.groupingBy(GroupeMembre::getGroupeId, Collectors.counting()));
    }

    private static MembreDto membre(InscriptionUniversitaire i, Map<UUID, Eleve> eleves, String derogation) {
        Eleve e = eleves.get(i.getEleveId());
        return e == null ? null : new MembreDto(i.getId(), e.getMatricule(), e.getNom(), e.getPrenom(), derogation);
    }

    private static String decrire(Groupe g) {
        return Stream.of(g.getType(), g.getCode(), "semestre", g.getSemestre(), "(" + g.getCapacite() + " places)")
                .map(String::valueOf).collect(Collectors.joining(" "));
    }

    private static GroupeDto toDto(Groupe g, long effectif) {
        return new GroupeDto(g.getId(), g.getAnneeId(), g.getFormationId(), g.getSemestre(), g.getType(), g.getCode(),
                g.getCapacite(), (int) effectif);
    }
}
