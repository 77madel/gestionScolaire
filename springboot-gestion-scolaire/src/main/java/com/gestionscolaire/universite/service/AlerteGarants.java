package com.gestionscolaire.universite.service;

import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.Garant;
import com.gestionscolaire.universite.model.ModeleMessage;
import com.gestionscolaire.universite.model.PartGarant;
import com.gestionscolaire.universite.model.ReglageGarant;
import com.gestionscolaire.universite.model.TypeMessage;
import com.gestionscolaire.universite.repository.GarantRepository;
import com.gestionscolaire.universite.repository.ReglageGarantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Ce qu'un garant a le droit de voir, et les messages qu'il reçoit : jamais plus que ce que l'étudiant ou son âge permet (EF-POR-03). */
@Component
@RequiredArgsConstructor
class AlerteGarants {

    static final String LIEN = "/espace-eleve/dossier";

    private final GarantRepository garantRepository;
    private final ReglageGarantRepository reglageRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final Contacts contacts;
    private final Messagerie messagerie;

    ReglageGarant reglage() {
        UUID etablissement = TenantContext.get();
        return reglageRepository.findById(etablissement).orElseGet(() -> ReglageGarant.builder().etablissementId(etablissement).build());
    }

    /** Jour où l'étudiant devient majeur ; null s'il l'est déjà. */
    static LocalDate majeurLe(Eleve eleve, ReglageGarant reglage) {
        LocalDate jour = eleve.getDateNaissance().plusYears(reglage.getMajorite());
        return jour.isAfter(LocalDate.now()) ? jour : null;
    }

    static boolean voit(Garant garant, Eleve eleve, PartGarant part, ReglageGarant reglage) {
        return garant.accepte(part) || majeurLe(eleve, reglage) != null;
    }

    /** Prévient les garants autorisés de chaque étudiant ; rend vrai si l'un d'eux est joint. */
    boolean prevenir(Collection<Eleve> eleves, PartGarant part, TypeNotificationInterne type, String titre, Function<Eleve, String> message) {
        ReglageGarant reglage = reglage();
        Map<UUID, Eleve> parId = eleves.stream().collect(Collectors.toMap(Eleve::getId, Function.identity(), (a, b) -> a));
        List<Garant> garants = garantRepository.findByEleveIdIn(parId.keySet()).stream().filter(g -> voit(g, parId.get(g.getEleveId()), part, reglage)).toList();
        return ecrire(garants, parId, type, titre, message) > 0;
    }

    /** Prévient un garant de ce qui concerne son propre compte. */
    void prevenir(Garant garant, Eleve eleve, String titre, String message) {
        ecrire(List.of(garant), Map.of(eleve.getId(), eleve), TypeNotificationInterne.INFO, titre, e -> message);
    }

    private int ecrire(List<Garant> garants, Map<UUID, Eleve> eleves, TypeNotificationInterne type, String titre, Function<Eleve, String> message) {
        if (garants.isEmpty()) {
            return 0;
        }
        Map<UUID, Utilisateur> comptes = utilisateurRepository.findAllById(garants.stream().map(Garant::getUtilisateurId).distinct().toList()).stream()
                .filter(u -> Boolean.TRUE.equals(u.getStatutActif())).collect(Collectors.toMap(Utilisateur::getId, Function.identity()));
        Map<UUID, UUID> formations = contacts.etudiants(garants.stream().map(g -> eleves.get(g.getEleveId())).distinct().toList()).stream().filter(p -> p.formationId() != null)
                .collect(Collectors.toMap(Contacts.Personne::eleveId, Contacts.Personne::formationId));
        ModeleMessage modele = messagerie.modele(TypeMessage.GARANT);
        int joints = 0;
        for (Garant g : garants) {
            Utilisateur compte = comptes.get(g.getUtilisateurId());
            if (compte != null) {
                Eleve e = eleves.get(g.getEleveId());
                Messagerie.Avis avis = new Messagerie.Avis(TypeMessage.GARANT, type, titre, message.apply(e), LIEN);
                joints += messagerie.ecrire(List.of(contacts.garant(compte, e.getId(), formations.get(e.getId()))), avis, Map.of("etudiant", nom(e)), modele, modele.isParEmail(), modele.isParSms(), null);
            }
        }
        return joints;
    }

    static String nom(Eleve e) {
        return e.getPrenom() + " " + e.getNom();
    }
}
