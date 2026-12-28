package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.ModeVersement;
import com.gestionscolaire.universite.model.PaiementMobile;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.Versement;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.PaiementMobileRepository;
import com.gestionscolaire.universite.repository.VersementRepository;
import com.gestionscolaire.universite.web.FinanceDtos.EtatRapprochement;
import com.gestionscolaire.universite.web.FinanceDtos.ImportMobileDto;
import com.gestionscolaire.universite.web.FinanceDtos.PaiementMobileDto;
import com.gestionscolaire.universite.web.FinanceDtos.RapprochementDto;
import com.gestionscolaire.universite.web.FinanceDtos.RecuMobileDto;
import com.gestionscolaire.universite.web.FinanceDtos.RejetDto;
import com.gestionscolaire.universite.web.FinanceDtos.VersementSaisieDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Compare le relevé de l'opérateur mobile aux reçus, par référence (EF-FIN-10, RG-FIN-08). */
@Service
@RequiredArgsConstructor
@Transactional
public class RapprochementService {

    private static final String REFERENCE = "Référence";
    private static final String MONTANT = "Montant";
    private static final String DATE = "Date";
    private static final String TELEPHONE = "Téléphone";
    private static final String MATRICULE = "Matricule";

    private final PaiementMobileRepository mobileRepository;
    private final VersementRepository versementRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final EleveRepository eleveRepository;
    private final PaiementService paiementService;
    private final CompteEtudiant compteEtudiant;
    private final AnneeUniversitaireService anneeService;
    private final VueFinance vue;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    public byte[] modele() {
        return ClasseurSimple.generer("Relevé mobile", List.of(REFERENCE, MONTANT, DATE, TELEPHONE, MATRICULE), List.of());
    }

    /** Une référence déjà importée est passée : le même relevé peut être envoyé deux fois. */
    public ImportMobileDto importer(MultipartFile fichier) {
        contexte.verrouiller("releves-mobiles");
        Map<String, PaiementMobile> connus = mobileRepository.findByEtablissementIdOrderByJourDescReference(TenantContext.get()).stream()
                .collect(Collectors.toMap(p -> PaiementService.cleReference(p.getReference()), Function.identity(), (a, b) -> a));
        List<RejetDto> rejets = new ArrayList<>();
        int nouvelles = 0;
        int deja = 0;
        for (LecteurClasseur.Ligne ligne : LecteurClasseur.lire(fichier, List.of(REFERENCE, MONTANT, DATE))) {
            try {
                PaiementMobile lu = lire(ligne);
                PaiementMobile connu = connus.get(PaiementService.cleReference(lu.getReference()));
                if (connu == null) {
                    connus.put(PaiementService.cleReference(lu.getReference()), mobileRepository.save(lu));
                    nouvelles++;
                } else if (connu.getMontant() == lu.getMontant()) {
                    deja++;
                } else {
                    rejets.add(new RejetDto(ligne.numero(), "La référence « " + lu.getReference() + " » est déjà connue pour " + VueFinance.montant(connu.getMontant()) + "."));
                }
            } catch (RegleGestionException e) {
                rejets.add(new RejetDto(ligne.numero(), e.getMessage()));
            }
        }
        mobileRepository.flush();
        contexte.tracer("IMPORT_RELEVE_MOBILE", "PaiementMobile", TenantContext.get(), null, nouvelles + " nouvelle(s) ligne(s), " + deja + " déjà connue(s), " + rejets.size() + " rejetée(s)");
        return new ImportMobileDto(nouvelles, deja, rejets);
    }

    private static PaiementMobile lire(LecteurClasseur.Ligne ligne) {
        String reference = ligne.obligatoire(REFERENCE);
        Integer montant = ligne.entier(MONTANT);
        LocalDate jour = ligne.date(DATE);
        String matricule = ligne.texte(MATRICULE);
        String telephone = ligne.texte(TELEPHONE);
        if (reference.length() > 80 || PaiementService.cleReference(reference).isEmpty()) {
            throw new RegleGestionException("La référence est illisible ou dépasse 80 caractères.");
        }
        if (montant == null || montant <= 0) {
            throw new RegleGestionException("Le montant doit être supérieur à zéro.");
        }
        if (jour == null || jour.isAfter(LocalDate.now())) {
            throw new RegleGestionException("La date manque ou se trouve dans le futur.");
        }
        return PaiementMobile.builder().reference(reference).montant(montant).jour(jour).telephone(telephone == null || telephone.length() > 30 ? null : telephone)
                .matricule(matricule == null || matricule.length() > 20 ? null : matricule).importeLe(LocalDateTime.now()).build();
    }

    /** L'état se calcule à chaque lecture : un reçu saisi ou annulé après l'import est pris en compte. */
    @Transactional(readOnly = true)
    public RapprochementDto rapprocher() {
        List<PaiementMobile> lignes = mobileRepository.findByEtablissementIdOrderByJourDescReference(TenantContext.get());
        List<Versement> recus = versementRepository.mobiles(TenantContext.get());
        Map<String, Versement> parReference = recus.stream().collect(Collectors.toMap(v -> PaiementService.cleReference(v.getReference()), Function.identity(), (a, b) -> a));
        Map<UUID, InscriptionUniversitaire> inscriptions = inscriptionRepository.findAllById(recus.stream().map(Versement::getInscriptionId).distinct().toList()).stream()
                .collect(Collectors.toMap(InscriptionUniversitaire::getId, Function.identity()));
        Map<UUID, Eleve> eleves = vue.eleves(inscriptions.values());
        Function<Versement, String> etudiant = v -> nom(eleves.get(inscriptions.get(v.getInscriptionId()).getEleveId()));
        Set<String> references = new HashSet<>();
        List<PaiementMobileDto> presentees = lignes.stream().map(p -> {
            String cle = PaiementService.cleReference(p.getReference());
            references.add(cle);
            Versement recu = parReference.get(cle);
            EtatRapprochement etat = recu != null ? recu.getMontant() == p.getMontant() ? EtatRapprochement.RAPPROCHE : EtatRapprochement.ECART
                    : p.getMotifEcart() != null ? EtatRapprochement.ECARTE : EtatRapprochement.A_ATTRIBUER;
            String nom = recu != null ? etudiant.apply(recu) : p.getMatricule() == null ? null : eleve(p.getMatricule()).map(RapprochementService::nom).orElse(null);
            return new PaiementMobileDto(p.getId(), p.getReference(), p.getMontant(), p.getJour(), p.getTelephone(), p.getMatricule(), etat, nom,
                    recu == null ? null : recu.getNumero(), recu == null ? null : recu.getMontant(), p.getMotifEcart());
        }).toList();
        LocalDate debut = lignes.stream().map(PaiementMobile::getJour).min(Comparator.naturalOrder()).orElse(null);
        LocalDate fin = lignes.stream().map(PaiementMobile::getJour).max(Comparator.naturalOrder()).orElse(null);
        List<RecuMobileDto> absents = debut == null ? List.of() : recus.stream()
                .filter(v -> !v.getDateOperation().isBefore(debut) && !v.getDateOperation().isAfter(fin) && !references.contains(PaiementService.cleReference(v.getReference())))
                .sorted(Comparator.comparing(Versement::getDateOperation).reversed())
                .map(v -> new RecuMobileDto(v.getNumero(), v.getReference(), v.getMontant(), v.getDateOperation(), etudiant.apply(v))).toList();
        return new RapprochementDto(presentees, absents);
    }

    /** Enregistre le paiement au compte de l'étudiant : sa dette la plus ancienne d'abord, le trop-perçu en avance. */
    public RapprochementDto attribuer(UUID id, String matricule) {
        encaisser(ligne(id), matricule);
        return rapprocher();
    }

    /** Encaisse d'un coup les lignes dont le relevé porte un matricule connu. */
    public RapprochementDto attribuerReconnus() {
        Set<UUID> pretes = rapprocher().lignes().stream().filter(l -> l.etat() == EtatRapprochement.A_ATTRIBUER && l.etudiant() != null).map(PaiementMobileDto::id)
                .collect(Collectors.toSet());
        if (pretes.isEmpty()) {
            throw new RegleGestionException("Aucune ligne à attribuer ne porte un matricule connu.");
        }
        mobileRepository.findAllById(pretes).stream().sorted(Comparator.comparing(PaiementMobile::getJour)).forEach(p -> encaisser(p, p.getMatricule()));
        return rapprocher();
    }

    private void encaisser(PaiementMobile p, String matricule) {
        if (p.getMotifEcart() != null) {
            throw new RegleGestionException("Cette ligne est écartée : reprenez-la d'abord.");
        }
        Eleve eleve = eleve(matricule).orElseThrow(() -> new RegleGestionException("Aucun étudiant ne porte le matricule " + matricule.trim() + "."));
        List<InscriptionUniversitaire> actives = inscriptionRepository.findByEleveId(eleve.getId()).stream().filter(i -> i.getStatut() != StatutInscription.ANNULEE)
                .sorted(Comparator.comparing(i -> anneeService.annee(i.getAnneeId()).getDateDebut())).toList();
        if (actives.isEmpty()) {
            throw new RegleGestionException("L'étudiant " + eleve.getMatricule() + " n'a aucune inscription.");
        }
        Map<UUID, CompteEtudiant.Etat> etats = compteEtudiant.etats(actives);
        InscriptionUniversitaire cible = actives.stream().filter(i -> etats.get(i.getId()).compte().reste() > 0).findFirst().orElse(actives.get(actives.size() - 1));
        paiementService.verser(cible.getId(), new VersementSaisieDto(p.getMontant(), ModeVersement.MOBILE_MONEY, p.getReference(), p.getJour(), true));
    }

    /** motif : null pour reprendre une ligne écartée. */
    public RapprochementDto ecarter(UUID id, String motif) {
        PaiementMobile p = ligne(id);
        p.setMotifEcart(AdmissionService.vide(motif));
        mobileRepository.saveAndFlush(p);
        contexte.tracer(motif == null ? "REPRISE_PAIEMENT_MOBILE" : "ECART_PAIEMENT_MOBILE", "PaiementMobile", id, null, p.getReference() + (motif == null ? "" : " ; " + motif.trim()));
        return rapprocher();
    }

    private PaiementMobile ligne(UUID id) {
        PaiementMobile p = mobileRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Paiement mobile", id));
        securityService.verifierMemeEtablissement(p.getEtablissementId());
        return p;
    }

    private Optional<Eleve> eleve(String matricule) {
        return eleveRepository.findByMatricule(matricule.trim()).filter(e -> Objects.equals(e.getEtablissementId(), TenantContext.get()));
    }

    private static String nom(Eleve e) {
        return e.getNom() + " " + e.getPrenom() + " (" + e.getMatricule() + ")";
    }
}
