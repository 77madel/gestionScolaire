package com.gestionscolaire.service.impl;

import org.springframework.data.domain.Pageable;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.service.CompteGenere;
import com.gestionscolaire.service.UtilisateurService;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.regles.Orthographe;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.ExtensionSecurite;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.EleveService;
import com.gestionscolaire.photo.ControlePhoto;
import com.gestionscolaire.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Year;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class EleveServiceImpl implements EleveService {

    private static final Set<String> TYPES_IMAGE_AUTORISES = Set.of("image/jpeg", "image/png");
    private static final long TAILLE_MAX_PHOTO = 3 * 1024 * 1024; // 3 Mo

    private final EleveRepository eleveRepository;
    private final StorageService storageService;
    private final ControlePhoto controlePhoto;
    private final SecurityService securityService;
    private final EnseignantRepository enseignantRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final EtablissementRepository etablissementRepository;
    private final UtilisateurService utilisateurService;
    private final ObjectProvider<ExtensionSecurite> extensionSecurite;

    @Override
    public Eleve create(Eleve eleve) {
        if (eleve.getMatricule() == null || eleve.getMatricule().isBlank()) {
            eleve.setMatricule(genererMatricule());
        }
        return eleveRepository.save(eleve);
    }

    @Override
    public Eleve create(Eleve eleve, String email) {
        if (email == null || email.isBlank()) {
            return create(eleve);
        }
        if (eleve.getMatricule() == null || eleve.getMatricule().isBlank()) {
            eleve.setMatricule(genererMatricule());
        }
        // Comme pour l'enseignant : le compte est créé sans envoyer l'e-mail, l'élève est enregistré,
        // et seulement ensuite les identifiants partent - un échec de l'enregistrement n'envoie rien.
        CompteGenere compte = creerCompteEleve(eleve, email.trim());
        eleve.setUtilisateur(compte.utilisateur());
        Eleve enregistre = eleveRepository.saveAndFlush(eleve);
        utilisateurService.envoyerIdentifiants(compte.utilisateur());
        return enregistre;
    }

    @Override
    public Eleve update(UUID id, Eleve eleve) {
        Eleve existant = findById(id);
        eleve.setId(id);
        // Ce que le formulaire ne porte pas ne change pas : la photo a son propre envoi, le statut du dossier suit l'inscription.
        eleve.setMatricule(existant.getMatricule());
        eleve.setPhoto(existant.getPhoto());
        eleve.setStatutDossier(existant.getStatutDossier());
        eleve.setNombreRedoublements(existant.getNombreRedoublements());
        eleve.setDateInscriptionInitiale(existant.getDateInscriptionInitiale());
        // Le formulaire n'envoie pas le compte de l'élève : sans ce report, chaque modification
        // de la fiche détachait l'élève de son compte de connexion.
        if (eleve.getUtilisateur() == null) {
            eleve.setUtilisateur(existant.getUtilisateur());
        }
        return eleveRepository.save(eleve);
    }

    @Override
    public Eleve update(UUID id, Eleve eleve, String email) {
        Eleve misAJour = update(id, eleve);
        if (email == null || email.isBlank()) {
            return misAJour;
        }
        Utilisateur compteExistant = misAJour.getUtilisateur();
        if (compteExistant != null) {
            if (!email.trim().equalsIgnoreCase(compteExistant.getEmail())) {
                compteExistant.setEmail(email.trim());
                utilisateurRepository.save(compteExistant);
            }
            return misAJour;
        }
        CompteGenere compte = creerCompteEleve(misAJour, email.trim());
        misAJour.setUtilisateur(compte.utilisateur());
        Eleve enregistre = eleveRepository.saveAndFlush(misAJour);
        utilisateurService.envoyerIdentifiants(compte.utilisateur());
        return enregistre;
    }

    /** Compte de connexion (rôle ELEVE), identifiant généré depuis le nom/prénom, mot de passe envoyé par e-mail. */
    private CompteGenere creerCompteEleve(Eleve eleve, String email) {
        Utilisateur compte = Utilisateur.builder()
                .nom(eleve.getNom())
                .prenom(eleve.getPrenom())
                .login(utilisateurService.genererLoginUnique(eleve.getPrenom(), eleve.getNom()))
                .email(email)
                .role(Role.ELEVE)
                .build();
        return utilisateurService.genererCompteSansEnvoi(compte);
    }

    @Override
    @Transactional(readOnly = true)
    public Eleve findById(UUID id) {
        Eleve eleve = eleveRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Élève", id));
        securityService.verifierMemeEtablissement(eleve.getEtablissementId());
        return eleve;
    }

    @Override
    @Transactional(readOnly = true)
    public Eleve findByMatricule(String matricule) {
        return eleveRepository.findByMatricule(matricule)
                .orElseThrow(() -> new ResourceNotFoundException("Aucun élève avec le matricule " + matricule));
    }

    @Override
    @Transactional(readOnly = true)
    public Eleve findByUtilisateurId(UUID utilisateurId) {
        return eleveRepository.findByUtilisateurId(utilisateurId)
                .orElseThrow(() -> new ResourceNotFoundException("Aucun dossier élève n'est lié à ce compte."));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Eleve> findAll() {
        return eleveRepository.findByEtablissementId(TenantContext.get());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Eleve> findByStatutScolarite(StatutScolarite statut) {
        return eleveRepository.findByEtablissementIdAndStatutScolarite(TenantContext.get(), statut);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Eleve> rechercherParNom(String motCle) {
        return eleveRepository.chercher(TenantContext.get(), Orthographe.sansAccents(motCle));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Eleve> rechercherParNom(String motCle, Pageable pageable) {
        return visibles(null, motCle, pageable).orElseGet(() -> eleveRepository.chercher(TenantContext.get(), Orthographe.sansAccents(motCle), pageable));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Eleve> findAll(Pageable pageable) {
        return visibles(null, null, pageable).orElseGet(() -> eleveRepository.findByEtablissementId(TenantContext.get(), pageable));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Eleve> findByStatutScolarite(StatutScolarite statut, Pageable pageable) {
        return visibles(statut, null, pageable).orElseGet(() -> eleveRepository.findByEtablissementIdAndStatutScolarite(TenantContext.get(), statut, pageable));
    }

    /** Vide pour un compte qui voit tous les élèves de l'établissement. */
    private Optional<Page<Eleve>> visibles(StatutScolarite statut, String motCle, Pageable pageable) {
        ExtensionSecurite extension = extensionSecurite.getIfAvailable();
        return extension == null ? Optional.empty() : extension.elevesVisibles(statut, motCle, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Eleve> findByEnseignantConnecte(Pageable pageable) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        Utilisateur utilisateur = utilisateurRepository.findByLogin(authentication.getName())
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable."));
        Enseignant enseignant = enseignantRepository.findByUtilisateurId(utilisateur.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Aucun profil enseignant n'est lié à ce compte."));
        Etablissement etablissement = etablissementRepository.findById(TenantContext.get())
                .orElseThrow(() -> new ResourceNotFoundException("Établissement introuvable."));
        if (etablissement.getAnneeScolaireActive() == null) {
            return Page.empty(pageable);
        }
        return eleveRepository.findParEnseignantAffecte(
                enseignant.getId(), etablissement.getAnneeScolaireActive().getId(), TenantContext.get(), pageable);
    }

    @Override
    public String genererMatricule() {
        String annee = String.valueOf(Year.now().getValue());
        eleveRepository.verrouillerMatricules();
        long sequence = eleveRepository.dernierNumero(annee);
        String candidat;
        do {
            candidat = annee + "-" + String.format("%05d", ++sequence);
        } while (eleveRepository.matriculeDejaDonne(candidat));
        return candidat;
    }

    @Override
    public Eleve uploaderPhoto(UUID id, MultipartFile fichier, boolean forcer) {
        Eleve eleve = findById(id);

        if (fichier == null || fichier.isEmpty()) {
            throw new RegleGestionException("Aucun fichier reçu.");
        }
        if (fichier.getSize() > TAILLE_MAX_PHOTO) {
            throw new RegleGestionException("La photo dépasse la taille maximale autorisée (3 Mo).");
        }
        String typeContenu = fichier.getContentType();
        if (typeContenu == null || !TYPES_IMAGE_AUTORISES.contains(typeContenu.toLowerCase())) {
            throw new RegleGestionException("Format de photo non supporté (JPEG ou PNG uniquement).");
        }
        com.gestionscolaire.fichier.SignatureFichier.verifier(fichier, typeContenu);

        String extension = "image/png".equals(typeContenu.toLowerCase()) ? ".png" : ".jpg";
        byte[] contenu;
        try {
            contenu = fichier.getBytes();
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException("Impossible de lire la photo envoyée", e);
        }

        if (!forcer) {
            contenu = controlePhoto.preparer(contenu);
            extension = ".jpg";
        }
        String ancienne = eleve.getPhoto(), chemin = storageService.sauvegarder("photos", id + extension, contenu);
        eleve.setPhoto(chemin);
        eleve = eleveRepository.save(eleve);
        if (ancienne != null && !ancienne.isBlank() && !ancienne.equals(chemin)) {
            storageService.effacer(ancienne);
        }
        return eleve;
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        eleveRepository.deleteById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Eleve> findSupprimes() {
        return eleveRepository.findSupprimes(TenantContext.get());
    }

    @Override
    public Eleve restaurer(UUID id) {
        if (eleveRepository.restaurer(id, TenantContext.get()) == 0) {
            throw new ResourceNotFoundException("Élève", id);
        }
        return findById(id);
    }
}
