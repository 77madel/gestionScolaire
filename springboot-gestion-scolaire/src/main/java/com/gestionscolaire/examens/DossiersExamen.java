package com.gestionscolaire.examens;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.dto.ExamensDtos.*;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.frais.Francs;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import com.gestionscolaire.pdf.PagePdf;
import com.gestionscolaire.regles.Orthographe;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.service.ClasseurSimple;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/** Dossiers des candidats : anomalies, envoi, liste au format demandé et résultats officiels (EXA-02, EXA-03, EXA-07). */
@Service
@RequiredArgsConstructor
@Transactional
public class DossiersExamen {

    private static final List<ColonneDto> COLONNES = List.of(new ColonneDto(ChampExamen.NUMERO, "N°", null), new ColonneDto(ChampExamen.MATRICULE_OFFICIEL, "Matricule", null), new ColonneDto(ChampExamen.NOM, "Nom", null),
            new ColonneDto(ChampExamen.PRENOM, "Prénoms", null), new ColonneDto(ChampExamen.SEXE, "Sexe", null), new ColonneDto(ChampExamen.DATE_NAISSANCE, "Date de naissance", null),
            new ColonneDto(ChampExamen.LIEU_NAISSANCE, "Lieu de naissance", null), new ColonneDto(ChampExamen.ECOLE, "Établissement", null), new ColonneDto(ChampExamen.SERIE, "Série", null), new ColonneDto(ChampExamen.TEXTE, "Observations", null));

    private final CandidatureExamenRepository repository;
    private final SessionExamenRepository sessionRepository;
    private final ModeleExamenRepository modeleRepository;
    private final PieceJustificativeRepository pieceRepository;
    private final FiliereRepository filiereRepository;
    private final EtablissementRepository etablissementRepository;
    private final ResultatExamenNationalRepository resultatRepository;
    private final DecisionFinAnneeRepository decisionRepository;
    private final AuteurCourant auteur;
    private final ObjectMapper json;

    @Transactional(readOnly = true)
    public List<CandidatDto> lister(SessionExamen s) {
        List<CandidatureExamen> candidatures = repository.deLaSession(s.getId());
        Map<UUID, List<String>> anomalies = s.getType().examen() == null ? Map.of() : anomalies(s, candidatures);
        Map<UUID, ResultatExamenNational> resultats = resultats(s);
        return candidatures.stream().sorted(Comparator.comparing((CandidatureExamen c) -> c.getClasse().getNom()).thenComparing(c -> c.getEleve().getNom()).thenComparing(c -> c.getEleve().getPrenom())).map(c -> {
            Eleve e = c.getEleve();
            List<String> siennes = anomalies.getOrDefault(c.getId(), List.of());
            ResultatExamenNational r = resultats.get(e.getId());
            return new CandidatDto(c.getId(), e.getId(), e.getMatricule(), e.getMatriculeOfficiel(), e.getNom(), e.getPrenom(), e.getDateNaissance(), e.getLieuNaissance(), e.getSexe().name(), c.getClasse().getId(), c.getClasse().getNom(),
                    c.getFiliere() == null ? null : c.getFiliere().getId(), c.getFiliere() == null ? null : c.getFiliere().getLibelle(), centre(c, s), c.getNumeroPlace(), statut(c, siennes), siennes, !identiteVerifiee(c), c.getRemarque(),
                    c.getTransmisLe(), r == null ? null : r.getResultat(), r == null ? null : r.getMention());
        }).toList();
    }

    private static String centre(CandidatureExamen c, SessionExamen s) {
        return c.getCentre() == null ? s.getCentre() : c.getCentre();
    }

    private static StatutDossierExamen statut(CandidatureExamen c, List<String> anomalies) {
        return c.getTransmisLe() != null ? StatutDossierExamen.TRANSMIS : !anomalies.isEmpty() ? StatutDossierExamen.ANOMALIE : identiteVerifiee(c) ? StatutDossierExamen.COMPLET : StatutDossierExamen.A_VERIFIER;
    }

    private static boolean identiteVerifiee(CandidatureExamen c) {
        return identite(c.getEleve()).equals(c.getIdentiteVerifiee());
    }

    /** Ce qu'on compare à l'acte de naissance. */
    private static String identite(Eleve e) {
        return String.join("|", e.getNom(), e.getPrenom(), e.getDateNaissance().toString(), Objects.toString(e.getLieuNaissance(), ""), e.getSexe().name());
    }

    private Map<UUID, List<String>> anomalies(SessionExamen s, List<CandidatureExamen> candidatures) {
        if (candidatures.isEmpty()) {
            return Map.of();
        }
        ModeleExamen modele = modele(s.getType());
        List<TypePieceJustificative> demandees = pieces(modele);
        boolean series = s.getType() != TypeSessionExamen.DEF && !filiereRepository.findByEtablissementId(TenantContext.get()).isEmpty();
        Map<UUID, List<PieceJustificative>> recues = pieceRepository.findByInscriptionEleveIdIn(candidatures.stream().map(c -> c.getEleve().getId()).toList()).stream().collect(Collectors.groupingBy(p -> p.getInscription().getEleve().getId()));
        Map<String, Long> memes = candidatures.stream().collect(Collectors.groupingBy(c -> meme(c.getEleve()), Collectors.counting()));
        int annee = (s.getDateDebut() == null ? s.getAnneeScolaire().getDateFin() : s.getDateDebut()).getYear(), ageMinimum = s.getType() == TypeSessionExamen.DEF ? 12 : 15;
        Map<UUID, List<String>> resultat = new HashMap<>();
        for (CandidatureExamen c : candidatures) {
            Eleve e = c.getEleve();
            List<String> a = new ArrayList<>();
            List<PieceJustificative> siennes = recues.getOrDefault(e.getId(), List.of());
            for (TypePieceJustificative type : demandees) {
                List<PieceJustificative> cellesCi = siennes.stream().filter(p -> p.getType() == type || type == TypePieceJustificative.EXTRAIT_NAISSANCE && p.getType() == TypePieceJustificative.JUGEMENT_SUPPLETIF).toList();
                if (cellesCi.stream().allMatch(p -> p.getStatut() == StatutPiece.REFUSEE)) {
                    a.add((cellesCi.isEmpty() ? "Il manque : " : "À refaire, pièce refusée : ") + type.libelle());
                }
            }
            si(a, modele.isPhoto() && vide(e.getPhoto()), "Il manque la photo");
            si(a, vide(e.getLieuNaissance()), "Il manque le lieu de naissance");
            si(a, e.isNaissanceApproximative(), "Date de naissance approximative : il faut la date de l'acte");
            si(a, modele.isParents() && (vide(e.getNomPere()) || vide(e.getNomMere())), "Il manque le nom du père ou de la mère");
            si(a, modele.isMatriculeOfficiel() && vide(e.getMatriculeOfficiel()), "Il manque le matricule officiel");
            si(a, series && c.getFiliere() == null, "Il manque la série");
            int age = annee - e.getDateNaissance().getYear();
            si(a, age < ageMinimum || age > 40, "Âge inhabituel (" + age + " ans) : vérifiez la date de naissance");
            si(a, memes.get(meme(e)) > 1, "Un autre candidat a le même nom et la même date de naissance");
            resultat.put(c.getId(), a);
        }
        return resultat;
    }

    private static void si(List<String> liste, boolean condition, String texte) {
        if (condition) {
            liste.add(texte);
        }
    }

    private static String meme(Eleve e) {
        return Orthographe.sansAccents(e.getNom() + " " + e.getPrenom()).toUpperCase().trim() + e.getDateNaissance();
    }

    // --- Suivi d'un dossier ---

    /** « J'ai comparé ces fiches aux actes de naissance. » */
    public void verifierIdentite(UUID session, LotDto dto) {
        for (CandidatureExamen c : choisis(session, dto.candidats())) {
            c.setIdentiteVerifiee(identite(c.getEleve()));
            c.setIdentiteVerifieePar(auteur.utilisateur());
            c.setIdentiteVerifieeLe(LocalDateTime.now());
        }
        auteur.tracer("IDENTITES_COMPAREES", "SessionExamen", session, null, dto.candidats().size() + " candidat(s)");
    }

    public void modifier(UUID session, UUID candidat, CandidatSaisieDto dto) {
        CandidatureExamen c = choisis(session, List.of(candidat)).get(0);
        Filiere serie = dto.filiereId() == null ? null : filiereRepository.findById(dto.filiereId()).orElseThrow(() -> new ResourceNotFoundException("Filière", dto.filiereId()));
        if (c.getTransmisLe() != null && !Objects.equals(c.getFiliere() == null ? null : c.getFiliere().getId(), dto.filiereId())) {
            throw new RegleGestionException("Ce dossier est déjà transmis : annulez d'abord l'envoi pour changer la série.");
        }
        c.setFiliere(serie);
        c.setCentre(net(dto.centre()));
        c.setNumeroPlace(net(dto.numeroPlace()));
        c.setRemarque(net(dto.remarque()));
    }

    public void transmettre(UUID session, TransmissionDto dto) {
        SessionExamen s = session(session);
        List<CandidatureExamen> choisis = choisis(session, dto.candidats());
        Map<UUID, CandidatDto> etats = lister(s).stream().collect(Collectors.toMap(CandidatDto::id, c -> c));
        List<String> incomplets = choisis.stream().map(c -> etats.get(c.getId())).filter(c -> c.statut() == StatutDossierExamen.ANOMALIE || c.statut() == StatutDossierExamen.A_VERIFIER).map(c -> c.prenom() + " " + c.nom()).toList();
        if (!incomplets.isEmpty() && !dto.malgreTout()) {
            throw new RegleGestionException("Dossier pas encore complet : " + String.join(", ", incomplets.subList(0, Math.min(5, incomplets.size()))) + (incomplets.size() > 5 ? " et " + (incomplets.size() - 5) + " autre(s)" : "") + ".");
        }
        choisis.forEach(c -> c.setTransmisLe(dto.le()));
        auteur.tracer("DOSSIERS_TRANSMIS", "SessionExamen", session, null, choisis.size() + " dossier(s)" + (incomplets.isEmpty() ? "" : ", dont " + incomplets.size() + " incomplet(s)"));
    }

    public void annulerTransmission(UUID session, LotDto dto) {
        choisis(session, dto.candidats()).forEach(c -> c.setTransmisLe(null));
        auteur.tracer("TRANSMISSION_ANNULEE", "SessionExamen", session, null, dto.candidats().size() + " dossier(s)");
    }

    private List<CandidatureExamen> choisis(UUID session, List<UUID> ids) {
        session(session);
        Set<UUID> voulus = new HashSet<>(ids);
        List<CandidatureExamen> choisis = repository.deLaSession(session).stream().filter(c -> voulus.contains(c.getId())).toList();
        if (choisis.size() < voulus.size()) {
            throw new ResourceNotFoundException("Un de ces candidats n'est plus sur la liste.");
        }
        return choisis;
    }

    // --- Résultats officiels ---

    Map<UUID, ResultatExamenNational> resultats(SessionExamen s) {
        if (s.getType().examen() == null) {
            return Map.of();
        }
        return resultatRepository.findByAnneeScolaireIdAndExamenAndEtablissementId(s.getAnneeScolaire().getId(), s.getType().examen(), TenantContext.get()).stream().collect(Collectors.toMap(r -> r.getEleve().getId(), r -> r, (a, b) -> b));
    }

    public void saisirResultats(UUID session, ResultatsSaisieDto dto) {
        SessionExamen s = session(session);
        if (s.getType().examen() == null) {
            throw new RegleGestionException("Seul un examen national a des résultats officiels.");
        }
        Map<UUID, CandidatureExamen> candidats = choisis(session, dto.resultats().stream().map(ResultatSaisieDto::candidatId).toList()).stream().collect(Collectors.toMap(CandidatureExamen::getId, c -> c));
        Map<UUID, ResultatExamenNational> saisis = resultats(s);
        for (ResultatSaisieDto r : dto.resultats()) {
            Eleve e = candidats.get(r.candidatId()).getEleve();
            ResultatExamenNational ligne = saisis.get(e.getId());
            String mention = r.resultat() == ResultatExamen.ADMIS ? net(r.mention()) : null;
            if (ligne != null && ligne.getResultat() == r.resultat() && Objects.equals(ligne.getMention(), mention) || ligne == null && r.resultat() == null) {
                continue;
            }
            if ((ligne == null ? null : ligne.getResultat()) != r.resultat() && decisionRepository.findByEleveIdAndAnneeScolaireId(e.getId(), s.getAnneeScolaire().getId()).filter(d -> d.getStatut() == StatutDecision.VALIDEE).isPresent()) {
                throw new RegleGestionException("La décision de fin d'année de " + e.getPrenom() + " " + e.getNom() + " est déjà validée : la direction doit d'abord la rouvrir.");
            }
            String avant = ligne == null ? null : ligne.getResultat().name();
            if (r.resultat() == null) {
                resultatRepository.delete(ligne);
            } else {
                if (ligne == null) {
                    ligne = ResultatExamenNational.builder().eleve(e).anneeScolaire(s.getAnneeScolaire()).examen(s.getType().examen()).build();
                }
                ligne.setResultat(r.resultat());
                ligne.setMention(mention);
                ligne.setDateSaisie(LocalDate.now());
                resultatRepository.save(ligne);
            }
            auteur.tracer("RESULTAT_EXAMEN", "Eleve", e.getId(), avant, s.getLibelle() + " : " + (r.resultat() == null ? "effacé" : r.resultat().name()));
        }
    }

    // --- Liste à envoyer ---

    @Transactional(readOnly = true)
    public ModeleExamenDto lireModele(TypeSessionExamen type) {
        ModeleExamen m = modele(type);
        return new ModeleExamenDto(m.getTitre(), pieces(m), m.isPhoto(), m.isParents(), m.isMatriculeOfficiel(), colonnes(m));
    }

    public ModeleExamenDto ecrireModele(TypeSessionExamen type, ModeleExamenDto dto) {
        ModeleExamen m = modele(type);
        m.setTitre(dto.titre().trim());
        m.setPieces(dto.pieces().stream().filter(p -> p != TypePieceJustificative.AUTRE && p != TypePieceJustificative.JUGEMENT_SUPPLETIF).distinct().map(Enum::name).collect(Collectors.joining(",")));
        m.setPhoto(dto.photo());
        m.setParents(dto.parents());
        m.setMatriculeOfficiel(dto.matriculeOfficiel());
        m.setColonnes(ecrire(dto.colonnes().stream().map(c -> new ColonneDto(c.champ(), c.titre().trim(), c.champ() == ChampExamen.TEXTE ? net(c.texte()) : null)).toList()));
        modeleRepository.save(m);
        auteur.tracer("MODELE_EXAMEN", "Etablissement", TenantContext.get(), null, type.libelle());
        return lireModele(type);
    }

    private ModeleExamen modele(TypeSessionExamen type) {
        return modeleRepository.findByEtablissementIdAndType(TenantContext.get(), type).orElseGet(() -> ModeleExamen.builder().type(type).titre("Liste des candidats, " + type.libelle())
                .pieces(type == TypeSessionExamen.BAC ? "EXTRAIT_NAISSANCE,ATTESTATION_DEF" : "EXTRAIT_NAISSANCE").photo(true).colonnes(ecrire(COLONNES)).build());
    }

    private static List<TypePieceJustificative> pieces(ModeleExamen m) {
        return m.getPieces().isBlank() ? List.of() : Arrays.stream(m.getPieces().split(",")).map(TypePieceJustificative::valueOf).toList();
    }

    private List<ColonneDto> colonnes(ModeleExamen m) {
        try {
            return json.readValue(m.getColonnes(), new TypeReference<>() {
            });
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private String ecrire(List<ColonneDto> colonnes) {
        try {
            return json.writeValueAsString(colonnes);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    @Transactional(readOnly = true)
    public byte[] excel(UUID session) {
        SessionExamen s = session(session);
        List<ColonneDto> colonnes = colonnes(modele(s.getType()));
        return ClasseurSimple.generer("Candidats", colonnes.stream().map(ColonneDto::titre).toList(), lignes(s, colonnes));
    }

    @Transactional(readOnly = true)
    public byte[] pdf(UUID session) {
        SessionExamen s = session(session);
        ModeleExamen modele = modele(s.getType());
        List<ColonneDto> colonnes = colonnes(modele);
        List<List<String>> lignes = lignes(s, colonnes);
        String ecole = etablissementRepository.findById(TenantContext.get()).orElseThrow().getNom();
        PDRectangle paysage = new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth());
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            try (PagePdf page = new PagePdf(document, colonnes.size() > 6 ? paysage : PDRectangle.A4, ecole + ", édité le " + Francs.DATE.format(LocalDate.now()))) {
                page.texte(ecole, PDType1Font.HELVETICA_BOLD, 12);
                page.texte(modele.getTitre(), PDType1Font.HELVETICA_BOLD, 14);
                page.texte(s.getLibelle() + ", année scolaire " + s.getAnneeScolaire().getLibelle() + ", " + lignes.size() + " candidat(s)", PDType1Font.HELVETICA, 10);
                page.espace(8);
                float[] largeurs = largeurs(colonnes, lignes, page.largeur());
                List<String> titres = colonnes.stream().map(ColonneDto::titre).toList();
                page.rangee(largeurs, PDType1Font.HELVETICA_BOLD, 9, true, titres);
                for (List<String> ligne : lignes) {
                    if (page.reserver(PagePdf.LIGNE)) {
                        page.rangee(largeurs, PDType1Font.HELVETICA_BOLD, 9, true, titres);
                    }
                    page.rangee(largeurs, PDType1Font.HELVETICA, 9, false, ligne);
                }
            }
            document.save(sortie);
            return sortie.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Liste impossible à écrire", e);
        }
    }

    /** Chaque colonne prend une place selon son plus long texte. */
    private static float[] largeurs(List<ColonneDto> colonnes, List<List<String>> lignes, float largeur) {
        float[] poids = new float[colonnes.size()];
        float total = 0;
        for (int i = 0; i < poids.length; i++) {
            int colonne = i;
            int longueur = Math.max(colonnes.get(i).titre().length(), lignes.stream().mapToInt(l -> l.get(colonne).length()).max().orElse(0));
            poids[i] = Math.min(28, Math.max(colonnes.get(i).champ() == ChampExamen.TEXTE ? 12 : 4, longueur + 1));
            total += poids[i];
        }
        for (int i = 0; i < poids.length; i++) {
            poids[i] = poids[i] * largeur / total;
        }
        return poids;
    }

    private List<List<String>> lignes(SessionExamen s, List<ColonneDto> colonnes) {
        Etablissement ecole = etablissementRepository.findById(TenantContext.get()).orElseThrow();
        List<List<String>> lignes = new ArrayList<>();
        int n = 0;
        for (CandidatureExamen c : repository.deLaSession(s.getId())) {
            Eleve e = c.getEleve();
            int numero = ++n;
            lignes.add(colonnes.stream().map(colonne -> Objects.toString(switch (colonne.champ()) {
                case NUMERO -> String.valueOf(numero);
                case NOM -> e.getNom();
                case PRENOM -> e.getPrenom();
                case NOM_COMPLET -> e.getNom() + " " + e.getPrenom();
                case SEXE -> e.getSexe().name();
                case DATE_NAISSANCE -> e.isNaissanceApproximative() ? "Vers " + e.getDateNaissance().getYear() : Francs.DATE.format(e.getDateNaissance());
                case LIEU_NAISSANCE -> e.getLieuNaissance();
                case NATIONALITE -> e.getNationalite();
                case NINA -> e.getNina();
                case MATRICULE -> e.getMatricule();
                case MATRICULE_OFFICIEL -> e.getMatriculeOfficiel();
                case NOM_PERE -> e.getNomPere();
                case NOM_MERE -> e.getNomMere();
                case COMMUNE -> e.getCommune();
                case ECOLE -> ecole.getNom();
                case CLASSE -> c.getClasse().getNom();
                case SERIE -> c.getFiliere() == null ? null : c.getFiliere().getLibelle();
                case CENTRE -> centre(c, s);
                case NUMERO_PLACE -> c.getNumeroPlace();
                case TEXTE -> colonne.texte();
            }, "")).toList());
        }
        return lignes;
    }

    private SessionExamen session(UUID id) {
        return sessionRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Examen", id));
    }

    static String net(String s) {
        return vide(s) ? null : s.trim();
    }

    private static boolean vide(String s) {
        return s == null || s.isBlank();
    }
}
