package com.gestionscolaire.universite.service;

import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.ContenuCours;
import com.gestionscolaire.universite.model.DepotDevoir;
import com.gestionscolaire.universite.model.DevoirCours;
import com.gestionscolaire.universite.model.SupportCours;
import com.gestionscolaire.universite.model.TypeMessage;
import com.gestionscolaire.universite.repository.DepotDevoirRepository;
import com.gestionscolaire.universite.repository.DevoirCoursRepository;
import com.gestionscolaire.universite.repository.SupportCoursRepository;
import com.gestionscolaire.universite.service.ReferentielNotes.Cours;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Prévient les étudiants d'un document ou d'un devoir quand il devient visible, puis la veille de la date limite. */
@Service
@RequiredArgsConstructor
@Transactional
public class AnnonceCours {

    static final DateTimeFormatter INSTANT = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");

    private final SupportCoursRepository supportRepository;
    private final DevoirCoursRepository devoirRepository;
    private final DepotDevoirRepository depotRepository;
    private final EspaceCours espace;
    private final Messagerie messagerie;

    /** Appelé chaque heure, pour les publications programmées. */
    public void annoncer() {
        LocalDateTime maintenant = LocalDateTime.now();
        UUID etablissement = TenantContext.get();
        supportRepository.findByEtablissementIdAndAnnonceLeIsNullAndPublieLeLessThanEqual(etablissement, maintenant).forEach(s -> annoncer(espace.enseignement(s).cours(), s));
        devoirRepository.findByEtablissementIdAndAnnonceLeIsNullAndPublieLeLessThanEqual(etablissement, maintenant).forEach(d -> annoncer(espace.enseignement(d).cours(), d));
        for (DevoirCours d : devoirRepository.findByEtablissementIdAndAnnonceLeIsNotNullAndRappeleLeIsNullAndLimiteBetween(etablissement, maintenant, maintenant.plusHours(24))) {
            rappeler(d);
        }
    }

    /** Sans effet avant la date de publication : la tâche de chaque heure s'en charge. */
    void annoncer(Cours cours, SupportCours s) {
        if (s.getAnnonceLe() == null && !s.getPublieLe().isAfter(LocalDateTime.now())) {
            prevenir(cours, s, TypeNotificationInterne.INFO, "Nouveau document de cours", "« " + s.getTitre() + " » est disponible en " + cours.ec().getIntitule() + ".", Set.of());
            s.setAnnonceLe(LocalDateTime.now());
            supportRepository.save(s);
        }
    }

    void annoncer(Cours cours, DevoirCours d) {
        LocalDateTime maintenant = LocalDateTime.now();
        if (d.getAnnonceLe() == null && !d.getPublieLe().isAfter(maintenant)) {
            prevenir(cours, d, TypeNotificationInterne.DEVOIR, "Nouveau devoir", "« " + d.getTitre() + " » en " + cours.ec().getIntitule() + " : à remettre avant le " + d.getLimite().format(INSTANT) + ".", Set.of());
            d.setAnnonceLe(maintenant);
            // Un devoir court est déjà annoncé avec sa date limite : pas de rappel dans la foulée.
            d.setRappeleLe(d.getLimite().isBefore(maintenant.plusHours(24)) ? maintenant : null);
            devoirRepository.save(d);
        }
    }

    /** La date limite d'un devoir déjà annoncé a changé. */
    void reporter(Cours cours, DevoirCours d) {
        prevenir(cours, d, TypeNotificationInterne.DEVOIR, "Date limite modifiée", "« " + d.getTitre() + " » en " + cours.ec().getIntitule() + " est maintenant à remettre avant le " + d.getLimite().format(INSTANT) + ".",
                Set.of());
    }

    private void rappeler(DevoirCours d) {
        Cours cours = espace.enseignement(d).cours();
        Set<UUID> remis = depotRepository.findByDevoirIdIn(List.of(d.getId())).stream().map(DepotDevoir::getInscriptionId).collect(Collectors.toSet());
        prevenir(cours, d, TypeNotificationInterne.DEVOIR, "Devoir à remettre", "Vous n'avez pas encore remis « " + d.getTitre() + " » en " + cours.ec().getIntitule() + ". Date limite : " + d.getLimite().format(INSTANT) + ".",
                remis);
        d.setRappeleLe(LocalDateTime.now());
        devoirRepository.save(d);
    }

    private void prevenir(Cours cours, ContenuCours contenu, TypeNotificationInterne type, String titre, String message, Set<UUID> sauf) {
        messagerie.etudiants(espace.destinataires(cours, contenu).stream().filter(e -> !sauf.contains(e.id())).map(ReferentielNotes.Etudiant::eleve).sorted(Comparator.comparing(Eleve::getMatricule)).toList(),
                new Messagerie.Avis(TypeMessage.COURS, type, titre, message, "/espace-eleve/cours/" + cours.annee().getId() + "/" + cours.ec().getId()));
    }
}
