package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.universite.model.Depart;
import com.gestionscolaire.universite.model.Situation;
import com.gestionscolaire.universite.model.TypeDepart;
import com.gestionscolaire.universite.repository.ArchiveDossierRepository;
import com.gestionscolaire.universite.repository.DepartRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Dit si un étudiant est présent, suspendu ou sorti : effectifs, cartes, inscriptions et certificats s'y réfèrent (RG-INS-05). */
@Component
@RequiredArgsConstructor
class SituationService {

    private final DepartRepository departRepository;
    private final ArchiveDossierRepository archiveRepository;

    Map<UUID, Situation> situations(Collection<Eleve> eleves) {
        Map<UUID, Depart> enCours = departRepository.findByEleveIdInAndDateRetourIsNull(eleves.stream().map(Eleve::getId).toList()).stream()
                .collect(Collectors.toMap(Depart::getEleveId, Function.identity()));
        return eleves.stream().distinct().collect(Collectors.toMap(Eleve::getId, e -> situation(e, enCours.get(e.getId()))));
    }

    Situation situation(Eleve eleve) {
        return situations(List.of(eleve)).get(eleve.getId());
    }

    /** Les étudiants présents, par identifiant. */
    Map<UUID, Eleve> presents(Collection<Eleve> eleves) {
        Map<UUID, Situation> situations = situations(eleves);
        return eleves.stream().filter(e -> situations.get(e.getId()) == Situation.PRESENT)
                .collect(Collectors.toMap(Eleve::getId, Function.identity(), (a, b) -> a));
    }

    void exigerNonArchive(Eleve eleve) {
        if (archiveRepository.existsById(eleve.getId())) {
            throw new RegleGestionException("Le dossier " + eleve.getMatricule() + " est archivé : rouvrez-le d'abord.");
        }
    }

    void exigerPresent(Eleve eleve) {
        exigerNonArchive(eleve);
        Situation situation = situation(eleve);
        if (situation != Situation.PRESENT) {
            throw new RegleGestionException("L'étudiant " + eleve.getMatricule()
                    + (situation == Situation.SORTI ? " est sorti de l'université" : " est suspendu") + " : réintégrez-le d'abord.");
        }
    }

    private static Situation situation(Eleve eleve, Depart enCours) {
        if (eleve.getStatutScolarite() == StatutScolarite.SORTI || enCours != null && enCours.getType() == TypeDepart.SORTIE) {
            return Situation.SORTI;
        }
        return enCours == null ? Situation.PRESENT : Situation.SUSPENDU;
    }
}
