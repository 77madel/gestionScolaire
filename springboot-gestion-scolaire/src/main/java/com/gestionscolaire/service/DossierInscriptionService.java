package com.gestionscolaire.service;

import com.gestionscolaire.dto.DossierDtos.CompteursDto;
import com.gestionscolaire.dto.DossierDtos.DossierDto;
import com.gestionscolaire.dto.DoublonDtos.RessemblanceDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.CarteEleve;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.StatutPreinscription;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.model.enums.TypePaiement;
import com.gestionscolaire.repository.EleveTuteurRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.PaiementScolariteRepository;
import com.gestionscolaire.repository.PreinscriptionRepository;
import com.gestionscolaire.security.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** File « Inscriptions à valider » : ce que la direction contrôle, et ce que sa décision déclenche (INS-15, INS-16, AUT-01). */
@Service
@RequiredArgsConstructor
@Transactional
public class DossierInscriptionService {

    private static final int PAR_PAGE = 20;
    private static final String FILE = "/ecole/inscriptions/a-valider";

    /** Onglets de l'écran. */
    public enum Etape {
        A_VALIDER(List.of(StatutDossier.EN_ATTENTE)), SECRETARIAT(List.of(StatutDossier.INCOMPLET, StatutDossier.A_CORRIGER)), PROVISOIRES(List.of(StatutDossier.PROVISOIRE)),
        REFUSES(List.of(StatutDossier.REJETE));

        private final List<StatutDossier> statuts;

        Etape(List<StatutDossier> statuts) {
            this.statuts = statuts;
        }
    }

    private final InscriptionRepository inscriptionRepository;
    private final EleveTuteurRepository lienRepository;
    private final PaiementScolariteRepository paiementRepository;
    private final PreinscriptionRepository preinscriptionRepository;
    private final InscriptionService inscriptionService;
    private final CarteEleveService carteEleveService;
    private final TuteurService tuteurService;
    private final DoublonEleveService doublonService;
    private final PiecesDossier pieces;
    private final ReglageInscriptionService reglageService;
    private final NotificationInterneService notifications;
    private final AuteurCourant auteur;

    // --- Lecture ---

    @Transactional(readOnly = true)
    public Page<DossierDto> lister(Etape etape, UUID classeId, int page) {
        Page<Inscription> trouvees = inscriptionRepository.parStatut(TenantContext.get(), etape.statuts, classeId, PageRequest.of(Math.max(page, 0), PAR_PAGE));
        Map<UUID, PiecesDossier.Etat> etats = pieces.etats(trouvees.getContent());
        DoublonEleveService.Registre registre = trouvees.isEmpty() ? null : doublonService.registre();
        int delai = reglageService.courant().getRappelValidationHeures();
        return trouvees.map(i -> presenter(i, etats.get(i.getId()), registre.chercher(i.getEleve()), delai));
    }

    @Transactional(readOnly = true)
    public DossierDto dossier(UUID id) {
        Inscription i = inscriptionService.findById(id);
        return presenter(i, pieces.etat(i), doublonService.registre().chercher(i.getEleve()), reglageService.courant().getRappelValidationHeures());
    }

    @Transactional(readOnly = true)
    public CompteursDto compteurs() {
        UUID ecole = TenantContext.get();
        return new CompteursDto(inscriptionRepository.countByEtablissementIdAndStatut(ecole, StatutDossier.EN_ATTENTE),
                inscriptionRepository.countByEtablissementIdAndStatut(ecole, StatutDossier.INCOMPLET) + inscriptionRepository.countByEtablissementIdAndStatut(ecole, StatutDossier.A_CORRIGER),
                inscriptionRepository.countByEtablissementIdAndStatut(ecole, StatutDossier.PROVISOIRE),
                inscriptionRepository.countByEtablissementIdAndStatutAndProvisoireJusquAuBefore(ecole, StatutDossier.PROVISOIRE, LocalDate.now()),
                preinscriptionRepository.countByEtablissementIdAndStatut(ecole, StatutPreinscription.DEPOSEE));
    }

    private DossierDto presenter(Inscription i, PiecesDossier.Etat etat, List<RessemblanceDto> doublons, int delaiHeures) {
        Eleve e = i.getEleve();
        Classe c = i.getClasse();
        Utilisateur saisiPar = i.getSaisiPar();
        boolean fraisPayes = paiementRepository.findByEleveIdAndAnneeScolaireId(e.getId(), i.getAnneeScolaire().getId()).stream()
                .anyMatch(p -> p.getType() == TypePaiement.FRAIS_INSCRIPTION && p.getStatut() != com.gestionscolaire.model.enums.StatutPaiement.IMPAYE && p.getMontant().signum() > 0);
        return new DossierDto(i.getId(), e.getId(), e.getMatricule(), e.getNom(), e.getPrenom(), e.getSexe(), e.getDateNaissance(), e.isNaissanceApproximative(),
                e.getPhoto() != null && !e.getPhoto().isBlank(), c.getId(), c.getNom(), inscriptionRepository.countByClasseIdAndEleveStatutScolariteNot(c.getId(), StatutScolarite.SORTI),
                c.getEffectifMax(), i.getAnneeScolaire().getLibelle(), i.getType(), i.getOrigine(), i.getEtablissementOrigine(), i.getCanalSaisie(), i.getStatut(), i.getMotifStatut(),
                i.getSoumisLe(), i.getStatut() == StatutDossier.EN_ATTENTE && i.getSoumisLe() != null && i.getSoumisLe().isBefore(LocalDateTime.now().minusHours(delaiHeures)),
                saisiPar == null ? null : saisiPar.getPrenom() + " " + saisiPar.getNom(), i.getProvisoireJusquAu(), i.getNombreRelances(), i.getDerniereRelanceLe(),
                etat.manquantes(), etat.aControler(), doublons, fraisPayes, !lienRepository.findByEleveIdOrderByTuteurPrincipalDescId(e.getId()).isEmpty());
    }

    // --- Décisions de la direction ---

    /** Dossier validé : carte, compte parent, et le secrétaire est prévenu. */
    public CarteEleve valider(UUID id) {
        List<String> reserves = reserves(inscriptionService.findById(id), null);
        Inscription inscription = inscriptionService.validerInscription(id);
        CarteEleve carte = admettre(inscription);
        auteur.tracer("VALIDATION_INSCRIPTION", "Inscription", id, null, nom(inscription) + (reserves.isEmpty() ? "" : " ; malgré : " + String.join(" ; ", reserves)));
        prevenir(inscription, "Inscription validée", "L'inscription de " + nom(inscription) + " est validée : la carte est prête.");
        return carte;
    }

    /** Validation en lot : un dossier qui demande un regard n'est jamais validé sans qu'on l'ouvre. */
    public void validerSansReserve(UUID id) {
        Inscription inscription = inscriptionService.findById(id);
        if (inscription.getStatut() != StatutDossier.EN_ATTENTE) {
            throw new RegleGestionException("ce dossier n'attend plus de validation");
        }
        List<String> reserves = reserves(inscription, doublonService.registre());
        if (!reserves.isEmpty()) {
            throw new RegleGestionException(String.join(" ; ", reserves));
        }
        valider(id);
    }

    /** registre : null pour ne pas chercher les doublons. */
    private List<String> reserves(Inscription i, DoublonEleveService.Registre registre) {
        List<String> reserves = new ArrayList<>();
        Collection<com.gestionscolaire.model.enums.TypePieceJustificative> manquantes = pieces.etat(i).manquantes();
        if (!manquantes.isEmpty()) {
            reserves.add("il manque : " + PiecesDossier.libelle(manquantes));
        }
        if (registre != null && !registre.chercher(i.getEleve()).isEmpty()) {
            reserves.add("un élève déjà enregistré lui ressemble");
        }
        if (registre != null && inscriptionRepository.countByClasseIdAndEleveStatutScolariteNot(i.getClasse().getId(), StatutScolarite.SORTI) > i.getClasse().getEffectifMax()) {
            reserves.add("la classe " + i.getClasse().getNom() + " est pleine");
        }
        return reserves;
    }

    public void accepterProvisoirement(UUID id, LocalDate jusquAu, String motif) {
        LocalDate fin = jusquAu != null ? jusquAu : LocalDate.now().plusDays(reglageService.courant().getDureeProvisoireJours());
        Inscription inscription = inscriptionService.accepterProvisoirement(id, fin, motif);
        admettre(inscription);
        String texte = nom(inscription) + " est accueilli(e) à titre provisoire jusqu'au " + fin.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")) + ".";
        auteur.tracer("INSCRIPTION_PROVISOIRE", "Inscription", id, null, texte);
        prevenir(inscription, "Accueil provisoire", texte);
    }

    private CarteEleve admettre(Inscription inscription) {
        tuteurService.ouvrirComptes(inscription.getEleve().getId());
        return carteEleveService.genererPourInscription(inscription);
    }

    public void demanderCorrection(UUID id, String motif) {
        Inscription inscription = inscriptionService.demanderCorrection(id, motif);
        auteur.tracer("INSCRIPTION_A_CORRIGER", "Inscription", id, null, nom(inscription) + " : " + inscription.getMotifStatut());
        prevenir(inscription, "Inscription à corriger", "Dossier de " + nom(inscription) + " : " + inscription.getMotifStatut());
    }

    public Inscription refuser(UUID id, String motif) {
        Inscription inscription = inscriptionService.rejeter(id, motif);
        carteEleveService.annulerActives(inscription.getEleve().getId(), inscription.getAnneeScolaire().getId());
        auteur.tracer("REFUS_INSCRIPTION", "Inscription", id, null, nom(inscription) + " : " + inscription.getMotifStatut());
        prevenir(inscription, "Inscription refusée", "Dossier de " + nom(inscription) + " refusé : " + inscription.getMotifStatut());
        return inscription;
    }

    private void prevenir(Inscription inscription, String titre, String message) {
        Utilisateur secretaire = inscription.getSaisiPar();
        if (secretaire != null && !secretaire.getId().equals(auteur.id())) {
            notifications.signaler(secretaire, titre, message, "/ecole/inscriptions/fiche/" + inscription.getId(), inscription.getId());
        }
    }

    // --- Attente ---

    /** Après une saisie ou un renvoi : un seul message par directeur, tenu à jour. */
    public void annoncerAttente() {
        long attente = inscriptionRepository.countByEtablissementIdAndStatut(TenantContext.get(), StatutDossier.EN_ATTENTE);
        if (attente > 0) {
            notifications.signalerALaDirection("Inscriptions à valider", attente == 1 ? "Un dossier attend votre validation." : attente + " dossiers attendent votre validation.", FILE);
        }
    }

    /** Rappel des dossiers restés sans réponse, une fois par attente, et des accueils provisoires terminés. */
    public void rappeler() {
        int delai = reglageService.courant().getRappelValidationHeures();
        List<Inscription> oubliees = inscriptionRepository.findByEtablissementIdAndStatutAndRappelValidationLeIsNullAndSoumisLeBefore(TenantContext.get(), StatutDossier.EN_ATTENTE,
                LocalDateTime.now().minusHours(delai));
        if (!oubliees.isEmpty()) {
            notifications.signalerALaDirection("Inscriptions en retard",
                    (oubliees.size() == 1 ? "Un dossier attend" : oubliees.size() + " dossiers attendent") + " votre validation depuis plus de " + delai + " heures.", FILE);
            oubliees.forEach(i -> i.setRappelValidationLe(LocalDateTime.now()));
        }
        long echus = inscriptionRepository.countByEtablissementIdAndStatutAndProvisoireJusquAuBefore(TenantContext.get(), StatutDossier.PROVISOIRE, LocalDate.now());
        if (echus > 0) {
            notifications.signalerALaDirection("Accueils provisoires terminés", (echus == 1 ? "Un accueil provisoire est arrivé" : echus + " accueils provisoires sont arrivés")
                    + " à sa fin : validez le dossier ou prolongez l'accueil.", FILE + "?etape=PROVISOIRES");
        }
    }

    private static String nom(Inscription i) {
        return i.getEleve().getPrenom() + " " + i.getEleve().getNom();
    }
}
