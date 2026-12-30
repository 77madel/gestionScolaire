package com.gestionscolaire.service;

import com.gestionscolaire.dto.ParentConnuDto;
import com.gestionscolaire.dto.TuteurDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

/** Responsables des élèves. Les identifiants sont ceux du lien entre un élève et l'un de ses responsables. */
public interface TuteurService {

    /** Un parent déjà connu de l'école garde sa fiche : seul le lien est ajouté. */
    TuteurDto create(TuteurDto tuteur);

    /** Responsable déclaré par une page publique : les coordonnées d'un parent déjà connu restent celles de l'école. */
    void rattacher(TuteurDto tuteur);

    /** Les coordonnées changent pour tous les enfants du parent ; le lien et les droits, pour celui-ci seulement. */
    TuteurDto update(UUID id, TuteurDto tuteur);

    List<TuteurDto> findByEleve(UUID eleveId);

    TuteurDto findContactPrincipal(UUID eleveId);

    /** Enfants du compte PARENT. */
    List<TuteurDto> findByCompte(UUID utilisateurId);

    /** Liste globale des tuteurs (tous élèves), avec recherche optionnelle. */
    Page<TuteurDto> rechercher(String q, Pageable pageable);

    List<ParentConnuDto> parentsConnus(String q);

    /** Ouvre les comptes parents d'un élève admis (e-mail connu, pas encore de compte). */
    void ouvrirComptes(UUID eleveId);

    void deleteById(UUID id);
}
