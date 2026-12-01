package com.gestionscolaire.service;

import com.gestionscolaire.model.Cours;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface CoursService {

    /**
     * Cours de la classe où l'élève (résolu depuis le compte connecté) a une inscription VALIDE
     * pour l'année active - espace élève "Mes cours".
     */
    Page<Cours> findPourEleveConnecte(UUID utilisateurId, String q, Pageable pageable);

    /**
     * Détail d'un cours - vérifie que l'élève connecté est bien inscrit (VALIDE, année active)
     * dans la classe de ce cours.
     *
     * @throws org.springframework.security.access.AccessDeniedException si l'élève n'est pas inscrit dans cette classe.
     */
    Cours findDetailPourEleveConnecte(UUID coursId, UUID utilisateurId);

    Cours findById(UUID id);

    List<Cours> findByEnseignant(UUID enseignantId);

    Cours create(Cours cours);

    Cours update(UUID id, Cours cours);

    void deleteById(UUID id);
}
