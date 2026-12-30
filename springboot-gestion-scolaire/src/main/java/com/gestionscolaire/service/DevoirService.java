package com.gestionscolaire.service;

import com.gestionscolaire.model.Devoir;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

public interface DevoirService {

    Devoir findById(UUID id);

    List<Devoir> findByEnseignant(UUID enseignantId);

    /**
     * Devoirs de la classe où l'élève (résolu depuis le compte connecté) a une inscription VALIDE
     * pour l'année active - espace élève "Devoirs".
     */
    List<Devoir> findPourEleveConnecte(UUID utilisateurId);

    /** Un devoir de la classe de cet élève ; celui d'une autre classe est introuvable pour lui. */
    Devoir findPourEleve(UUID id, UUID utilisateurId);

    Devoir create(Devoir devoir, MultipartFile fichierConsigne);

    Devoir update(UUID id, Devoir devoir, MultipartFile fichierConsigne);

    void deleteById(UUID id);
}
