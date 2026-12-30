package com.gestionscolaire.pilotage;

import com.gestionscolaire.absences.SuiviAbsencesService;
import com.gestionscolaire.acces.DroitEcole;
import com.gestionscolaire.dto.AbsencesDtos.ATraiterDto;
import com.gestionscolaire.dto.FraisDtos.ADeciderDto;
import com.gestionscolaire.dto.PilotageEcoleDtos.PointDto;
import com.gestionscolaire.frais.EncaissementService;
import com.gestionscolaire.frais.Francs;
import com.gestionscolaire.model.EtatDemande;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.StatutFait;
import com.gestionscolaire.model.enums.TypeFait;
import com.gestionscolaire.personnel.ContratsPersonnel;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.*;

/** Ce qui attend un geste, selon ce que la personne a le droit de faire. */
@Component
@RequiredArgsConstructor
class PointsATraiter {

    private static final int JOURS_ETAT = 15;

    private final InscriptionRepository inscriptionRepository;
    private final IncidentDisciplineRepository incidentRepository;
    private final SanctionEleveRepository sanctionRepository;
    private final HeureEffectueeRepository heureRepository;
    private final EtatDemandeRepository etatRepository;
    private final SuiviAbsencesService absences;
    private final ContratsPersonnel contrats;
    private final EncaissementService frais;

    /** direction : ajoute ce que la direction seule décide. */
    List<PointDto> lire(Set<DroitEcole> droits, boolean direction) {
        UUID ecole = TenantContext.get();
        LocalDate jour = LocalDate.now();
        List<PointDto> points = new ArrayList<>();
        if (direction) {
            for (EtatDemande e : etatRepository.aEnvoyer(ecole)) {
                if (e.getARendreLe() != null && !e.getARendreLe().isAfter(jour.plusDays(JOURS_ETAT))) {
                    points.add(new PointDto("État à envoyer", "Pour " + e.getDestinataire().libelle() + ", " + (e.getARendreLe().isBefore(jour) ? "il fallait le rendre le " : "avant le ") + Francs.DATE.format(e.getARendreLe()), "/ecole/statistiques/etats", 1));
                }
            }
            long attente = inscriptionRepository.countByEtablissementIdAndStatut(ecole, StatutDossier.EN_ATTENTE);
            ajouter(points, attente, "Inscription à valider", "Inscriptions à valider", "Sans validation, ni carte ni appel", "/ecole/inscriptions/a-valider");
            ADeciderDto argent = frais.aDecider();
            ajouter(points, argent.remises().size() + argent.annulations().size() + argent.remboursements().size() + argent.caisses().size(), "Décision sur les frais", "Décisions sur les frais", "Réductions, reçus à annuler ou à rembourser, caisses à contrôler", "/ecole/paiements-scolarite");
            ajouter(points, sanctionRepository.countByEtablissementIdAndDecideeLeIsNull(ecole), "Sanction à décider", "Sanctions à décider", "Proposées par la surveillance", "/ecole/vie-scolaire");
        }
        if (droits.contains(DroitEcole.ABSENCES_GERER)) {
            ATraiterDto a = absences.aTraiter();
            ajouter(points, a.justificatifs().size(), "Justificatif à examiner", "Justificatifs à examiner", "Envoyés par les familles", "/ecole/absences");
            ajouter(points, a.seuils().size(), "Élève au-dessus du seuil d'absences", "Élèves au-dessus du seuil d'absences", "Une lettre à la famille est proposée", "/ecole/absences");
            ajouter(points, a.risques().size(), "Élève qui risque de décrocher", "Élèves qui risquent de décrocher", "Souvent absents, ou en forte baisse", "/ecole/absences");
        }
        if (droits.contains(DroitEcole.DISCIPLINE_GERER)) {
            ajouter(points, incidentRepository.countByEtablissementIdAndTypeAndStatut(ecole, TypeFait.INCIDENT, StatutFait.A_EXAMINER), "Incident à examiner", "Incidents à examiner", "Signalés par les enseignants", "/ecole/vie-scolaire");
        }
        if (droits.contains(DroitEcole.HEURES_GERER)) {
            LocalDate mois = jour.withDayOfMonth(1).minusMonths(1);
            ajouter(points, heureRepository.enseignantsAValider(ecole, mois, mois.plusMonths(1).minusDays(1)), "Enseignant dont les heures du mois passé attendent", "Enseignants dont les heures du mois passé attendent", "Heures à valider ou contestées", "/ecole/personnel");
        }
        if (droits.contains(DroitEcole.ENSEIGNANTS_GERER)) {
            ajouter(points, contrats.echeances().size(), "Contrat ou papier à renouveler", "Contrats ou papiers à renouveler", "Fini, ou bientôt", "/ecole/personnel/echeances");
        }
        return points;
    }

    private static void ajouter(List<PointDto> points, long nombre, String un, String plusieurs, String detail, String lien) {
        if (nombre > 0) {
            points.add(new PointDto(nombre == 1 ? un : plusieurs, detail, lien, nombre));
        }
    }
}
