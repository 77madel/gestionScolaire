package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.LettreAvertissement;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.pdf.LettreAvertissementPdfGenerator;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.LettreAvertissementRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AbsenceService;
import com.gestionscolaire.service.LettreAvertissementService;
import com.gestionscolaire.service.LigneRecapitulatifAssiduite;
import com.gestionscolaire.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class LettreAvertissementServiceImpl implements LettreAvertissementService {

    private static final String MODELE_PAR_DEFAUT = """
            Madame, Monsieur,

            Nous vous informons que {eleve}, scolarisé(e) en {classe}, a été absent(e) {absencesNonJustifiees} fois et en retard {retardsNonJustifies} fois de façon non justifiée durant la période du {debut} au {fin}.

            Nous vous rappelons que l'assiduité est essentielle à la réussite scolaire de votre enfant. Nous vous demandons de veiller à la régularité de sa présence et de nous transmettre tout justificatif utile en cas d'absence.

            Nous restons à votre disposition pour tout échange à ce sujet.

            Cordialement,
            La direction de l'établissement.""";

    private final LettreAvertissementRepository lettreAvertissementRepository;
    private final EleveRepository eleveRepository;
    private final InscriptionRepository inscriptionRepository;
    private final EtablissementRepository etablissementRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final SecurityService securityService;
    private final AbsenceService absenceService;
    private final StorageService storageService;

    @Override
    @Transactional(readOnly = true)
    public String genererApercu(UUID eleveId, LocalDate debut, LocalDate fin) {
        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> new ResourceNotFoundException("Élève", eleveId));
        Etablissement etablissement = etablissementRepository.findById(TenantContext.get()).orElse(null);
        LigneRecapitulatifAssiduite recap = absenceService.genererRecapitulatifEleve(eleveId, debut, fin);
        Classe classe = classeDeEleve(eleveId, etablissement);

        String modele = etablissement != null && etablissement.getLettreAvertissementModele() != null
                && !etablissement.getLettreAvertissementModele().isBlank()
                ? etablissement.getLettreAvertissementModele() : MODELE_PAR_DEFAUT;

        return modele
                .replace("{eleve}", eleve.getPrenom() + " " + eleve.getNom())
                .replace("{classe}", classe != null ? classe.getNom() : "-")
                .replace("{absencesNonJustifiees}", String.valueOf(recap.absencesNonJustifiees()))
                .replace("{retardsNonJustifies}", String.valueOf(recap.retardsNonJustifies()))
                .replace("{debut}", debut.toString())
                .replace("{fin}", fin.toString());
    }

    @Override
    public LettreAvertissement generer(UUID eleveId, LocalDate debut, LocalDate fin, String contenu, UUID saisiParId) {
        if (contenu == null || contenu.isBlank()) {
            throw new RegleGestionException("Le contenu de la lettre est obligatoire.");
        }
        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> new ResourceNotFoundException("Élève", eleveId));
        Utilisateur saisiPar = utilisateurRepository.findById(saisiParId)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur", saisiParId));
        Etablissement etablissement = etablissementRepository.findById(TenantContext.get()).orElse(null);
        LigneRecapitulatifAssiduite recap = absenceService.genererRecapitulatifEleve(eleveId, debut, fin);
        Classe classe = classeDeEleve(eleveId, etablissement);

        byte[] pdf = LettreAvertissementPdfGenerator.generer(eleve, classe, debut, fin, contenu, etablissement);
        String chemin = storageService.sauvegarder("lettres-avertissement", UUID.randomUUID() + ".pdf", pdf);

        LettreAvertissement lettre = LettreAvertissement.builder()
                .eleve(eleve)
                .classe(classe)
                .dateDebut(debut)
                .dateFin(fin)
                .absencesNonJustifiees(recap.absencesNonJustifiees())
                .retardsNonJustifies(recap.retardsNonJustifies())
                .contenu(contenu)
                .cheminPdf(chemin)
                .saisiPar(saisiPar)
                .dateGeneration(LocalDateTime.now())
                .build();
        return lettreAvertissementRepository.save(lettre);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LettreAvertissement> findByEleve(UUID eleveId) {
        return lettreAvertissementRepository.findByEleveIdOrderByDateGenerationDesc(eleveId);
    }

    @Override
    @Transactional(readOnly = true)
    public LettreAvertissement findById(UUID id) {
        LettreAvertissement lettre = lettreAvertissementRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lettre d'avertissement", id));
        securityService.verifierMemeEtablissement(lettre.getEtablissementId());
        return lettre;
    }

    private Classe classeDeEleve(UUID eleveId, Etablissement etablissement) {
        if (etablissement == null || etablissement.getAnneeScolaireActive() == null) {
            return null;
        }
        return inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleveId, etablissement.getAnneeScolaireActive().getId())
                .map(i -> i.getClasse())
                .orElse(null);
    }
}
