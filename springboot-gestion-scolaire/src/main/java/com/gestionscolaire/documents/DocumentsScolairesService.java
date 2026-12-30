package com.gestionscolaire.documents;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.dto.DocumentsDtos.AnnulationDocumentDto;
import com.gestionscolaire.dto.DocumentsDtos.DemandeDocumentDto;
import com.gestionscolaire.dto.DocumentsDtos.DocumentDto;
import com.gestionscolaire.dto.DocumentsDtos.DocumentPublicDto;
import com.gestionscolaire.dto.DocumentsDtos.ModeleSaisieDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.frais.Francs;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Bulletin;
import com.gestionscolaire.model.BulletinMatiere;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.DocumentEmis;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.ReglageDocument;
import com.gestionscolaire.model.SortieEleve;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.MotifSortie;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.model.enums.Sexe;
import com.gestionscolaire.model.enums.StatutBulletin;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.model.enums.TypeDocumentScolaire;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.repository.BulletinMatiereRepository;
import com.gestionscolaire.repository.BulletinRepository;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.DocumentEmisRepository;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.SortieEleveRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.storage.StorageService;
import com.gestionscolaire.regles.Orthographe;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/** Délivre les documents en un geste, avec un numéro et un QR code ; le registre garde ce qui a été imprimé (DOC-01, DOC-02). */
@Service
@RequiredArgsConstructor
@Transactional
public class DocumentsScolairesService {

    private final DocumentEmisRepository repository;
    private final ReglagesDocumentsService reglages;
    private final EtablissementRepository etablissementRepository;
    private final EleveRepository eleveRepository;
    private final ClasseRepository classeRepository;
    private final AnneeScolaireRepository anneeRepository;
    private final InscriptionRepository inscriptionRepository;
    private final SortieEleveRepository sortieRepository;
    private final BulletinRepository bulletinRepository;
    private final BulletinMatiereRepository ligneRepository;
    private final StorageService fichiers;
    private final AuteurCourant auteur;
    private final ObjectMapper json;

    @Value("${app.frontend-url}")
    private String adresseDuSite;

    /** Nom du fichier et son contenu. */
    public record Fichier(String nom, byte[] contenu) {
    }

    /** Ce qu'un type de document ajoute au texte : des valeurs, et un tableau s'il en a un. */
    private record Donnees(Map<String, String> valeurs, List<String> colonnes, List<List<String>> lignes) {
    }

    public DocumentDto delivrer(DemandeDocumentDto dto) {
        AnneeScolaire annee = anneeRepository.findById(dto.anneeScolaireId()).orElseThrow(() -> new ResourceNotFoundException("Année scolaire", dto.anneeScolaireId()));
        Classe classe = null;
        Eleve eleve = null;
        Donnees donnees;
        if (dto.type() == TypeDocumentScolaire.LISTE_CLASSE) {
            if (dto.classeId() == null) {
                throw new RegleGestionException("Choisissez la classe.");
            }
            classe = classeRepository.findById(dto.classeId()).filter(c -> c.getAnneeScolaire().getId().equals(annee.getId())).orElseThrow(() -> new ResourceNotFoundException("Classe", dto.classeId()));
            donnees = liste(classe);
        } else {
            if (dto.eleveId() == null) {
                throw new RegleGestionException("Choisissez l'élève.");
            }
            eleve = eleveRepository.findById(dto.eleveId()).orElseThrow(() -> new ResourceNotFoundException("Élève", dto.eleveId()));
            Inscription inscription = inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleve.getId(), annee.getId()).filter(i -> i.getStatut().estAdmis())
                    .orElseThrow(() -> new RegleGestionException("Cet élève n'a pas d'inscription validée en " + annee.getLibelle() + "."));
            classe = inscription.getClasse();
            donnees = eleve(dto.type(), eleve, inscription);
        }
        ModelesDepart.Modele modele = reglages.modele(dto.type());
        ContenuDocument contenu = contenu(modele.titre(), modele.texte(), donnees, annee.getLibelle());
        int an = LocalDate.now().getYear();
        String prefixe = dto.type().getPrefixe();
        DocumentEmis emis = repository.save(DocumentEmis.builder().type(dto.type()).numero(prefixe + "-" + an + "-" + String.format("%05d", repository.numeroSuivant(TenantContext.get(), prefixe, an)))
                .codeVerification(UUID.randomUUID().toString().replace("-", "")).eleveId(eleve == null ? null : eleve.getId()).classeId(classe.getId()).anneeScolaireId(annee.getId())
                .objet(eleve == null ? classe.getNom() : eleve.getPrenom() + " " + eleve.getNom()).contenu(ecrire(contenu)).emisLe(LocalDateTime.now()).emisPar(auteur.utilisateur()).build());
        auteur.tracer("DOCUMENT_DELIVRE", "DocumentEmis", emis.getId(), null, emis.getNumero() + ", " + emis.getObjet());
        return presenter(emis);
    }

    /** Le premier tirage est l'original ; les suivants portent « DUPLICATA », et ceux des familles « COPIE ». */
    public Fichier pdf(UUID id, boolean parLaFamille) {
        DocumentEmis d = trouver(id);
        String mention = d.getAnnuleLe() != null ? "ANNULÉ LE " + Francs.DATE.format(d.getAnnuleLe()) + " : ce document n'a plus de valeur" : parLaFamille ? "COPIE" : d.getImpressions() > 0 ? "DUPLICATA" : null;
        if (!parLaFamille) {
            d.setImpressions(d.getImpressions() + 1);
        }
        return new Fichier(d.getNumero() + ".pdf", imprimer(lire(d.getContenu()), d.getNumero(), mention, adresseDuSite.replaceAll("/+$", "") + "/#/verifier-document/" + d.getCodeVerification()));
    }

    public DocumentDto annuler(UUID id, AnnulationDocumentDto dto) {
        DocumentEmis d = trouver(id);
        if (d.getAnnuleLe() != null) {
            throw new RegleGestionException("Ce document est déjà annulé.");
        }
        d.setAnnuleLe(LocalDateTime.now());
        d.setAnnulePar(auteur.utilisateur());
        d.setAnnuleMotif(dto.motif().trim());
        auteur.tracer("DOCUMENT_ANNULE", "DocumentEmis", id, d.getNumero(), dto.motif().trim());
        return presenter(d);
    }

    @Transactional(readOnly = true)
    public Page<DocumentDto> registre(String mot, TypeDocumentScolaire type, Pageable page) {
        return repository.chercher(TenantContext.get(), type, mot == null ? "" : mot.trim().toUpperCase(), page).map(DocumentsScolairesService::presenter);
    }

    @Transactional(readOnly = true)
    public List<DocumentDto> deLEleve(UUID eleveId) {
        eleveRepository.findById(eleveId).orElseThrow(() -> new ResourceNotFoundException("Élève", eleveId));
        return repository.findByEleveIdOrderByEmisLeDesc(eleveId).stream().map(DocumentsScolairesService::presenter).toList();
    }

    /** Documents que la famille peut télécharger : ni annulés, ni cachés par l'école. */
    @Transactional(readOnly = true)
    public List<DocumentDto> pourLaFamille(UUID eleveId) {
        return !reglages.courant().isVisibleFamilles() ? List.of() : deLEleve(eleveId).stream().filter(d -> d.annuleLe() == null)
                .map(d -> new DocumentDto(d.id(), d.type(), d.libelle(), d.numero(), d.objet(), d.eleveId(), d.emisLe(), null, 0, null, null, null)).toList();
    }

    public Fichier copie(UUID eleveId, UUID id) {
        if (pourLaFamille(eleveId).stream().noneMatch(d -> d.id().equals(id))) {
            throw new ResourceNotFoundException("Document", id);
        }
        return pdf(id, true);
    }

    @Transactional(readOnly = true)
    public DocumentPublicDto verifier(String code) {
        Optional<Bulletin> bulletin = bulletinRepository.findByCodeVerification(code);
        if (bulletin.isPresent()) {
            return verifier(bulletin.get());
        }
        DocumentEmis d = repository.findByCodeVerification(code).orElseThrow(() -> new ResourceNotFoundException("Ce document n'existe pas."));
        String ecole = etablissementRepository.findById(d.getEtablissementId()).map(Etablissement::getNom).orElse("");
        return new DocumentPublicDto(ecole, d.getType().getLibelle(), d.getNumero(), d.getEleveId() == null ? "Classe " + d.getObjet() : reduit(d), d.getEmisLe().toLocalDate(),
                d.getAnnuleLe() == null ? null : d.getAnnuleLe().toLocalDate());
    }

    /** Avec la moyenne et le rang : c'est ce qu'un faux bulletin changerait (NOT-17). Une version remplacée n'a plus de valeur. */
    private DocumentPublicDto verifier(Bulletin b) {
        Bulletin nouveau = b.getStatut() == StatutBulletin.PUBLIE ? null : bulletinRepository.publie(b.getEleve().getId(), b.getPeriode().getId()).orElse(null);
        return new DocumentPublicDto(etablissementRepository.findById(b.getEtablissementId()).map(Etablissement::getNom).orElse(""), "Bulletin, " + b.getPeriode().getLibelle() + " " + b.getPeriode().getAnneeScolaire().getLibelle(),
                "version " + b.getVersion(), b.getEleve().getPrenom() + " " + b.getEleve().getNom().charAt(0) + ". (moyenne " + nombre(b.getMoyenneGenerale()) + (b.getRang() == null ? "" : ", rang " + b.getRang()) + ")",
                b.getPublieLe().toLocalDate(), nouveau == null ? null : nouveau.getPublieLe().toLocalDate());
    }

    private String reduit(DocumentEmis d) {
        return eleveRepository.findById(d.getEleveId()).map(e -> e.getPrenom() + " " + e.getNom().charAt(0) + ".").orElse("");
    }

    /** Le modèle tel qu'il serait imprimé, avec un élève imaginaire. */
    @Transactional(readOnly = true)
    public Fichier apercu(TypeDocumentScolaire type, ModeleSaisieDto dto) {
        ModelesDepart.verifier(type, dto.titre() + dto.texte());
        Map<String, String> valeurs = new HashMap<>(Map.ofEntries(Map.entry("nom", "Traoré"), Map.entry("prenom", "Aminata"), Map.entry("naissance", "le 05/01/2013 à Ségou"),
                Map.entry("filiation", ", fille de Moussa Traoré et de Fanta Diallo"), Map.entry("e", "e"), Map.entry("matricule", "2026-00001"), Map.entry("matricule_officiel", "ML-0001"),
                Map.entry("classe", "7e A"), Map.entry("niveau", "7e année"), Map.entry("inscrit", "est inscrite"), Map.entry("date_inscription", "01/10/2026"), Map.entry("date_sortie", "15/02/2027"),
                Map.entry("effectif", "2"), Map.entry("filles", "1"), Map.entry("professeur", "Moussa Diarra")));
        Donnees donnees = switch (type) {
            case RELEVE_NOTES -> new Donnees(valeurs, List.of("Matière", "Coef.", "1er trimestre"), List.of(List.of("Mathématiques", "4", "14"), List.of("Français", "3", "12,5"), List.of("Moyenne générale", "", "13,36")));
            case LISTE_CLASSE -> new Donnees(valeurs, COLONNES_LISTE, List.of(List.of("1", "2026-00002", "Keïta", "Ali", "M", "12/03/2013"), List.of("2", "2026-00001", "Traoré", "Aminata", "F", "05/01/2013")));
            default -> new Donnees(valeurs, List.of(), List.of());
        };
        return new Fichier("apercu.pdf", imprimer(contenu(dto.titre(), dto.texte(), donnees, "2026-2027"), type.getPrefixe() + "-0000-00000", "APERÇU : ce document n'a pas de valeur", null));
    }

    // --- Contenu ---

    private static final List<String> COLONNES_LISTE = List.of("N°", "Matricule", "Nom", "Prénom", "Sexe", "Né(e) le");

    private Donnees liste(Classe classe) {
        List<Eleve> eleves = inscriptionRepository.findAdmis(classe.getId(), TenantContext.get()).stream().map(Inscription::getEleve).filter(e -> e.getStatutScolarite() != StatutScolarite.SORTI)
                .sorted(Comparator.comparing((Eleve e) -> Orthographe.sansAccents(e.getNom())).thenComparing(e -> Orthographe.sansAccents(e.getPrenom()))).toList();
        if (eleves.isEmpty()) {
            throw new RegleGestionException("Cette classe n'a pas encore d'élève.");
        }
        Map<String, String> valeurs = new HashMap<>(Map.of("classe", classe.getNom(), "niveau", classe.getNiveau().getLibelle(), "effectif", String.valueOf(eleves.size()),
                "filles", String.valueOf(eleves.stream().filter(e -> e.getSexe() == Sexe.F).count()),
                "professeur", classe.getProfesseurPrincipal() == null ? "non désigné" : classe.getProfesseurPrincipal().getPrenom() + " " + classe.getProfesseurPrincipal().getNom()));
        List<List<String>> lignes = new ArrayList<>();
        for (Eleve e : eleves) {
            lignes.add(List.of(String.valueOf(lignes.size() + 1), e.getMatricule(), e.getNom(), e.getPrenom(), e.getSexe().name(), neLe(e)));
        }
        return new Donnees(valeurs, COLONNES_LISTE, lignes);
    }

    private Donnees eleve(TypeDocumentScolaire type, Eleve e, Inscription i) {
        boolean sorti = e.getStatutScolarite() == StatutScolarite.SORTI;
        String accord = e.getSexe() == Sexe.F ? "e" : "";
        Map<String, String> valeurs = new HashMap<>();
        valeurs.put("nom", e.getNom());
        valeurs.put("prenom", e.getPrenom());
        valeurs.put("e", accord);
        valeurs.put("naissance", (e.isNaissanceApproximative() ? "vers " + e.getDateNaissance().getYear() : "le " + neLe(e)) + (vide(e.getLieuNaissance()) ? "" : " à " + e.getLieuNaissance()));
        List<String> parents = java.util.stream.Stream.of(e.getNomPere(), e.getNomMere()).filter(p -> !vide(p)).toList();
        valeurs.put("filiation", parents.isEmpty() ? "" : (e.getSexe() == Sexe.F ? ", fille de " : ", fils de ") + String.join(" et de ", parents));
        valeurs.put("matricule", e.getMatricule());
        valeurs.put("matricule_officiel", vide(e.getMatriculeOfficiel()) ? "-" : e.getMatriculeOfficiel());
        valeurs.put("classe", i.getClasse().getNom());
        valeurs.put("niveau", i.getClasse().getNiveau().getLibelle());
        boolean encore = !sorti && !LocalDate.now().isAfter(i.getAnneeScolaire().getDateFin());
        valeurs.put("inscrit", (encore ? "est inscrit" : "a été inscrit") + accord);
        valeurs.put("date_inscription", Francs.DATE.format(i.getDateInscription()));
        if (type == TypeDocumentScolaire.CERTIFICAT_TRANSFERT) {
            SortieEleve sortie = sortieRepository.findByEleveId(e.getId()).filter(s -> s.getMotif() == MotifSortie.TRANSFERT)
                    .orElseThrow(() -> new RegleGestionException("Enregistrez d'abord le départ de l'élève, avec le motif « transfert »."));
            valeurs.put("date_sortie", Francs.DATE.format(sortie.getDateSortie()));
        }
        if (type == TypeDocumentScolaire.ATTESTATION_FREQUENTATION && !encore) {
            throw new RegleGestionException("Cet élève ne suit plus les cours. Délivrez plutôt un certificat de scolarité.");
        }
        return type == TypeDocumentScolaire.RELEVE_NOTES ? releve(valeurs, e, i.getAnneeScolaire()) : new Donnees(valeurs, List.of(), List.of());
    }

    /** Une colonne par période publiée, d'après les bulletins. */
    private Donnees releve(Map<String, String> valeurs, Eleve e, AnneeScolaire annee) {
        List<Bulletin> bulletins = bulletinRepository.publiesDeLAnnee(e.getId(), annee.getId());
        if (bulletins.isEmpty()) {
            throw new RegleGestionException("Aucun bulletin n'est publié pour cet élève en " + annee.getLibelle() + ".");
        }
        Utilisateur moi = auteur.utilisateur();
        if (bulletins.stream().anyMatch(b -> !b.estRemis()) && (moi == null || moi.getRole() != Role.ADMINISTRATEUR)) {
            throw new RegleGestionException("Ce relevé se délivre à la direction.");
        }
        Map<String, List<String>> matieres = new java.util.TreeMap<>(Comparator.comparing((String m) -> Orthographe.sansAccents(m)).thenComparing(Comparator.naturalOrder()));
        for (int b = 0; b < bulletins.size(); b++) {
            for (BulletinMatiere l : ligneRepository.findByBulletinId(bulletins.get(b).getId())) {
                List<String> ligne = matieres.computeIfAbsent(l.getMatiere().getLibelle(), k -> {
                    List<String> neuve = new ArrayList<>(List.of(k, nombre(l.getCoefficient())));
                    bulletins.forEach(x -> neuve.add("-"));
                    return neuve;
                });
                ligne.set(2 + b, nombre(l.getMoyenneMatiere()));
            }
        }
        List<String> colonnes = new ArrayList<>(List.of("Matière", "Coef.")), moyennes = new ArrayList<>(List.of("Moyenne générale", "")), rangs = new ArrayList<>(List.of("Rang", ""));
        for (Bulletin b : bulletins) {
            colonnes.add(b.getPeriode().getLibelle());
            moyennes.add(nombre(b.getMoyenneGenerale()));
            rangs.add(b.getRang() == null ? "-" : String.valueOf(b.getRang()));
        }
        List<List<String>> lignes = new ArrayList<>(matieres.values());
        lignes.add(moyennes);
        if (etablissement().isBulletinAfficherRang()) {
            lignes.add(rangs);
        }
        return new Donnees(valeurs, colonnes, lignes);
    }

    private ContenuDocument contenu(String titre, String texte, Donnees d, String annee) {
        Etablissement ecole = etablissement();
        ReglageDocument r = reglages.courant();
        String ville = vide(r.getVille()) ? "" : r.getVille(), jour = Francs.DATE.format(LocalDate.now());
        Map<String, String> valeurs = new LinkedHashMap<>(d.valeurs());
        valeurs.put("annee", annee);
        valeurs.put("etablissement", ecole.getNom());
        valeurs.put("ville", ville);
        valeurs.put("date", jour);
        String adresse = java.util.stream.Stream.of(ecole.getAdresse(), ecole.getTelephone(), ecole.getEmail()).filter(x -> !vide(x)).collect(Collectors.joining(", "));
        return new ContenuDocument(ecole.getNom(), adresse, vide(r.getEnTete()) ? List.of() : r.getEnTete().lines().toList(), ModelesDepart.remplir(titre, valeurs), ModelesDepart.remplir(texte, valeurs).lines().toList(),
                d.colonnes(), d.lignes(), ville.isEmpty() ? "Le " + jour : "Fait à " + ville + ", le " + jour, vide(r.getSignataire()) ? "" : r.getSignataire(),
                vide(r.getFonctionSignataire()) ? "La direction" : r.getFonctionSignataire());
    }

    private byte[] imprimer(ContenuDocument contenu, String numero, String mention, String adresse) {
        ReglageDocument r = reglages.courant();
        return DocumentScolairePdf.generer(contenu, numero, mention, adresse, new DocumentScolairePdf.Images(logo(), r.getSignature(), r.getCachet()));
    }

    /** Sans logo lisible, le document sort quand même. */
    private byte[] logo() {
        String chemin = etablissement().getLogo();
        try {
            return vide(chemin) ? null : fichiers.lire(chemin);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private Etablissement etablissement() {
        return etablissementRepository.findById(TenantContext.get()).orElseThrow();
    }

    private DocumentEmis trouver(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Document", id));
    }

    private static String neLe(Eleve e) {
        return e.isNaissanceApproximative() ? "vers " + e.getDateNaissance().getYear() : Francs.DATE.format(e.getDateNaissance());
    }

    static String nombre(BigDecimal n) {
        return n == null ? "-" : n.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString().replace('.', ',');
    }

    private static boolean vide(String s) {
        return s == null || s.isBlank();
    }

    private String ecrire(ContenuDocument contenu) {
        try {
            return json.writeValueAsString(contenu);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private ContenuDocument lire(String contenu) {
        try {
            return json.readValue(contenu, ContenuDocument.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    static DocumentDto presenter(DocumentEmis d) {
        return new DocumentDto(d.getId(), d.getType(), d.getType().getLibelle(), d.getNumero(), d.getObjet(), d.getEleveId(), d.getEmisLe(), nom(d.getEmisPar()), d.getImpressions(), d.getAnnuleLe(),
                nom(d.getAnnulePar()), d.getAnnuleMotif());
    }

    private static String nom(Utilisateur u) {
        return u == null ? null : u.getPrenom() + " " + u.getNom();
    }
}
