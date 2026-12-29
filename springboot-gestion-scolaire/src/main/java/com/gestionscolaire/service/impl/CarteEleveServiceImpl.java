package com.gestionscolaire.service.impl;

import com.gestionscolaire.dto.ControleCarteDto;
import org.springframework.beans.factory.annotation.Value;
import java.nio.file.Files;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.CarteEleve;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.enums.StatutCarte;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.pdf.CartePdfGenerator;
import com.gestionscolaire.repository.CarteEleveRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.NiveauRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.CarteEleveService;
import com.gestionscolaire.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * La génération de la carte n'est jamais une action manuelle isolée : elle est
 * déclenchée uniquement lorsque l'inscription est VALIDÉE - cf. règle de gestion
 * "la carte n'est générée que si le dossier est complet et validé". Le PDF (avec
 * QR code) est généré et sauvegardé sur disque dans la foulée.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class CarteEleveServiceImpl implements CarteEleveService {

    private final CarteEleveRepository carteEleveRepository;
    private final EtablissementRepository etablissementRepository;
    private final NiveauRepository niveauRepository;
    private final InscriptionRepository inscriptionRepository;
    private final StorageService storageService;
    private final SecurityService securityService;
    private final com.gestionscolaire.regles.ReglesCycleResolver reglesCycleResolver;

    @Value("${app.frontend-url}")
    private String adresseDuSite;

    @Override
    public CarteEleve genererPourInscription(Inscription inscription) {
        if (!inscription.getStatut().estAdmis()) {
            throw new RegleGestionException(
                    "La carte ne peut être générée que pour un dossier d'inscription validé.");
        }

        Eleve eleve = inscription.getEleve();
        annulerActives(eleve.getId(), inscription.getAnneeScolaire().getId());
        List<CarteEleve> existantes = carteEleveRepository.findByEleveIdOrderByNumeroVersionDesc(eleve.getId());
        int prochaineVersion = existantes.isEmpty() ? 1 : existantes.get(0).getNumeroVersion() + 1;

        CarteEleve carte = CarteEleve.builder()
                .eleve(eleve)
                .anneeScolaire(inscription.getAnneeScolaire())
                .numeroVersion(prochaineVersion)
                .qrCodeValeur(UUID.randomUUID().toString().replace("-", ""))
                .dateEdition(LocalDate.now())
                .dateValidite(finDeValidite(inscription))
                .statut(StatutCarte.ACTIVE)
                .build();
        return dessiner(carteEleveRepository.save(carte), inscription.getClasse());
    }

    /** Un accueil provisoire donne une carte provisoire, à durée limitée. */
    private static LocalDate finDeValidite(Inscription inscription) {
        LocalDate finAnnee = inscription.getAnneeScolaire().getDateFin();
        LocalDate provisoire = inscription.getProvisoireJusquAu();
        return inscription.getStatut() == StatutDossier.PROVISOIRE && provisoire != null && (finAnnee == null || provisoire.isBefore(finAnnee)) ? provisoire : finAnnee;
    }

    /** Fait le PDF de la carte et le garde. */
    private CarteEleve dessiner(CarteEleve carte, Classe classe) {
        Eleve eleve = carte.getEleve();
        Etablissement etablissement = etablissementRepository.findById(TenantContext.get()).orElse(null);
        String cheminPhotoAbsolu = eleve.getPhoto() != null && !eleve.getPhoto().isBlank()
                ? storageService.resoudre(eleve.getPhoto()).toString()
                : null;
        String cheminLogoAbsolu = etablissement != null && etablissement.getLogo() != null && !etablissement.getLogo().isBlank()
                ? storageService.resoudre(etablissement.getLogo()).toString()
                : null;

        // Récupéré via une requête fraîche (et non via inscription.getClasse().getNiveau()) pour éviter
        // toute LazyInitializationException : la session qui a chargé l'inscription peut déjà être fermée.
        String nomClasse = classe != null ? classe.getNom() : null;
        com.gestionscolaire.model.Niveau niveau = classe != null && classe.getNiveau() != null
                ? niveauRepository.findById(classe.getNiveau().getId()).orElse(null)
                : null;
        String libelleNiveau = niveau != null ? niveau.getLibelle() : null;
        // Carte scolaire, de lycéen ou d'étudiant selon le cycle du niveau (étape 6).
        com.gestionscolaire.regles.ModeleCarte modele = reglesCycleResolver.pour(niveau).modeleCarte();

        byte[] pdf = CartePdfGenerator.generer(avecLien(carte), etablissement, nomClasse, libelleNiveau, cheminPhotoAbsolu, cheminLogoAbsolu, modele);
        String chemin = storageService.sauvegarder("cartes", carte.getId() + ".pdf", pdf);
        carte.setFichierPdf(chemin);

        return carteEleveRepository.save(carte);
    }

    /** Le QR code ouvre la page de contrôle ; seul le code, tiré au hasard, est gardé en base. */
    private CarteEleve avecLien(CarteEleve carte) {
        return CarteEleve.builder().id(carte.getId()).eleve(carte.getEleve()).anneeScolaire(carte.getAnneeScolaire())
                .numeroVersion(carte.getNumeroVersion()).qrCodeValeur(lien(carte)).dateEdition(carte.getDateEdition())
                .dateValidite(carte.getDateValidite()).statut(carte.getStatut()).build();
    }

    @Override
    public String lien(CarteEleve carte) {
        return adresseDuSite.replaceAll("/+$", "") + "/#/controle-carte/" + carte.getQrCodeValeur();
    }

    @Override
    public byte[] pdf(CarteEleve carte) {
        if (carte.getFichierPdf() == null || carte.getFichierPdf().isBlank() || !Files.exists(storageService.resoudre(carte.getFichierPdf()))) {
            carte = dessiner(carte, inscriptionRepository.findByEleveIdAndAnneeScolaireId(carte.getEleve().getId(), carte.getAnneeScolaire().getId())
                    .map(Inscription::getClasse).orElse(null));
        }
        return storageService.lire(carte.getFichierPdf());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean estValide(String code) {
        return carteEleveRepository.estValide(code);
    }

    @Override
    @Transactional(readOnly = true)
    public ControleCarteDto controler(String code) {
        CarteEleve carte = carteEleveRepository.findByQrCodeValeurAndEtablissementId(code, TenantContext.get())
                .orElseThrow(() -> new ResourceNotFoundException("Cette carte n'est pas reconnue dans votre établissement."));
        Eleve eleve = carte.getEleve();
        String classe = inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleve.getId(), carte.getAnneeScolaire().getId())
                .map(i -> i.getClasse().getNom()).orElse(null);
        return new ControleCarteDto(carteEleveRepository.estValide(code), eleve.getId(), eleve.getNom(), eleve.getPrenom(),
                eleve.getPhoto() != null && !eleve.getPhoto().isBlank(), classe, carte.getAnneeScolaire().getLibelle(), carte.getDateValidite());
    }

    @Override
    @Transactional(readOnly = true)
    public CarteEleve findById(UUID id) {
        CarteEleve carte = carteEleveRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Carte élève", id));
        securityService.verifierMemeEtablissement(carte.getEtablissementId());
        return carte;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CarteEleve> historique(UUID eleveId) {
        return carteEleveRepository.findByEleveIdOrderByNumeroVersionDesc(eleveId);
    }

    @Override
    @Transactional(readOnly = true)
    public CarteEleve dernierePourAnnee(UUID eleveId, UUID anneeScolaireId) {
        return carteEleveRepository.findByEleveIdAndAnneeScolaireIdAndStatut(eleveId, anneeScolaireId, StatutCarte.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Aucune carte active pour l'élève " + eleveId));
    }

    /** Réémet une carte perdue/abîmée : annule l'ancienne et génère une nouvelle version - cf. CRT-06. */
    @Override
    public CarteEleve dupliquer(UUID carteExistanteId) {
        CarteEleve ancienne = findById(carteExistanteId);
        Eleve eleve = ancienne.getEleve();

        Inscription inscription = inscriptionRepository
                .findByEleveIdAndAnneeScolaireId(eleve.getId(), ancienne.getAnneeScolaire().getId())
                .orElseThrow(() -> new RegleGestionException(
                        "Aucune inscription trouvée pour cet élève sur cette année scolaire : réémission impossible."));

        ancienne.setStatut(StatutCarte.ANNULEE);
        carteEleveRepository.save(ancienne);

        return genererPourInscription(inscription);
    }

    @Override
    public void annulerActives(UUID eleveId, UUID anneeScolaireId) {
        carteEleveRepository.findByEleveIdAndStatut(eleveId, StatutCarte.ACTIVE).stream().filter(c -> c.getAnneeScolaire().getId().equals(anneeScolaireId)).forEach(c -> {
            c.setStatut(StatutCarte.ANNULEE);
            carteEleveRepository.save(c);
        });
    }

    @Override
    public void annuler(UUID id) {
        CarteEleve carte = findById(id);
        carte.setStatut(StatutCarte.ANNULEE);
        carteEleveRepository.save(carte);
    }
}
