package com.gestionscolaire.edt;

import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.service.NotificationInterneService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/** Prévient ceux que le changement touche, une seule fois chacun (règle 7). */
@Component
@RequiredArgsConstructor
class AnnonceEdt {

    private final InscriptionRepository inscriptionRepository;
    private final NotificationInterneService notifications;

    /** {classe} : la classe de l'élève, ou celles des enfants. */
    void familles(Collection<UUID> classeIds, String titre, String message) {
        if (classeIds.isEmpty()) {
            return;
        }
        Map<UUID, Utilisateur> comptes = new LinkedHashMap<>();
        Map<UUID, Set<String>> classes = new LinkedHashMap<>();
        for (Object[] ligne : inscriptionRepository.comptesDesFamilles(classeIds)) {
            Utilisateur u = (Utilisateur) ligne[0];
            comptes.put(u.getId(), u);
            classes.computeIfAbsent(u.getId(), k -> new TreeSet<>()).add((String) ligne[1]);
        }
        comptes.forEach((id, u) -> notifications.signaler(u, titre, message.replace("{classe}", String.join(", ", classes.get(id))), "/espace-eleve/emploi-du-temps", null));
    }

    void enseignant(Enseignant enseignant, String titre, String message) {
        if (enseignant.getUtilisateur() != null) {
            notifications.signaler(enseignant.getUtilisateur(), titre, message, "/espace-enseignant/emploi-du-temps", null);
        }
    }
}
