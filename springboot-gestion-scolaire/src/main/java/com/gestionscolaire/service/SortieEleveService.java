package com.gestionscolaire.service;

import com.gestionscolaire.model.SortieEleve;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

public interface SortieEleveService {

    /** Enregistre la sortie définitive d'un élève et met à jour son statut de scolarité. */
    SortieEleve enregistrerSortie(SortieEleve sortieEleve);

    /** Valide, stocke et rattache le document justificatif de la sortie (remplace l'ancien le cas échéant). */
    SortieEleve uploaderDocument(UUID id, MultipartFile fichier);

    SortieEleve findByEleve(UUID eleveId);

    SortieEleve findById(UUID id);
}
