package com.gestionscolaire.absences;

import com.gestionscolaire.dto.AbsencesDtos.JourNonTravailleDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.frais.Francs;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.JourNonTravaille;
import com.gestionscolaire.model.enums.TypeJourNonTravaille;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.repository.JourNonTravailleRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.MonthDay;
import java.util.*;

/** Jours fériés, congés et fermetures de l'école. */
@Service
@RequiredArgsConstructor
@Transactional
public class JoursNonTravaillesService {

    /** Fêtes légales du Mali à date fixe ; les autres changent chaque année et l'école les ajoute. */
    private static final Map<MonthDay, String> FETES = new TreeMap<>(Map.of(
            MonthDay.of(1, 1), "Nouvel An", MonthDay.of(1, 20), "Fête de l'Armée", MonthDay.of(3, 26), "Journée des Martyrs", MonthDay.of(5, 1), "Fête du Travail",
            MonthDay.of(5, 25), "Journée de l'Afrique", MonthDay.of(9, 22), "Fête de l'Indépendance", MonthDay.of(12, 25), "Noël"));

    private final JourNonTravailleRepository repository;
    private final AnneeScolaireRepository anneeRepository;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public List<JourNonTravailleDto> lister(UUID anneeId) {
        return repository.findByAnneeScolaireIdAndEtablissementIdOrderByDebut(annee(anneeId).getId(), TenantContext.get()).stream().map(JoursNonTravaillesService::dto).toList();
    }

    /** Le nom de la fête ou du congé ce jour-là, vide s'il y a école. */
    @Transactional(readOnly = true)
    public Optional<String> ferme(LocalDate jour) {
        return repository.entre(TenantContext.get(), jour, jour).stream().findFirst().map(JourNonTravaille::getLibelle);
    }

    @Transactional(readOnly = true)
    public List<JourNonTravailleDto> entre(LocalDate debut, LocalDate fin) {
        return repository.entre(TenantContext.get(), debut, fin).stream().map(JoursNonTravaillesService::dto).toList();
    }

    /** Chaque jour sans cours entre ces deux dates. */
    @Transactional(readOnly = true)
    public Set<LocalDate> jours(LocalDate debut, LocalDate fin) {
        Set<LocalDate> jours = new HashSet<>();
        for (JourNonTravaille j : repository.entre(TenantContext.get(), debut, fin)) {
            j.getDebut().datesUntil(j.getFin().plusDays(1)).forEach(jours::add);
        }
        return jours;
    }

    public List<JourNonTravailleDto> ajouter(UUID anneeId, JourNonTravailleDto dto) {
        AnneeScolaire annee = annee(anneeId);
        poser(JourNonTravaille.builder().anneeScolaire(annee).build(), dto);
        return lister(anneeId);
    }

    public List<JourNonTravailleDto> modifier(UUID id, JourNonTravailleDto dto) {
        JourNonTravaille jour = trouver(id);
        poser(jour, dto);
        return lister(jour.getAnneeScolaire().getId());
    }

    public void supprimer(UUID id) {
        JourNonTravaille jour = trouver(id);
        repository.delete(jour);
        auteur.tracer("JOUR_SANS_COURS", "JourNonTravaille", id, ecrire(jour), null);
    }

    /** Ajoute les fêtes à date fixe qui tombent dans l'année et n'y sont pas encore. */
    public List<JourNonTravailleDto> ajouterLesFetes(UUID anneeId) {
        AnneeScolaire annee = annee(anneeId);
        for (int an = annee.getDateDebut().getYear(); an <= annee.getDateFin().getYear(); an++) {
            for (Map.Entry<MonthDay, String> fete : FETES.entrySet()) {
                LocalDate jour = fete.getKey().atYear(an);
                if (!jour.isBefore(annee.getDateDebut()) && !jour.isAfter(annee.getDateFin()) && ferme(jour).isEmpty()) {
                    repository.save(JourNonTravaille.builder().anneeScolaire(annee).debut(jour).fin(jour).type(TypeJourNonTravaille.FERIE).libelle(fete.getValue()).build());
                }
            }
        }
        repository.flush();
        return lister(anneeId);
    }

    private void poser(JourNonTravaille jour, JourNonTravailleDto dto) {
        AnneeScolaire annee = jour.getAnneeScolaire();
        if (dto.fin().isBefore(dto.debut())) {
            throw new RegleGestionException("Le dernier jour doit être après le premier.");
        }
        if (dto.debut().isBefore(annee.getDateDebut()) || dto.fin().isAfter(annee.getDateFin())) {
            throw new RegleGestionException("Ces jours doivent être dans l'année scolaire, du " + Francs.DATE.format(annee.getDateDebut()) + " au " + Francs.DATE.format(annee.getDateFin()) + ".");
        }
        repository.entre(TenantContext.get(), dto.debut(), dto.fin()).stream().filter(j -> !j.getId().equals(jour.getId())).findFirst().ifPresent(j -> {
            throw new RegleGestionException("« " + j.getLibelle() + " » couvre déjà une partie de ces jours.");
        });
        jour.setDebut(dto.debut());
        jour.setFin(dto.fin());
        jour.setType(dto.type());
        jour.setLibelle(dto.libelle().trim());
        repository.saveAndFlush(jour);
        auteur.tracer("JOUR_SANS_COURS", "JourNonTravaille", jour.getId(), null, ecrire(jour));
    }

    private JourNonTravaille trouver(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Jour sans cours", id));
    }

    private AnneeScolaire annee(UUID id) {
        return anneeRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Année scolaire", id));
    }

    private static String ecrire(JourNonTravaille j) {
        return j.getLibelle() + ", du " + Francs.DATE.format(j.getDebut()) + " au " + Francs.DATE.format(j.getFin());
    }

    private static JourNonTravailleDto dto(JourNonTravaille j) {
        return new JourNonTravailleDto(j.getId(), j.getDebut(), j.getFin(), j.getType(), j.getLibelle());
    }
}
