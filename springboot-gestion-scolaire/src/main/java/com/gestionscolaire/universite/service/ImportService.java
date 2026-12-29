package com.gestionscolaire.universite.service;

import com.gestionscolaire.util.Telephone;
import com.gestionscolaire.service.ClasseurSimple;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.enums.Sexe;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.universite.model.Campagne;
import com.gestionscolaire.universite.model.Candidature;
import com.gestionscolaire.universite.model.ImportClasseur;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.LienGarant;
import com.gestionscolaire.universite.model.NatureEquivalence;
import com.gestionscolaire.universite.model.StatutCandidature;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.TypeImport;
import com.gestionscolaire.universite.repository.CandidaturePieceRepository;
import com.gestionscolaire.universite.repository.CandidatureRepository;
import com.gestionscolaire.universite.repository.EquivalenceRepository;
import com.gestionscolaire.universite.repository.GroupeMembreRepository;
import com.gestionscolaire.universite.repository.ImportClasseurRepository;
import com.gestionscolaire.universite.repository.InscriptionUeRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.RemiseRepository;
import com.gestionscolaire.universite.repository.VersementRepository;
import com.gestionscolaire.universite.service.LecteurClasseur.Ligne;
import com.gestionscolaire.universite.web.ImportDto.LigneDto;
import com.gestionscolaire.universite.web.ImportDto.LotDto;
import com.gestionscolaire.universite.web.ImportDto.RapportDto;
import com.gestionscolaire.universite.web.ScolariteDto.CandidatureSaisieDto;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Import de candidats et d'inscriptions depuis un classeur (EF-ADM-08, EF-INS-08, PR-08).
 * Chaque ligne passe par les mêmes services que la saisie à l'écran, dans sa propre transaction :
 * le contrôle fait tout le travail puis l'efface, la validation le garde. Les deux ne peuvent donc
 * pas appliquer des règles différentes.
 */
@Service
public class ImportService {

    private static final String NOM = "Nom";
    private static final String PRENOM = "Prénom";
    private static final String NAISSANCE = "Date de naissance";
    private static final String LIEU = "Lieu de naissance";
    private static final String SEXE = "Sexe";
    private static final String NATIONALITE = "Nationalité";
    private static final String ADRESSE = "Adresse";
    private static final String TELEPHONE = "Téléphone";
    private static final String NUMERO_DIPLOME = "Numéro du diplôme";
    private static final String MATRICULE = "Matricule";
    private static final String FORMATION = "Code formation";
    private static final String NIVEAU = "Année d'études";
    private static final String JUSTIFICATION = "Décision";

    private static final List<String> COLONNES_CANDIDATS = List.of(NOM, PRENOM, NAISSANCE, LIEU, SEXE, NATIONALITE, TELEPHONE,
            "E-mail", ADRESSE, "Diplôme", "Série", "Année du diplôme", "Mention", "Moyenne", NUMERO_DIPLOME,
            "Garant", "Lien du garant", "Téléphone du garant");
    private static final List<String> COLONNES_INSCRIPTIONS = List.of(MATRICULE, NOM, PRENOM, NAISSANCE, LIEU, SEXE, NATIONALITE, ADRESSE,
            FORMATION, NIVEAU, JUSTIFICATION);

    /** Titres de colonnes à montrer quand un champ de CandidatureSaisieDto est refusé. */
    private static final Map<String, String> COLONNES_PAR_CHAMP = Map.of("nom", NOM, "prenom", PRENOM, "lieuNaissance", LIEU,
            "telephone", TELEPHONE, "email", "E-mail", "adresse", ADRESSE, "diplomeMoyenne", "Moyenne", "diplome", "Diplôme",
            "diplomeSerie", "Série", "diplomeMention", "Mention");

    private final ImportClasseurRepository importRepository;
    private final CandidatureRepository candidatureRepository;
    private final CandidaturePieceRepository depotRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final InscriptionUeRepository inscriptionUeRepository;
    private final VersementRepository versementRepository;
    private final RemiseRepository remiseRepository;
    private final EquivalenceRepository equivalenceRepository;
    private final GroupeMembreRepository membreRepository;
    private final AdmissionService admissionService;
    private final InscriptionUniversitaireService inscriptionService;
    private final AnneeUniversitaireService anneeService;
    private final StructureService structureService;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;
    private final EntityManager entityManager;
    private final Validator validator;
    private final EleveRepository eleveRepository;
    private final TransactionTemplate transaction;

    @SuppressWarnings("java:S107") // injection : une dépendance par paramètre
    public ImportService(ImportClasseurRepository importRepository, CandidatureRepository candidatureRepository,
                         CandidaturePieceRepository depotRepository, InscriptionUniversitaireRepository inscriptionRepository,
                         InscriptionUeRepository inscriptionUeRepository, VersementRepository versementRepository, RemiseRepository remiseRepository, EquivalenceRepository equivalenceRepository,
                         GroupeMembreRepository membreRepository, AdmissionService admissionService,
                         InscriptionUniversitaireService inscriptionService, AnneeUniversitaireService anneeService,
                         StructureService structureService, SecurityService securityService, ContexteUniversite contexte,
                         EntityManager entityManager, Validator validator, EleveRepository eleveRepository, PlatformTransactionManager transactionManager) {
        this.importRepository = importRepository;
        this.candidatureRepository = candidatureRepository;
        this.depotRepository = depotRepository;
        this.inscriptionRepository = inscriptionRepository;
        this.inscriptionUeRepository = inscriptionUeRepository;
        this.versementRepository = versementRepository;
        this.remiseRepository = remiseRepository;
        this.equivalenceRepository = equivalenceRepository;
        this.membreRepository = membreRepository;
        this.admissionService = admissionService;
        this.inscriptionService = inscriptionService;
        this.anneeService = anneeService;
        this.structureService = structureService;
        this.securityService = securityService;
        this.contexte = contexte;
        this.entityManager = entityManager;
        this.validator = validator;
        this.eleveRepository = eleveRepository;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    // --- Modèles ---

    public byte[] modele(TypeImport type) {
        return type == TypeImport.CANDIDATS
                ? ClasseurSimple.generer("Candidats", COLONNES_CANDIDATS, List.of())
                : ClasseurSimple.generer("Inscriptions", COLONNES_INSCRIPTIONS, List.of());
    }

    // --- Lecture, contrôle, validation ---

    /** Crée des brouillons de candidature : les pièces restent à déposer avant l'envoi. */
    public RapportDto candidats(UUID campagneId, MultipartFile fichier, boolean valider) {
        Campagne campagne = admissionService.campagne(campagneId);
        admissionService.exigerPeriode(campagne);
        List<Ligne> lignes = LecteurClasseur.lire(fichier, List.of(NOM, PRENOM));
        ImportClasseur lot = ImportClasseur.builder().type(TypeImport.CANDIDATS).anneeId(campagne.getAnneeId())
                .campagneId(campagneId).build();
        Map<String, Integer> vues = new HashMap<>();
        return traiter(lot, fichier, lignes, valider, ligne -> {
            CandidatureSaisieDto dto = candidat(ligne);
            valider(dto);
            Reperes reperes = Reperes.de(dto);
            reperes.exigerNouveaux(vues);
            admissionService.importer(campagneId, dto, lot.getId());
            reperes.noter(vues, ligne);
        });
    }

    /** Réinscrit les étudiants dont le matricule est donné ; crée les autres, si l'agent est de la direction. */
    public RapportDto inscriptions(UUID anneeId, MultipartFile fichier, boolean valider) {
        anneeService.ouverte(anneeId);
        List<Ligne> lignes = LecteurClasseur.lire(fichier, List.of(MATRICULE, NOM, PRENOM, NAISSANCE, SEXE, FORMATION, NIVEAU, JUSTIFICATION));
        Perimetre perimetre = contexte.perimetre();
        Map<String, UUID> formations = structureService.formations().stream().filter(f -> !f.archivee() && perimetre.contient(f.id()))
                .collect(Collectors.toMap(f -> f.code().toLowerCase(), f -> f.id()));
        ImportClasseur lot = ImportClasseur.builder().type(TypeImport.INSCRIPTIONS).anneeId(anneeId).build();
        Map<String, Integer> vues = new HashMap<>();
        return traiter(lot, fichier, lignes, valider, ligne -> {
            String code = ligne.obligatoire(FORMATION);
            UUID formationId = formations.get(code.toLowerCase());
            if (formationId == null) {
                throw new RegleGestionException("Aucune formation ouverte ne porte le code « " + code + " ».");
            }
            String matricule = ligne.texte(MATRICULE);
            if (matricule != null) {
                eleveRepository.findByMatricule(matricule.trim()).ifPresent(contexte::exigerVisible);
            }
            InscriptionUniversitaireService.NouvelEtudiant etudiant = matricule == null ? etudiant(ligne) : null;
            Reperes reperes = etudiant == null ? Reperes.de("matricule:" + LecteurClasseur.cle(matricule) + formationId)
                    : Reperes.de("identite:" + LecteurClasseur.cle(etudiant.nom() + "|" + etudiant.prenom()) + etudiant.dateNaissance());
            reperes.exigerNouveaux(vues);
            Integer niveau = ligne.entier(NIVEAU);
            if (niveau == null) {
                throw new RegleGestionException("« " + NIVEAU + " » est vide.");
            }
            String justification = court(ligne.obligatoire(JUSTIFICATION), 500, JUSTIFICATION);
            inscriptionService.importer(new InscriptionUniversitaireService.LigneInscription(anneeId, formationId, niveau, justification,
                    matricule, ligne.texte(NOM), ligne.texte(PRENOM), etudiant), lot.getId());
            reperes.noter(vues, ligne);
        });
    }

    private RapportDto traiter(ImportClasseur lot, MultipartFile fichier, List<Ligne> lignes, boolean valider, Consumer<Ligne> ecriture) {
        if (valider) {
            String nom = Objects.requireNonNullElse(fichier.getOriginalFilename(), "classeur.xlsx").replaceAll("[\\p{Cntrl}\"\\\\/]", "_");
            lot.setFichier(nom.substring(Math.max(0, nom.length() - 200)));
            lot.setImporteParId(contexte.utilisateurId());
            lot.setImporteLe(LocalDateTime.now());
            transaction.executeWithoutResult(t -> importRepository.save(lot));
        }
        List<LigneDto> rapport = new ArrayList<>();
        for (Ligne ligne : lignes) {
            rapport.add(new LigneDto(ligne.numero(), libelle(ligne), traiter(ligne, valider, ecriture)));
        }
        int acceptees = (int) rapport.stream().filter(l -> l.motif() == null).count();
        if (valider) {
            transaction.executeWithoutResult(t -> clore(lot, acceptees));
        }
        return new RapportDto(valider && acceptees > 0 ? lot.getId() : null, acceptees, rapport.size() - acceptees, rapport);
    }

    /** Motif du rejet, ou null si la ligne est acceptée. */
    private String traiter(Ligne ligne, boolean valider, Consumer<Ligne> ecriture) {
        try {
            transaction.executeWithoutResult(t -> {
                ecriture.accept(ligne);
                entityManager.flush();
                if (!valider) {
                    t.setRollbackOnly();
                }
            });
            return null;
        } catch (RegleGestionException | ResourceNotFoundException e) {
            return e.getMessage();
        } catch (DataIntegrityViolationException | PersistenceException e) {
            return "Une valeur est refusée par la base de données : trop longue ou déjà utilisée.";
        }
    }

    private void clore(ImportClasseur lot, int acceptees) {
        if (acceptees == 0) {
            importRepository.deleteById(lot.getId());
            return;
        }
        ImportClasseur enregistre = importRepository.findById(lot.getId()).orElseThrow();
        enregistre.setLignes(acceptees);
        importRepository.save(enregistre);
        contexte.tracer("IMPORT_" + lot.getType(), "ImportClasseur", lot.getId(), null, lot.getFichier() + " : " + acceptees + " ligne(s)");
    }

    // --- Lots ---

    @Transactional(readOnly = true)
    public List<LotDto> lotsDeLaCampagne(UUID campagneId) {
        admissionService.campagne(campagneId);
        return importRepository.findByCampagneIdOrderByImporteLeDesc(campagneId).stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<LotDto> lotsDInscriptions(UUID anneeId) {
        anneeService.annee(anneeId);
        Perimetre perimetre = contexte.perimetre();
        return importRepository.findByAnneeIdAndTypeOrderByImporteLeDesc(anneeId, TypeImport.INSCRIPTIONS).stream()
                .filter(l -> !perimetre.limite() || !perimetre.inscriptions(inscriptionRepository.findByImportId(l.getId())).isEmpty()).map(this::toDto).toList();
    }

    /** Retire tout ce que l'import a créé, ou rien si un seul dossier a déjà servi. */
    @Transactional
    public void annuler(UUID id) {
        ImportClasseur lot = importRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Import", id));
        securityService.verifierMemeEtablissement(lot.getEtablissementId());
        anneeService.nonCloturee(lot.getAnneeId());
        if (lot.getType() == TypeImport.INSCRIPTIONS) {
            List<InscriptionUniversitaire> importees = inscriptionRepository.findByImportId(id);
            if (contexte.perimetre().inscriptions(importees).size() < importees.size()) {
                throw new RegleGestionException("Cet import a aussi inscrit des étudiants hors de votre périmètre : seule la direction peut l'annuler.");
            }
        }
        if (lot.getType() == TypeImport.CANDIDATS) {
            annulerCandidats(id);
        } else {
            annulerInscriptions(id);
        }
        importRepository.delete(lot);
        contexte.tracer("ANNULATION_IMPORT", "ImportClasseur", id, lot.getFichier() + " : " + lot.getLignes() + " ligne(s)", null);
    }

    private void annulerCandidats(UUID importId) {
        List<Candidature> candidatures = candidatureRepository.findByImportId(importId);
        refuserSiUtilises(candidatures.stream().filter(c -> c.getStatut() != StatutCandidature.BROUILLON
                || !depotRepository.findByCandidatureId(c.getId()).isEmpty()).map(Candidature::getNumero).toList());
        candidatureRepository.deleteAll(candidatures);
        candidatureRepository.flush();
    }

    private void annulerInscriptions(UUID importId) {
        List<InscriptionUniversitaire> inscriptions = inscriptionRepository.findByImportId(importId);
        refuserSiUtilises(inscriptions.stream().filter(this::aServi)
                .map(i -> inscriptionService.matricule(i.getEleveId())).toList());
        for (InscriptionUniversitaire i : inscriptions) {
            inscriptionUeRepository.deleteAll(inscriptionUeRepository.findByInscriptionId(i.getId()));
        }
        inscriptionUeRepository.flush();
        inscriptionRepository.deleteAll(inscriptions);
        inscriptionRepository.flush();
        List<UUID> crees = inscriptions.stream().filter(InscriptionUniversitaire::isEleveCree)
                .map(InscriptionUniversitaire::getEleveId).toList();
        if (!crees.isEmpty()) {
            // Effacement réel, et non la mise à la corbeille habituelle : ces dossiers n'ont jamais servi,
            // et leur matricule doit redevenir libre.
            try {
                entityManager.createNativeQuery("DELETE FROM eleve WHERE id IN (:ids)").setParameter("ids", crees).executeUpdate();
            } catch (PersistenceException e) {
                throw new RegleGestionException("Un étudiant créé par cet import est déjà utilisé ailleurs : annulez les inscriptions une par une.");
            }
        }
    }

    private boolean aServi(InscriptionUniversitaire i) {
        return i.getStatut() != StatutInscription.EN_ATTENTE || i.getDerogationMotif() != null || i.getPrerequisMotif() != null
                || equivalenceRepository.existsByInscriptionIdAndNature(i.getId(), NatureEquivalence.EQUIVALENCE)
                || versementRepository.existsByInscriptionId(i.getId()) || remiseRepository.existsByInscriptionId(i.getId())
                || !membreRepository.findByInscriptionId(i.getId()).isEmpty()
                || i.isEleveCree() && inscriptionRepository.findByEleveId(i.getEleveId()).size() > 1;
    }

    private static void refuserSiUtilises(List<String> references) {
        if (!references.isEmpty()) {
            throw new RegleGestionException("L'import ne s'annule plus : " + references.size() + " dossier(s) ont déjà avancé ("
                    + references.stream().limit(5).collect(Collectors.joining(", ")) + (references.size() > 5 ? "…" : "") + ").");
        }
    }

    // --- Lecture d'une ligne ---

    private static CandidatureSaisieDto candidat(Ligne l) {
        return new CandidatureSaisieDto(l.obligatoire(NOM), l.obligatoire(PRENOM), l.date(NAISSANCE), l.texte(LIEU), sexe(l),
                l.texte(NATIONALITE), l.texte(TELEPHONE), l.texte("E-mail"), l.texte(ADRESSE), l.texte("Garant"), lien(l),
                l.texte("Téléphone du garant"), l.texte("Diplôme"), l.texte(NUMERO_DIPLOME), l.texte("Série"),
                l.entier("Année du diplôme"), l.texte("Mention"), l.nombre("Moyenne"), null);
    }

    private static InscriptionUniversitaireService.NouvelEtudiant etudiant(Ligne l) {
        l.obligatoire(NAISSANCE);
        l.obligatoire(SEXE);
        String lieu = l.texte(LIEU);
        String adresse = l.texte(ADRESSE);
        String nationalite = l.texte(NATIONALITE);
        return new InscriptionUniversitaireService.NouvelEtudiant(court(l.obligatoire(NOM), 100, NOM),
                court(l.obligatoire(PRENOM), 100, PRENOM), l.date(NAISSANCE), lieu == null ? null : court(lieu, 100, LIEU), sexe(l),
                adresse == null ? null : court(adresse, 255, ADRESSE), nationalite == null ? null : court(nationalite, 60, NATIONALITE));
    }

    private static Sexe sexe(Ligne l) {
        String valeur = l.texte(SEXE);
        return switch (valeur == null ? "" : LecteurClasseur.cle(valeur)) {
            case "" -> null;
            case "f", "feminin", "femme" -> Sexe.F;
            case "m", "masculin", "homme" -> Sexe.M;
            default -> throw new RegleGestionException("« " + SEXE + " » : écrivez F ou M.");
        };
    }

    private static LienGarant lien(Ligne l) {
        String valeur = l.texte("Lien du garant");
        return switch (valeur == null ? "" : LecteurClasseur.cle(valeur)) {
            case "" -> null;
            case "pere" -> LienGarant.PERE;
            case "mere" -> LienGarant.MERE;
            case "tuteur", "tutrice", "tuteurlegal", "tutricelegale" -> LienGarant.TUTEUR_LEGAL;
            case "conjoint", "conjointe" -> LienGarant.CONJOINT;
            case "autre" -> LienGarant.AUTRE;
            default -> throw new RegleGestionException("« Lien du garant » : écrivez père, mère, tuteur, conjoint ou autre.");
        };
    }

    private void valider(CandidatureSaisieDto dto) {
        Set<ConstraintViolation<CandidatureSaisieDto>> erreurs = validator.validate(dto);
        if (!erreurs.isEmpty()) {
            throw new RegleGestionException(erreurs.stream().map(e -> "« " + COLONNES_PAR_CHAMP.getOrDefault(e.getPropertyPath().toString(), e.getPropertyPath().toString()) + " » " + e.getMessage()).sorted()
                    .collect(Collectors.joining(" ; ")));
        }
    }

    private static String court(String valeur, int max, String colonne) {
        if (valeur.length() > max) {
            throw new RegleGestionException("« " + colonne + " » dépasse " + max + " caractères.");
        }
        return valeur;
    }

    /**
     * Ce qui fait reconnaître une personne d'une ligne à l'autre. Le contrôle n'écrit rien : la base ne peut
     * pas y voir les doublons du classeur, il faut donc appliquer ici la règle de AdmissionService.doublons.
     */
    private record Reperes(List<String> cherches, List<String> notes) {

        static Reperes de(String repere) {
            return new Reperes(List.of(repere), List.of(repere));
        }

        static Reperes de(CandidatureSaisieDto dto) {
            String nom = LecteurClasseur.cle(dto.nom()) + "|" + LecteurClasseur.cle(dto.prenom());
            List<String> cherches = new ArrayList<>(List.of("sansDate:" + nom));
            List<String> notes = new ArrayList<>(List.of("nom:" + nom));
            // Le même nom sans date de naissance peut être n'importe lequel de ses homonymes.
            cherches.add(dto.dateNaissance() == null ? "nom:" + nom : "identite:" + nom + dto.dateNaissance());
            notes.add(dto.dateNaissance() == null ? "sansDate:" + nom : "identite:" + nom + dto.dateNaissance());
            for (String partage : new String[]{Telephone.normaliser(dto.telephone()), dto.diplomeNumero()}) {
                if (partage != null) {
                    cherches.add("valeur:" + partage.toLowerCase());
                    notes.add("valeur:" + partage.toLowerCase());
                }
            }
            return new Reperes(cherches, notes);
        }

        void exigerNouveaux(Map<String, Integer> vues) {
            cherches.stream().map(vues::get).filter(Objects::nonNull).findFirst().ifPresent(autre -> {
                throw new RegleGestionException("Même identité, même téléphone ou même diplôme qu'à la ligne " + autre
                        + " : s'il s'agit d'une autre personne, saisissez-la à l'écran.");
            });
        }

        void noter(Map<String, Integer> vues, Ligne ligne) {
            notes.forEach(n -> vues.putIfAbsent(n, ligne.numero()));
        }
    }

    private static String libelle(Ligne l) {
        return String.join(" ", Stream.of(l.texte(MATRICULE), l.texte(PRENOM), l.texte(NOM)).filter(Objects::nonNull).toList());
    }

    private LotDto toDto(ImportClasseur i) {
        return new LotDto(i.getId(), i.getType(), i.getFichier(), i.getLignes(), contexte.nomComplet(i.getImporteParId()), i.getImporteLe());
    }
}
