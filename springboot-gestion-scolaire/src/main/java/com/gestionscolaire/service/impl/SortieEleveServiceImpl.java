package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.CarteEleve;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.SortieEleve;
import com.gestionscolaire.model.enums.MotifSortie;
import com.gestionscolaire.model.enums.StatutCarte;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.repository.CarteEleveRepository;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.SortieEleveRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.service.SortieEleveService;
import com.gestionscolaire.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class SortieEleveServiceImpl implements SortieEleveService {

    private static final Set<String> TYPES_AUTORISES = Set.of("application/pdf", "image/jpeg", "image/png");
    private static final long TAILLE_MAX = 5 * 1024 * 1024; // 5 Mo

    private final SortieEleveRepository sortieEleveRepository;
    private final EleveRepository eleveRepository;
    private final CarteEleveRepository carteEleveRepository;
    private final StorageService storageService;
    private final SecurityService securityService;

    @Override
    public SortieEleve enregistrerSortie(SortieEleve sortieEleve) {
        Eleve eleve = sortieEleve.getEleve();
        securityService.verifierMemeEtablissement(eleve.getEtablissementId());
        if (sortieEleve.getDateSortie() != null && sortieEleve.getDateSortie().isAfter(java.time.LocalDate.now())) {
            throw new RegleGestionException("La date de sortie ne peut pas être dans le futur.");
        }
        // Étape 7 : refus côté serveur, l'avertissement de l'interface ne suffit pas.
        if (sortieEleve.getDateSortie() != null && eleve.getDateInscriptionInitiale() != null
                && sortieEleve.getDateSortie().isBefore(eleve.getDateInscriptionInitiale())) {
            throw new RegleGestionException("La date de sortie (" + sortieEleve.getDateSortie()
                    + ") ne peut pas précéder l'inscription de l'élève (" + eleve.getDateInscriptionInitiale() + ").");
        }
        SortieEleve deja = sortieEleveRepository.findByEleveId(eleve.getId()).orElse(null);
        if (deja != null) {
            // Admis au DEF, l'élève est déjà parti ; son lycée le demande ensuite comme transfert.
            if (deja.getMotif() != MotifSortie.ORIENTE_LYCEE || sortieEleve.getMotif() != MotifSortie.TRANSFERT) {
                throw new RegleGestionException(
                        "Une sortie a déjà été enregistrée pour l'élève " + eleve.getMatricule() + ".");
            }
            deja.setMotif(MotifSortie.TRANSFERT);
            deja.setValidePar(sortieEleve.getValidePar());
            sortieEleve = deja;
        }

        SortieEleve enregistree = sortieEleveRepository.save(sortieEleve);

        eleve.setStatutScolarite(StatutScolarite.SORTI);
        if (sortieEleve.getMotif() == MotifSortie.TRANSFERT) {
            eleve.setStatutDossier(com.gestionscolaire.model.enums.StatutDossier.TRANSFERE);
        } else if (sortieEleve.getMotif() == MotifSortie.DEMISSION) {
            eleve.setStatutDossier(com.gestionscolaire.model.enums.StatutDossier.ABANDON);
        }
        eleveRepository.save(eleve);
        // Un élève parti n'entre plus : son compte se ferme, et la page déjà ouverte avec lui.
        if (eleve.getUtilisateur() != null) {
            eleve.getUtilisateur().setStatutActif(Boolean.FALSE);
        }

        // Une carte élève active ne doit pas rester utilisable après la sortie définitive - cf. SOR-03.
        for (CarteEleve carte : carteEleveRepository.findByEleveIdAndStatut(eleve.getId(), StatutCarte.ACTIVE)) {
            carte.setStatut(StatutCarte.ANNULEE);
            carteEleveRepository.save(carte);
        }

        return enregistree;
    }

    @Override
    public SortieEleve uploaderDocument(UUID id, MultipartFile fichier) {
        SortieEleve sortie = findById(id);

        if (fichier == null || fichier.isEmpty()) {
            throw new RegleGestionException("Aucun fichier reçu.");
        }
        if (fichier.getSize() > TAILLE_MAX) {
            throw new RegleGestionException("Le document dépasse la taille maximale autorisée (5 Mo).");
        }
        String typeContenu = fichier.getContentType();
        if (typeContenu == null || !TYPES_AUTORISES.contains(typeContenu.toLowerCase())) {
            throw new RegleGestionException("Format non supporté (PDF, JPEG ou PNG uniquement).");
        }
        com.gestionscolaire.fichier.SignatureFichier.verifier(fichier, typeContenu);

        String extension = switch (typeContenu.toLowerCase()) {
            case "application/pdf" -> ".pdf";
            case "image/png" -> ".png";
            default -> ".jpg";
        };

        byte[] contenu;
        try {
            contenu = fichier.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible de lire le fichier envoyé", e);
        }

        String chemin = storageService.sauvegarder("sorties-eleves", UUID.randomUUID() + extension, contenu);
        sortie.setDocumentJustificatif(chemin);
        sortie.setNomFichierOriginal(com.gestionscolaire.fichier.DocumentRecu.nom(fichier));
        return sortieEleveRepository.save(sortie);
    }

    @Override
    @Transactional(readOnly = true)
    public SortieEleve findByEleve(UUID eleveId) {
        SortieEleve sortie = sortieEleveRepository.findByEleveId(eleveId)
                .orElseThrow(() -> new ResourceNotFoundException("Aucune sortie enregistrée pour l'élève " + eleveId));
        securityService.verifierMemeEtablissement(sortie.getEtablissementId());
        return sortie;
    }

    @Override
    @Transactional(readOnly = true)
    public SortieEleve findById(UUID id) {
        SortieEleve sortie = sortieEleveRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Sortie élève", id));
        securityService.verifierMemeEtablissement(sortie.getEtablissementId());
        return sortie;
    }
}
