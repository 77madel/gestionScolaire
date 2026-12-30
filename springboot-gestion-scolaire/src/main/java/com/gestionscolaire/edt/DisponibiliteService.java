package com.gestionscolaire.edt;

import com.gestionscolaire.dto.EdtDtos.DisponibiliteDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.DisponibiliteEnseignant;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.PlageHoraire;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.repository.DisponibiliteEnseignantRepository;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Quand un enseignant peut venir : un vacataire enseigne souvent dans plusieurs écoles (EDT-08). */
@Service
@RequiredArgsConstructor
@Transactional
public class DisponibiliteService {

    private final DisponibiliteEnseignantRepository repository;
    private final EnseignantRepository enseignantRepository;
    private final AnneeScolaireRepository anneeRepository;
    private final AuteurCourant auteur;

    /** Disponibilités de toute l'école pour une année. */
    record Disponibilites(Map<UUID, List<DisponibiliteEnseignant>> parEnseignant) {

        /** Sans rien de saisi, l'enseignant est toujours là. */
        boolean peut(UUID enseignantId, PlageHoraire plage) {
            List<DisponibiliteEnseignant> siennes = parEnseignant.getOrDefault(enseignantId, List.of());
            if (siennes.stream().anyMatch(d -> !d.isDisponible() && d.getPlage().chevauche(plage))) {
                return false;
            }
            return siennes.stream().noneMatch(DisponibiliteEnseignant::isDisponible) || siennes.stream().anyMatch(d -> d.isDisponible() && d.getPlage().contient(plage));
        }

        boolean limite(UUID enseignantId) {
            return parEnseignant.containsKey(enseignantId);
        }
    }

    @Transactional(readOnly = true)
    Disponibilites pour(UUID anneeId) {
        return new Disponibilites(repository.findByAnneeScolaireIdAndEtablissementId(anneeId, TenantContext.get()).stream().collect(Collectors.groupingBy(d -> d.getEnseignant().getId())));
    }

    @Transactional(readOnly = true)
    public List<DisponibiliteDto> lire(UUID enseignantId, UUID anneeId) {
        return repository.findByEnseignantIdAndAnneeScolaireId(enseignantId, anneeId).stream().sorted(Comparator.comparing(DisponibiliteEnseignant::getPlage, HoraireService.ORDRE))
                .map(d -> new DisponibiliteDto(d.getPlage().jour(), d.getPlage().debut(), d.getPlage().fin(), d.isDisponible())).toList();
    }

    public List<DisponibiliteDto> enregistrer(UUID enseignantId, UUID anneeId, List<DisponibiliteDto> saisies) {
        Enseignant enseignant = enseignantRepository.findById(enseignantId).orElseThrow(() -> new ResourceNotFoundException("Enseignant", enseignantId));
        AnneeScolaire annee = anneeRepository.findById(anneeId).orElseThrow(() -> new ResourceNotFoundException("Année scolaire", anneeId));
        repository.deleteAllInBatch(repository.findByEnseignantIdAndAnneeScolaireId(enseignantId, anneeId));
        for (DisponibiliteDto s : saisies) {
            if (!s.fin().isAfter(s.debut())) {
                throw new RegleGestionException("Le " + HoraireService.jour(s.jour()) + " : la fin doit être après le début.");
            }
            repository.save(DisponibiliteEnseignant.builder().enseignant(enseignant).anneeScolaire(annee).plage(new PlageHoraire(s.jour(), s.debut(), s.fin())).disponible(s.disponible()).build());
        }
        auteur.tracer("DISPONIBILITES_ENSEIGNANT", "Enseignant", enseignantId, null, saisies.size() + " plage(s)");
        repository.flush();
        return lire(enseignantId, anneeId);
    }
}
