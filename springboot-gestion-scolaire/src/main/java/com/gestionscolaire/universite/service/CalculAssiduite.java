package com.gestionscolaire.universite.service;

import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.Ec;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.Justificatif;
import com.gestionscolaire.universite.model.NiveauAssiduite;
import com.gestionscolaire.universite.model.Presence;
import com.gestionscolaire.universite.model.ReglagePresence;
import com.gestionscolaire.universite.model.Seance;
import com.gestionscolaire.universite.model.StatutJustificatif;
import com.gestionscolaire.universite.model.StatutPresence;
import com.gestionscolaire.universite.model.Ue;
import com.gestionscolaire.universite.repository.EcRepository;
import com.gestionscolaire.universite.repository.JustificatifRepository;
import com.gestionscolaire.universite.repository.PresenceRepository;
import com.gestionscolaire.universite.repository.ReglagePresenceRepository;
import com.gestionscolaire.universite.repository.SeanceRepository;
import com.gestionscolaire.universite.repository.UeRepository;
import com.gestionscolaire.universite.web.PresenceDtos.AssiduiteEcDto;
import com.gestionscolaire.universite.web.PresenceDtos.HeuresPresenceDto;
import com.gestionscolaire.universite.web.PresenceDtos.ReglagePresenceDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/** Heures suivies et manquées par étudiant et par EC, comparées aux seuils du règlement (EF-PRE-06, EF-PRE-07). */
@Component
@RequiredArgsConstructor
class CalculAssiduite {

    private final PresenceRepository presenceRepository;
    private final SeanceRepository seanceRepository;
    private final EcRepository ecRepository;
    private final UeRepository ueRepository;
    private final JustificatifRepository justificatifRepository;
    private final ReglagePresenceRepository reglageRepository;

    /** Une valeur de l'appel, avec sa séance. */
    record Ligne(Presence presence, Seance seance, boolean justifiee) {

        boolean absent() {
            return presence.getStatut() == StatutPresence.ABSENT;
        }
    }

    ReglagePresence reglage() {
        UUID etablissementId = TenantContext.get();
        return reglageRepository.findById(etablissementId).orElseGet(() -> ReglagePresence.builder().etablissementId(etablissementId).build());
    }

    static ReglagePresenceDto toDto(ReglagePresence r) {
        return new ReglagePresenceDto(r.getDelaiHeures(), r.getSeuilAlerte(), r.getSeuilExclusion());
    }

    /** Appels des étudiants, par inscription, de la séance la plus ancienne à la plus récente. */
    Map<UUID, List<Ligne>> lignes(Collection<InscriptionUniversitaire> inscriptions) {
        Map<UUID, UUID> eleves = inscriptions.stream().distinct().collect(Collectors.toMap(InscriptionUniversitaire::getId, InscriptionUniversitaire::getEleveId, (a, b) -> a));
        List<Presence> presences = presenceRepository.findByInscriptionIdIn(eleves.keySet());
        Map<UUID, Seance> seances = seanceRepository.findAllById(presences.stream().map(Presence::getSeanceId).distinct().toList()).stream()
                .collect(Collectors.toMap(Seance::getId, Function.identity()));
        Map<UUID, List<Justificatif>> acceptes = acceptes(eleves.values());
        return presences.stream().map(p -> {
            Seance seance = seances.get(p.getSeanceId());
            return new Ligne(p, seance, p.getStatut() == StatutPresence.ABSENT && justifiee(acceptes, eleves.get(p.getInscriptionId()), seance));
        }).sorted(Comparator.comparing(l -> l.seance().getDebut())).collect(Collectors.groupingBy(l -> l.presence().getInscriptionId()));
    }

    Map<UUID, List<Justificatif>> acceptes(Collection<UUID> eleveIds) {
        return justificatifRepository.findByEleveIdInAndStatut(eleveIds, StatutJustificatif.ACCEPTE).stream()
                .collect(Collectors.groupingBy(Justificatif::getEleveId));
    }

    static boolean justifiee(Map<UUID, List<Justificatif>> acceptes, UUID eleveId, Seance seance) {
        return acceptes.getOrDefault(eleveId, List.of()).stream().anyMatch(j -> j.couvre(seance.getDebut().toLocalDate()));
    }

    /** Un bilan par EC où l'étudiant a été appelé, dans l'ordre des semestres. */
    Map<UUID, List<AssiduiteEcDto>> parEc(Map<UUID, List<Ligne>> lignes) {
        Map<UUID, Ec> ecs = ecRepository.findAllById(lignes.values().stream().flatMap(List::stream).map(l -> l.seance().getEcId()).distinct().toList()).stream()
                .collect(Collectors.toMap(Ec::getId, Function.identity()));
        Map<UUID, Ue> ues = ueRepository.findAllById(ecs.values().stream().map(Ec::getUeId).distinct().toList()).stream()
                .collect(Collectors.toMap(Ue::getId, Function.identity()));
        ReglagePresence reglage = reglage();
        return lignes.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().stream()
                .collect(Collectors.groupingBy(l -> l.seance().getEcId())).entrySet().stream().map(parEc -> {
                    Ec ec = ecs.get(parEc.getKey());
                    HeuresPresenceDto heures = heures(parEc.getValue());
                    int prevues = ec.getHeuresCm() + ec.getHeuresTd() + ec.getHeuresTp();
                    return new AssiduiteEcDto(ec.getId(), ec.getCode(), ec.getIntitule(), ues.get(ec.getUeId()).getSemestre(), prevues, heures,
                            niveau(reglage, heures, prevues));
                }).sorted(Comparator.comparing(AssiduiteEcDto::semestre).thenComparing(AssiduiteEcDto::code)).toList()));
    }

    static HeuresPresenceDto heures(Collection<Ligne> lignes) {
        int suivies = minutes(lignes, l -> l.presence().getStatut() != StatutPresence.DISPENSE);
        int justifiees = minutes(lignes, l -> l.absent() && l.justifiee());
        int nonJustifiees = minutes(lignes, l -> l.absent() && !l.justifiee());
        int retards = (int) lignes.stream().filter(l -> l.presence().getStatut() == StatutPresence.RETARD).count();
        return new HeuresPresenceDto(suivies / 60d, justifiees / 60d, nonJustifiees / 60d, retards,
                suivies == 0 ? null : (int) Math.round(100d * (suivies - justifiees - nonJustifiees) / suivies));
    }

    private static int minutes(Collection<Ligne> lignes, Predicate<Ligne> filtre) {
        return lignes.stream().filter(filtre).mapToInt(l -> l.seance().minutes()).sum();
    }

    /** Une maquette sans volume horaire ne permet pas de conclure. */
    private static NiveauAssiduite niveau(ReglagePresence reglage, HeuresPresenceDto heures, int prevues) {
        if (reglage.getSeuilExclusion() == null || prevues == 0) {
            return NiveauAssiduite.NORMAL;
        }
        double part = part(heures, prevues);
        return part >= reglage.getSeuilExclusion() ? NiveauAssiduite.EXCLUSION : part >= reglage.getSeuilAlerte() ? NiveauAssiduite.ALERTE : NiveauAssiduite.NORMAL;
    }

    /** Absences non justifiées, en % des heures prévues. */
    static double part(HeuresPresenceDto heures, int prevues) {
        return 100 * heures.nonJustifiees() / prevues;
    }
}
