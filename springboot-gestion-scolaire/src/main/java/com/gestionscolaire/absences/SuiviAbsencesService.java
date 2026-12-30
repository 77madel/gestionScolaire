package com.gestionscolaire.absences;

import com.gestionscolaire.dto.AbsencesDtos.*;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.frais.Francs;
import com.gestionscolaire.model.Absence;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.enums.*;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AbsenceService;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.service.NotificationInterneService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/** Ce que la surveillance regarde chaque jour, et les justificatifs que les familles envoient (ABS-03, ABS-04, règle 10). */
@Service
@RequiredArgsConstructor
@Transactional
public class SuiviAbsencesService {

    private final AbsenceRepository absenceRepository;
    private final MessageAbsenceRepository messageRepository;
    private final TuteurRepository tuteurRepository;
    private final AppelsEcoleService appels;
    private final JoursNonTravaillesService calendrier;
    private final SeuilsAbsenceService seuils;
    private final Surveillance surveillance;
    private final AbsenceService absenceService;
    private final NotificationInterneService notifications;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public JourneeDto journee(LocalDate jour) {
        Map<UUID, List<Absence>> parEleve = absenceRepository.findDesEleves(TenantContext.get(), jour, jour).stream().collect(Collectors.groupingBy(a -> a.getEleve().getId()));
        List<AbsentDto> absents = parEleve.values().stream().map(SuiviAbsencesService::absent).sorted(Comparator.comparing(AbsentDto::classe).thenComparing(AbsentDto::eleve)).toList();
        int attente = (int) messageRepository.findByEtablissementIdAndStatutOrderByDateDesc(TenantContext.get(), StatutMessageAbsence.EN_ATTENTE).stream().filter(m -> m.getDate().equals(jour)).count();
        return new JourneeDto(jour, calendrier.ferme(jour).orElse(null), appels.duJour(jour), absents, attente);
    }

    private static AbsentDto absent(List<Absence> absences) {
        absences.sort(Comparator.comparing(a -> a.getCreneau() == null ? java.time.LocalTime.MIN : a.getCreneau().getHeureDebut()));
        Eleve e = absences.get(0).getEleve();
        String classe = absences.stream().map(a -> a.getAppel() != null ? a.getAppel().getClasse().getNom() : a.getCreneau() != null ? a.getCreneau().getClasse().getNom() : "").filter(c -> !c.isEmpty()).findFirst().orElse("");
        StatutJustification statut = absences.stream().map(Absence::getStatutJustification).max(Comparator.comparing(s -> s == StatutJustification.EN_ATTENTE ? 2 : s == StatutJustification.NON_JUSTIFIE ? 1 : 0)).orElseThrow();
        String detail = absences.stream().map(a -> (a.getCreneau() != null ? a.getCreneau().getMatiere().getLibelle() + " " + Francs.HEURE.format(a.getCreneau().getHeureDebut())
                : a.getDemiJournee() == null ? "Toute la journée" : a.getDemiJournee() == DemiJournee.MATIN ? "Matin" : "Après-midi")
                + (a.getType() == TypeAbsence.RETARD ? " (retard" + (a.getMinutesRetard() == null ? "" : " de " + a.getMinutesRetard() + " min") + ")" : "")).collect(Collectors.joining(", "));
        return new AbsentDto(e.getId(), nom(e), classe, (int) absences.stream().filter(a -> a.getType() == TypeAbsence.ABSENCE).count(), (int) absences.stream().filter(a -> a.getType() == TypeAbsence.RETARD).count(), statut, detail);
    }

    @Transactional(readOnly = true)
    public ATraiterDto aTraiter() {
        Map<List<Object>, List<Absence>> recus = absenceRepository.findByEtablissementIdAndEleveIsNotNullAndStatutJustificationOrderByDate(TenantContext.get(), StatutJustification.EN_ATTENTE).stream()
                .collect(Collectors.groupingBy(a -> List.of(a.getEleve().getId(), a.getDate()), LinkedHashMap::new, Collectors.toList()));
        List<JustificatifDto> justificatifs = recus.values().stream().map(l -> {
            Absence a = l.get(0);
            return new JustificatifDto(a.getId(), a.getEleve().getId(), nom(a.getEleve()), a.getDate(), l.size(), a.getTypeMotif(), a.getMotif(), a.getDocumentJustificatif() != null, a.getJustificatifRecuLe());
        }).toList();
        List<MessageAValiderDto> messages = messageRepository.findByEtablissementIdAndStatutOrderByDateDesc(TenantContext.get(), StatutMessageAbsence.A_VALIDER).stream()
                .map(m -> new MessageAValiderDto(m.getId(), nom(m.getEleve()), m.getTuteur().getPrenom() + " " + m.getTuteur().getNom(), m.getDate(), m.getContenu())).toList();
        SeuilsAbsenceService.Dates p = seuils.periode().orElse(null);
        return new ATraiterDto(justificatifs, messages, p == null ? null : p.debut(), p == null ? null : p.fin(), p == null ? List.of() : seuils.atteints(p), seuils.risques());
    }

    /** La famille explique une absence : la réponse vaut pour tous les cours manqués ce jour-là. */
    public void recevoir(UUID eleveId, UUID absenceId, TypeMotifAbsence type, String motif, MultipartFile fichier) {
        Absence absence = absenceRepository.findById(absenceId).filter(a -> a.getEleve() != null && a.getEleve().getId().equals(eleveId)).orElseThrow(() -> new ResourceNotFoundException("Absence", absenceId));
        if (type == TypeMotifAbsence.SANS_MOTIF) {
            throw new RegleGestionException("Choisissez la raison de l'absence.");
        }
        List<Absence> duJour = absenceRepository.findByEleveIdAndDate(eleveId, absence.getDate()).stream().filter(a -> a.getStatutJustification() != StatutJustification.JUSTIFIE).toList();
        if (duJour.isEmpty()) {
            throw new RegleGestionException("Cette absence est déjà justifiée.");
        }
        boolean avecFichier = fichier != null && !fichier.isEmpty();
        if (avecFichier) {
            absenceService.ajouterJustificatif(absenceId, fichier);
        }
        for (Absence a : duJour) {
            a.setTypeMotif(type);
            a.setMotif(motif == null || motif.isBlank() ? null : motif.trim());
            a.setStatutJustification(StatutJustification.EN_ATTENTE);
            a.setJustificatifRecuLe(LocalDateTime.now());
            if (avecFichier) {
                a.setDocumentJustificatif(absence.getDocumentJustificatif());
                a.setNomFichierJustificatif(absence.getNomFichierJustificatif());
            }
        }
        auteur.tracer("JUSTIFICATIF_RECU", "Absence", absenceId, null, nom(absence.getEleve()) + ", " + Francs.DATE.format(absence.getDate()) + " : " + type + (avecFichier ? ", avec une pièce" : ""));
        surveillance.prevenir("Justificatif reçu", nom(absence.getEleve()) + ", absence du " + Francs.DATE.format(absence.getDate()) + ".", SeuilsAbsenceService.LIEN);
    }

    /** Seule la surveillance accepte ou refuse, pour toutes les absences du même jour. */
    public void decider(UUID absenceId, DecisionJustificatifDto dto) {
        Absence absence = absenceService.findById(absenceId);
        List<Absence> duJour = absence.getEleve() == null ? List.of()
                : absenceRepository.findByEleveIdAndDate(absence.getEleve().getId(), absence.getDate()).stream().filter(a -> a.getStatutJustification() == StatutJustification.EN_ATTENTE).toList();
        if (duJour.isEmpty()) {
            throw new RegleGestionException("Ce justificatif a déjà reçu une réponse.");
        }
        boolean sansRaison = dto.motif() == null || dto.motif().isBlank();
        if (!dto.accepte() && sansRaison) {
            throw new RegleGestionException("Dites à la famille pourquoi le justificatif est refusé.");
        }
        for (Absence a : duJour) {
            a.setStatutJustification(dto.accepte() ? StatutJustification.JUSTIFIE : StatutJustification.NON_JUSTIFIE);
            a.setJustifiePar(dto.accepte() ? auteur.utilisateur() : null);
            a.setJustifieLe(dto.accepte() ? LocalDateTime.now() : null);
        }
        Eleve eleve = absence.getEleve();
        String jour = Francs.DATE.format(absence.getDate());
        String reponse = dto.accepte() ? "L'absence de " + eleve.getPrenom() + " du " + jour + " est justifiée." : "Le justificatif de l'absence de " + eleve.getPrenom() + " du " + jour + " est refusé : " + dto.motif().trim();
        tuteurRepository.findPourAlertes(eleve.getId()).stream().filter(t -> t.getUtilisateur() != null)
                .forEach(t -> notifications.signaler(t.getUtilisateur(), dto.accepte() ? "Absence justifiée" : "Justificatif refusé", reponse, MessagesAbsenceService.LIEN + "?eleveId=" + eleve.getId(), null));
        auteur.tracer(dto.accepte() ? "ABSENCE_JUSTIFIEE" : "JUSTIFICATIF_REFUSE", "Absence", absenceId, null, nom(eleve) + ", " + jour + (sansRaison ? "" : " : " + dto.motif().trim()));
    }

    private static String nom(Eleve e) {
        return e.getPrenom() + " " + e.getNom();
    }
}
