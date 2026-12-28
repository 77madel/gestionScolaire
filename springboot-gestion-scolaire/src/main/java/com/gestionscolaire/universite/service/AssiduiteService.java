package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.universite.model.Groupe;
import com.gestionscolaire.universite.model.GroupeMembre;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.NiveauAssiduite;
import com.gestionscolaire.universite.model.ReglagePresence;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.StatutPresence;
import com.gestionscolaire.universite.repository.GroupeMembreRepository;
import com.gestionscolaire.universite.repository.GroupeRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.ReglagePresenceRepository;
import com.gestionscolaire.universite.service.CalculAssiduite.Ligne;
import com.gestionscolaire.universite.web.PresenceDtos.AbsenceDto;
import com.gestionscolaire.universite.web.PresenceDtos.AssiduiteEcDto;
import com.gestionscolaire.universite.web.PresenceDtos.AssiduiteEtudiantDto;
import com.gestionscolaire.universite.web.PresenceDtos.AssiduiteSemestreDto;
import com.gestionscolaire.universite.web.PresenceDtos.MesAbsencesDto;
import com.gestionscolaire.universite.web.PresenceDtos.ReglagePresenceDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Taux d'assiduité par EC et par semestre, et règles de présence (EF-PRE-04, 06 et 07). */
@Service
@RequiredArgsConstructor
@Transactional
public class AssiduiteService {

    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final GroupeRepository groupeRepository;
    private final GroupeMembreRepository membreRepository;
    private final EleveRepository eleveRepository;
    private final ReglagePresenceRepository reglageRepository;
    private final AnneeUniversitaireService anneeService;
    private final StructureService structureService;
    private final JustificatifService justificatifService;
    private final CalculAssiduite calcul;
    private final ContexteUniversite contexte;

    @Transactional(readOnly = true)
    public ReglagePresenceDto reglage() {
        return CalculAssiduite.toDto(calcul.reglage());
    }

    public ReglagePresenceDto regler(ReglagePresenceDto dto) {
        if ((dto.seuilAlerte() == null) != (dto.seuilExclusion() == null)) {
            throw new RegleGestionException("Indiquez les deux seuils, ou aucun si le règlement ne prévoit pas d'exclusion.");
        }
        if (dto.seuilAlerte() != null && dto.seuilAlerte() >= dto.seuilExclusion()) {
            throw new RegleGestionException("L'alerte doit venir avant l'exclusion : son seuil est plus petit.");
        }
        ReglagePresence reglage = calcul.reglage();
        String avant = decrire(reglage);
        reglage.setDelaiHeures(dto.delaiHeures());
        reglage.setSeuilAlerte(dto.seuilAlerte());
        reglage.setSeuilExclusion(dto.seuilExclusion());
        reglageRepository.save(reglage);
        contexte.tracer("REGLAGE_PRESENCE", "Etablissement", reglage.getEtablissementId(), avant, decrire(reglage));
        return CalculAssiduite.toDto(reglage);
    }

    /** Étudiants d'une formation pour un semestre, les plus proches de l'exclusion d'abord. */
    @Transactional(readOnly = true)
    public AssiduiteSemestreDto semestre(UUID anneeId, UUID formationId, int semestre) {
        anneeService.annee(anneeId);
        structureService.formation(formationId);
        List<InscriptionUniversitaire> inscriptions = inscriptions(anneeId, formationId, semestre);
        Map<UUID, Eleve> eleves = eleveRepository.findAllById(inscriptions.stream().map(InscriptionUniversitaire::getEleveId).distinct().toList()).stream()
                .collect(Collectors.toMap(Eleve::getId, Function.identity()));
        Map<UUID, List<Ligne>> lignes = calcul.lignes(inscriptions);
        Map<UUID, List<AssiduiteEcDto>> parEc = calcul.parEc(lignes);
        List<AssiduiteEtudiantDto> etudiants = inscriptions.stream().filter(i -> eleves.containsKey(i.getEleveId())).map(i -> {
            List<AssiduiteEcDto> cours = parEc.getOrDefault(i.getId(), List.of()).stream().filter(c -> c.semestre() == semestre).toList();
            Set<UUID> ecs = cours.stream().map(AssiduiteEcDto::ecId).collect(Collectors.toSet());
            Eleve e = eleves.get(i.getEleveId());
            return new AssiduiteEtudiantDto(i.getId(), e.getMatricule(), e.getNom(), e.getPrenom(),
                    CalculAssiduite.heures(lignes.getOrDefault(i.getId(), List.of()).stream().filter(l -> ecs.contains(l.seance().getEcId())).toList()),
                    cours.stream().map(AssiduiteEcDto::niveau).max(Comparator.naturalOrder()).orElse(NiveauAssiduite.NORMAL), cours);
        }).sorted(Comparator.comparing(AssiduiteEtudiantDto::niveau).reversed().thenComparing(AssiduiteEtudiantDto::nom, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(AssiduiteEtudiantDto::prenom, String.CASE_INSENSITIVE_ORDER)).toList();
        return new AssiduiteSemestreDto(reglage(), etudiants);
    }

    /** Inscrits dans l'année d'études de ce semestre, et ceux d'une autre année qui y suivent un groupe. */
    List<InscriptionUniversitaire> inscriptions(UUID anneeId, UUID formationId, int semestre) {
        List<UUID> groupes = groupeRepository.findByAnneeIdOrderByFormationIdAscSemestreAscTypeAscCodeAsc(anneeId).stream()
                .filter(g -> g.getFormationId().equals(formationId) && g.getSemestre() == semestre).map(Groupe::getId).toList();
        Map<UUID, InscriptionUniversitaire> inscriptions = inscriptionRepository.findAllById(membreRepository.findByGroupeIdIn(groupes).stream()
                        .map(GroupeMembre::getInscriptionId).distinct().toList()).stream().filter(i -> i.getStatut() == StatutInscription.VALIDEE)
                .collect(Collectors.toMap(InscriptionUniversitaire::getId, Function.identity()));
        inscriptionRepository.findByAnneeIdAndFormationIdAndNiveauAndStatut(anneeId, formationId, (semestre + 1) / 2, StatutInscription.VALIDEE)
                .forEach(i -> inscriptions.putIfAbsent(i.getId(), i));
        return List.copyOf(inscriptions.values());
    }

    /** Absences de l'étudiant connecté, pour sa dernière année d'inscription. */
    @Transactional(readOnly = true)
    public MesAbsencesDto miennes() {
        MesAbsencesDto a = absences(justificatifService.etudiantConnecte());
        return new MesAbsencesDto(a.reglage(), a.cours(), a.absences(), justificatifService.miens());
    }

    /** Sans ses justificatifs. */
    MesAbsencesDto absences(Eleve eleve) {
        List<InscriptionUniversitaire> validees = inscriptionRepository.findByEleveId(eleve.getId()).stream()
                .filter(i -> i.getStatut() == StatutInscription.VALIDEE).toList();
        UUID derniere = validees.stream().max(Comparator.comparing(i -> anneeService.annee(i.getAnneeId()).getDateDebut()))
                .map(InscriptionUniversitaire::getAnneeId).orElse(null);
        Map<UUID, List<Ligne>> lignes = calcul.lignes(validees.stream().filter(i -> i.getAnneeId().equals(derniere)).toList());
        List<AssiduiteEcDto> cours = calcul.parEc(lignes).values().stream().flatMap(List::stream).toList();
        Map<UUID, String> ecs = cours.stream().collect(Collectors.toMap(AssiduiteEcDto::ecId, AssiduiteEcDto::intitule, (a, b) -> a));
        List<AbsenceDto> absences = lignes.values().stream().flatMap(List::stream)
                .filter(l -> l.absent() || l.presence().getStatut() == StatutPresence.RETARD)
                .sorted(Comparator.comparing((Ligne l) -> l.seance().getDebut()).reversed())
                .map(l -> new AbsenceDto(l.seance().getId(), ecs.get(l.seance().getEcId()), l.seance().getDebut(), l.seance().getFin(),
                        l.presence().getStatut(), l.presence().getMinutesRetard(), l.justifiee())).toList();
        return new MesAbsencesDto(reglage(), cours, absences, List.of());
    }

    private static String decrire(ReglagePresence r) {
        return "délai " + r.getDelaiHeures() + " h, " + (r.getSeuilExclusion() == null ? "aucun seuil"
                : "alerte à " + r.getSeuilAlerte() + " %, exclusion à " + r.getSeuilExclusion() + " %");
    }
}
