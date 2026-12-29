package com.gestionscolaire.service.impl;

import com.gestionscolaire.dto.ParametresGenerationEdtDto;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.JourSemaine;
import com.gestionscolaire.repository.AffectationEnseignantRepository;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.CreneauEdtRepository;
import com.gestionscolaire.repository.SalleRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.CreneauEdtService;
import com.gestionscolaire.service.MatiereNiveauService;
import com.gestionscolaire.service.ResultatGenerationEdt;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Empêche automatiquement les conflits (même professeur, même salle ou même classe
 * sur deux créneaux simultanés) - cf. règle de gestion EDT-02. Permet aussi de générer
 * automatiquement l'emploi du temps hebdomadaire d'une classe - cf. EDT-01.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class CreneauEdtServiceImpl implements CreneauEdtService {

    private final CreneauEdtRepository creneauEdtRepository;
    private final ClasseRepository classeRepository;
    private final AnneeScolaireRepository anneeScolaireRepository;
    private final AffectationEnseignantRepository affectationEnseignantRepository;
    private final SalleRepository salleRepository;
    private final MatiereNiveauService matiereNiveauService;
    private final SecurityService securityService;

    @Override
    public CreneauEdt creer(CreneauEdt creneau) {
        verifierAbsenceDeConflit(creneau, null);
        return creneauEdtRepository.save(creneau);
    }

    @Override
    public CreneauEdt modifier(UUID id, CreneauEdt creneau) {
        findById(id);
        creneau.setId(id);
        verifierAbsenceDeConflit(creneau, id);
        return creneauEdtRepository.save(creneau);
    }

    private void verifierAbsenceDeConflit(CreneauEdt creneau, UUID excludeId) {
        UUID anneeId = creneau.getAnneeScolaire().getId();

        if (affectationEnseignantRepository.findByEnseignantIdAndClasseIdAndMatiereIdAndAnneeScolaireId(
                creneau.getEnseignant().getId(), creneau.getClasse().getId(),
                creneau.getMatiere().getId(), anneeId).isEmpty()) {
            throw new RegleGestionException(
                    "Cet enseignant n'est pas affecté à cette matière pour cette classe sur cette année scolaire - affectez-le d'abord via la gestion des affectations.");
        }

        if (!creneauEdtRepository.findConflitsEnseignant(
                creneau.getEnseignant().getId(), creneau.getJourSemaine(), anneeId,
                creneau.getHeureDebut(), creneau.getHeureFin(), excludeId).isEmpty()) {
            throw new RegleGestionException("Conflit détecté : l'enseignant a déjà cours sur ce créneau.");
        }

        if (!creneauEdtRepository.findConflitsSalle(
                creneau.getSalle().getId(), creneau.getJourSemaine(), anneeId,
                creneau.getHeureDebut(), creneau.getHeureFin(), excludeId).isEmpty()) {
            throw new RegleGestionException("Conflit détecté : la salle est déjà occupée sur ce créneau.");
        }

        if (!creneauEdtRepository.findConflitsClasse(
                creneau.getClasse().getId(), creneau.getJourSemaine(), anneeId,
                creneau.getHeureDebut(), creneau.getHeureFin(), excludeId).isEmpty()) {
            throw new RegleGestionException("Conflit détecté : la classe a déjà cours sur ce créneau.");
        }
    }

    // ---------- Génération automatique de l'emploi du temps (EDT-01) ----------

    private record Slot(JourSemaine jour, LocalTime debut, LocalTime fin) {}

    @Override
    public ResultatGenerationEdt genererPourClasse(UUID classeId, UUID anneeScolaireId, ParametresGenerationEdtDto parametres) {
        Classe classe = classeRepository.findById(classeId)
                .orElseThrow(() -> new ResourceNotFoundException("Classe", classeId));
        securityService.verifierMemeEtablissement(classe.getEtablissementId());
        AnneeScolaire anneeScolaire = anneeScolaireRepository.findById(anneeScolaireId)
                .orElseThrow(() -> new ResourceNotFoundException("Année scolaire", anneeScolaireId));

        validerParametres(parametres);
        List<Slot> candidats = construireCandidats(parametres);
        List<Salle> toutesLesSalles = salleRepository.findByEtablissementId(TenantContext.get());

        // Occupation actuelle de toute l'école pour l'année, pour ne jamais créer de conflit
        // avec un créneau déjà existant (classe/enseignant/salle), ni entre deux matières
        // générées dans cette même passe. Des listes d'intervalles (pas un Set<Slot>) : deux
        // créneaux peuvent se chevaucher sans être identiques (ex. générations avec une durée de
        // créneau différente, ou créneau ajouté manuellement) - seule une vraie comparaison
        // d'intervalles le détecte, une égalité exacte de Slot la manquerait.
        List<CreneauEdt> creneauxExistants = creneauEdtRepository.findByAnneeScolaireIdAndEtablissementId(anneeScolaireId, TenantContext.get());
        List<Slot> classeOccupee = new ArrayList<>();
        Map<UUID, List<Slot>> enseignantOccupe = new HashMap<>();
        Map<UUID, List<Slot>> salleOccupee = new HashMap<>();
        for (CreneauEdt c : creneauxExistants) {
            Slot s = new Slot(c.getJourSemaine(), c.getHeureDebut(), c.getHeureFin());
            if (c.getClasse().getId().equals(classeId)) {
                classeOccupee.add(s);
            }
            enseignantOccupe.computeIfAbsent(c.getEnseignant().getId(), k -> new ArrayList<>()).add(s);
            salleOccupee.computeIfAbsent(c.getSalle().getId(), k -> new ArrayList<>()).add(s);
        }

        Map<UUID, Enseignant> enseignantParMatiere = new HashMap<>();
        for (AffectationEnseignant affectation : affectationEnseignantRepository
                .findByClasseIdAndAnneeScolaireId(classeId, anneeScolaireId)) {
            enseignantParMatiere.putIfAbsent(affectation.getMatiere().getId(), affectation.getEnseignant());
        }

        UUID filiereId = classe.getFiliere() != null ? classe.getFiliere().getId() : null;
        List<MatiereNiveau> matieres = matiereNiveauService.findApplicables(classe.getNiveau().getId(), filiereId);

        List<CreneauEdt> creneauxCrees = new ArrayList<>();
        List<String> avertissements = new ArrayList<>();

        for (MatiereNiveau mn : matieres) {
            Matiere matiere = mn.getMatiere();
            Enseignant enseignant = enseignantParMatiere.get(matiere.getId());
            if (enseignant == null) {
                avertissements.add(matiere.getLibelle() + " : aucun enseignant affecté à cette classe pour cette matière, créneaux non générés.");
                continue;
            }

            int nbCreneauxVoulus = calculerNombreCreneaux(mn.getVolumeHoraireHebdo(), parametres.dureeCreneauMinutes());
            int places = 0;
            List<Slot> slotsEnseignant = enseignantOccupe.computeIfAbsent(enseignant.getId(), k -> new ArrayList<>());

            for (Slot slot : candidats) {
                if (places >= nbCreneauxVoulus) break;
                if (chevauche(classeOccupee, slot) || chevauche(slotsEnseignant, slot)) continue;

                Salle salleLibre = trouverSalleLibre(slot, salleOccupee, toutesLesSalles);
                if (salleLibre == null) continue;

                CreneauEdt nouveau = CreneauEdt.builder()
                        .classe(classe)
                        .matiere(matiere)
                        .enseignant(enseignant)
                        .salle(salleLibre)
                        .anneeScolaire(anneeScolaire)
                        .jourSemaine(slot.jour())
                        .heureDebut(slot.debut())
                        .heureFin(slot.fin())
                        .build();
                creneauxCrees.add(nouveau);

                classeOccupee.add(slot);
                slotsEnseignant.add(slot);
                salleOccupee.computeIfAbsent(salleLibre.getId(), k -> new ArrayList<>()).add(slot);
                places++;
            }

            if (places < nbCreneauxVoulus) {
                avertissements.add(matiere.getLibelle() + " : seulement " + places + "/" + nbCreneauxVoulus
                        + " créneau(x) ont pu être placés (plus de créneau disponible sans conflit).");
            }
        }

        creneauEdtRepository.saveAll(creneauxCrees);
        return new ResultatGenerationEdt(creneauxCrees, avertissements);
    }

    /**
     * heureFinMatin/heureFinApresMidi doivent être après leur borne de début respective - sans ça,
     * ajouterTranches() ne produirait aucune tranche (silencieux) ou, combiné à une durée de créneau
     * invalide, boucherait indéfiniment.
     */
    private void validerParametres(ParametresGenerationEdtDto parametres) {
        if (!parametres.heureFinMatin().isAfter(parametres.heureDebutMatin())) {
            throw new RegleGestionException("L'heure de fin du matin doit être postérieure à l'heure de début.");
        }
        boolean uneSeuleBorneApresMidi = (parametres.heureDebutApresMidi() == null) != (parametres.heureFinApresMidi() == null);
        if (uneSeuleBorneApresMidi) {
            throw new RegleGestionException("L'heure de début et l'heure de fin de l'après-midi doivent être toutes les deux renseignées, ou toutes les deux absentes.");
        }
        if (parametres.heureDebutApresMidi() != null && !parametres.heureFinApresMidi().isAfter(parametres.heureDebutApresMidi())) {
            throw new RegleGestionException("L'heure de fin de l'après-midi doit être postérieure à l'heure de début.");
        }
    }

    /** Ordre tranche-majeure/jour-mineure : étale naturellement chaque matière sur des jours différents. */
    private List<Slot> construireCandidats(ParametresGenerationEdtDto parametres) {
        List<LocalTime[]> tranches = new ArrayList<>();
        ajouterTranches(tranches, parametres.heureDebutMatin(), parametres.heureFinMatin(), parametres.dureeCreneauMinutes());
        if (parametres.heureDebutApresMidi() != null && parametres.heureFinApresMidi() != null) {
            ajouterTranches(tranches, parametres.heureDebutApresMidi(), parametres.heureFinApresMidi(), parametres.dureeCreneauMinutes());
        }

        List<Slot> candidats = new ArrayList<>();
        for (LocalTime[] tranche : tranches) {
            for (JourSemaine jour : parametres.jours()) {
                candidats.add(new Slot(jour, tranche[0], tranche[1]));
            }
        }
        return candidats;
    }

    private void ajouterTranches(List<LocalTime[]> tranches, LocalTime debut, LocalTime fin, int dureeMinutes) {
        LocalTime courant = debut;
        while (!courant.plusMinutes(dureeMinutes).isAfter(fin)) {
            tranches.add(new LocalTime[]{courant, courant.plusMinutes(dureeMinutes)});
            courant = courant.plusMinutes(dureeMinutes);
        }
    }

    private int calculerNombreCreneaux(BigDecimal volumeHoraireHebdo, int dureeCreneauMinutes) {
        BigDecimal minutesTotal = volumeHoraireHebdo.multiply(BigDecimal.valueOf(60));
        BigDecimal nb = minutesTotal.divide(BigDecimal.valueOf(dureeCreneauMinutes), 0, RoundingMode.HALF_UP);
        return Math.max(nb.intValue(), 0);
    }

    private Salle trouverSalleLibre(Slot slot, Map<UUID, List<Slot>> salleOccupee, List<Salle> toutesLesSalles) {
        for (Salle salle : toutesLesSalles) {
            if (!chevauche(salleOccupee.getOrDefault(salle.getId(), List.of()), slot)) {
                return salle;
            }
        }
        return null;
    }

    /**
     * Deux créneaux du même jour se chevauchent dès que leurs plages horaires se recoupent, même
     * si leurs bornes ne sont pas identiques (ex. un créneau de 45 min généré après coup sur une
     * grille de 60 min) - une égalité exacte entre Slot ne suffit pas à le détecter.
     */
    private boolean chevauche(List<Slot> occupes, Slot candidat) {
        return occupes.stream().anyMatch(s -> s.jour() == candidat.jour()
                && s.debut().isBefore(candidat.fin()) && s.fin().isAfter(candidat.debut()));
    }

    @Override
    @Transactional(readOnly = true)
    public CreneauEdt findById(UUID id) {
        CreneauEdt creneau = creneauEdtRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Créneau emploi du temps", id));
        securityService.verifierMemeEtablissement(creneau.getEtablissementId());
        return creneau;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CreneauEdt> findEmploiDuTempsClasse(UUID classeId, UUID anneeScolaireId) {
        return creneauEdtRepository.findByClasseIdAndAnneeScolaireIdAndEtablissementId(classeId, anneeScolaireId, TenantContext.get());
    }

    @Override
    @Transactional(readOnly = true)
    public List<CreneauEdt> findEmploiDuTempsEnseignant(UUID enseignantId, UUID anneeScolaireId) {
        return creneauEdtRepository.findByEnseignantIdAndAnneeScolaireIdAndEtablissementId(enseignantId, anneeScolaireId, TenantContext.get());
    }

    @Override
    @Transactional(readOnly = true)
    public List<CreneauEdt> findCreneauxDuJourEnseignant(UUID enseignantId, UUID anneeScolaireId) {
        JourSemaine jourSemaine = jourSemaineAujourdhui();
        if (jourSemaine == null) {
            return List.of();
        }
        return creneauEdtRepository.findByEnseignantIdAndAnneeScolaireIdAndJourSemaineAndEtablissementId(
                enseignantId, anneeScolaireId, jourSemaine, TenantContext.get());
    }

    /** Dimanche n'existe pas dans JourSemaine (pas de cours) - cf. ABS-01. */
    private JourSemaine jourSemaineAujourdhui() {
        return switch (java.time.LocalDate.now().getDayOfWeek()) {
            case MONDAY -> JourSemaine.LUNDI;
            case TUESDAY -> JourSemaine.MARDI;
            case WEDNESDAY -> JourSemaine.MERCREDI;
            case THURSDAY -> JourSemaine.JEUDI;
            case FRIDAY -> JourSemaine.VENDREDI;
            case SATURDAY -> JourSemaine.SAMEDI;
            case SUNDAY -> null;
        };
    }

    @Override
    @Transactional(readOnly = true)
    public List<CreneauEdt> findEmploiDuTempsSalle(UUID salleId, UUID anneeScolaireId) {
        return creneauEdtRepository.findBySalleIdAndAnneeScolaireIdAndEtablissementId(salleId, anneeScolaireId, TenantContext.get());
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        creneauEdtRepository.deleteById(id);
    }
}
