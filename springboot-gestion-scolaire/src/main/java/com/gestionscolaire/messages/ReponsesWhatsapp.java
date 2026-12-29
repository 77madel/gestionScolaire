package com.gestionscolaire.messages;

import com.gestionscolaire.dto.SituationPaiementDto;
import com.gestionscolaire.frais.*;
import com.gestionscolaire.messages.MessagesFamilles.Ecole;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.StatutJustification;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.*;
import java.util.stream.Collectors;

/** Réponses automatiques aux demandes simples d'un parent reconnu (COM-11, COM-12). */
@Component
@RequiredArgsConstructor
class ReponsesWhatsapp {

    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM");
    private static final int ABSENCES_CITEES = 5;

    private final MessagesFamilles messages;
    private final EleveTuteurRepository lienRepository;
    private final EtablissementRepository etablissementRepository;
    private final ComptesScolarite comptes;
    private final AbsenceRepository absenceRepository;
    private final BulletinRepository bulletinRepository;

    /** demande : en majuscules, sans accent. Faux si personne n'y répond ici. */
    boolean repondre(List<Tuteur> parents, String demande) {
        Ecole ecole = messages.ecole();
        Tuteur parent = parents.get(0);
        switch (demande) {
            case "OUI", "OUI MERCI", "OK" -> {
                parents.forEach(t -> {
                    t.setWhatsappAccordLe(LocalDateTime.now());
                    t.setWhatsappArretLe(null);
                });
                messages.repondre(ecole, parent, "merci, votre accord est enregistré. Écrivez SOLDE, ABSENCES ou BULLETIN pour une réponse tout de suite, STOP pour ne plus recevoir de messages ici.");
            }
            case "STOP", "ARRET", "ARRETER", "ARRETEZ" -> {
                parents.forEach(t -> t.setWhatsappArretLe(LocalDateTime.now()));
                messages.repondre(ecole, parent, "vous ne recevrez plus nos messages sur WhatsApp. Écrivez OUI pour les reprendre.");
            }
            case "SOLDE", "FRAIS" -> informer(ecole, parents, l -> Boolean.TRUE.equals(l.getResponsablePaiement()), this::solde, "aucun enfant dont vous payez les frais n'est inscrit cette année.");
            case "ABSENCES", "ABSENCE" -> informer(ecole, parents, l -> Boolean.TRUE.equals(l.getRecoitAlertes()), this::absences, "aucun de vos enfants n'est inscrit cette année.");
            case "BULLETIN", "BULLETINS", "NOTES" -> bulletins(ecole, parents);
            default -> {
                return false;
            }
        }
        return true;
    }

    private void informer(Ecole ecole, List<Tuteur> parents, Predicate<EleveTuteur> concerne, BiFunction<Eleve, AnneeScolaire, String> phrase, String rien) {
        List<Tuteur> daccord = parents.stream().filter(Tuteur::accepteWhatsapp).toList();
        if (daccord.isEmpty()) {
            messages.repondre(ecole, parents.get(0), "répondez d'abord OUI pour accepter nos messages sur WhatsApp.");
            return;
        }
        AnneeScolaire annee = etablissementRepository.findById(TenantContext.get()).orElseThrow().getAnneeScolaireActive();
        String texte = annee == null ? "" : lienRepository.findByTuteurIdIn(daccord.stream().map(Tuteur::getId).toList()).stream().filter(concerne).map(EleveTuteur::getEleve).distinct()
                .map(e -> phrase.apply(e, annee)).filter(Objects::nonNull).collect(Collectors.joining(" "));
        messages.repondre(ecole, daccord.get(0), texte.isEmpty() ? rien : texte);
    }

    private String solde(Eleve e, AnneeScolaire annee) {
        SituationPaiementDto s = comptes.situation(e.getId(), annee.getId());
        if (s.inscriptionId() == null || s.grilleTarifaireAbsente()) {
            return null;
        }
        return nom(e) + " : reste à payer " + Francs.ecrire(s.resteAPayer()) + (s.exigible().signum() > 0 ? ", dont " + Francs.ecrire(s.exigible()) + " attendus maintenant." : ".");
    }

    private String absences(Eleve e, AnneeScolaire annee) {
        List<Absence> siennes = absenceRepository.findByEleveIdOrderByDateDesc(e.getId()).stream()
                .filter(a -> a.getStatutJustification() != StatutJustification.JUSTIFIE && !a.getDate().isBefore(annee.getDateDebut())).toList();
        List<LocalDate> jours = siennes.stream().map(Absence::getDate).distinct().toList();
        return nom(e) + (jours.isEmpty() ? " : aucune absence à justifier." : " : à justifier, " + jours.stream().limit(ABSENCES_CITEES).map(JOUR::format).collect(Collectors.joining(", "))
                + (jours.size() > ABSENCES_CITEES ? " et " + (jours.size() - ABSENCES_CITEES) + " autre(s) jour(s)." : "."));
    }

    /** Le dernier bulletin de chaque enfant, en document. La moyenne n'est pas écrite dans le message (règle 14). */
    private void bulletins(Ecole ecole, List<Tuteur> parents) {
        List<Tuteur> daccord = parents.stream().filter(Tuteur::accepteWhatsapp).toList();
        AnneeScolaire annee = etablissementRepository.findById(TenantContext.get()).orElseThrow().getAnneeScolaireActive();
        List<EleveTuteur> liens = annee == null ? List.of() : lienRepository.findByTuteurIdIn(daccord.stream().map(Tuteur::getId).toList()).stream().filter(l -> Boolean.TRUE.equals(l.getRecoitBulletin())).toList();
        if (daccord.isEmpty() || liens.isEmpty()) {
            messages.repondre(ecole, parents.get(0), daccord.isEmpty() ? "répondez d'abord OUI pour accepter nos messages sur WhatsApp." : "aucun de vos enfants n'est inscrit cette année.");
            return;
        }
        Set<UUID> vus = new HashSet<>();
        for (EleveTuteur l : liens) {
            Eleve e = l.getEleve();
            if (!vus.add(e.getId())) {
                continue;
            }
            List<Bulletin> publies = bulletinRepository.publiesDeLAnnee(e.getId(), annee.getId());
            Bulletin b = publies.isEmpty() ? null : publies.get(publies.size() - 1);
            if (b != null && b.estRemis()) {
                messages.repondre(ecole, daccord.get(0), "bulletin de " + nom(e) + ", " + b.getPeriode().getLibelle() + ".", b.getId());
            } else if (b != null && Boolean.TRUE.equals(l.getResponsablePaiement()) && b.getMontantDu() != null) {
                messages.repondre(ecole, daccord.get(0), "le bulletin de " + nom(e) + " (" + b.getPeriode().getLibelle() + ") sera remis après le règlement de " + Francs.ecrire(b.getMontantDu()) + ".");
            } else {
                messages.repondre(ecole, daccord.get(0), nom(e) + " : " + (b == null ? "pas encore de bulletin publié." : "le bulletin n'est pas encore disponible. Appelez l'école."));
            }
        }
    }

    private static String nom(Eleve e) {
        return e.getPrenom() + " " + e.getNom().charAt(0) + ".";
    }
}
