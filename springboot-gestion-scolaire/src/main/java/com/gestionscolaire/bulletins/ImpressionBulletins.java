package com.gestionscolaire.bulletins;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.bulletins.ContenuBulletin.Ligne;
import com.gestionscolaire.documents.ReglagesDocumentsService;
import com.gestionscolaire.pdf.MaquetteBulletinConfig;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.frais.Francs;
import com.gestionscolaire.gateway.WhatsAppGateway;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.EtatRemise;
import com.gestionscolaire.model.enums.StatutBulletin;
import com.gestionscolaire.pdf.BulletinPdfGenerator;
import com.gestionscolaire.regles.Orthographe;
import com.gestionscolaire.regles.ReglesCycle;
import com.gestionscolaire.regles.ReglesCycleResolver;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Met les bulletins sur papier. Aucun fichier n'est gardé : le même contenu donne toujours la même page. */
@Service
@RequiredArgsConstructor
@Transactional
public class ImpressionBulletins {

    private final BulletinRepository repository;
    private final BulletinMatiereRepository ligneRepository;
    private final InscriptionRepository inscriptionRepository;
    private final EtablissementRepository etablissementRepository;
    private final ReglageBulletinRepository reglageRepository;
    private final ReglagesDocumentsService documents;
    private final ReglesCycleResolver reglesCycle;
    private final StorageService fichiers;
    private final AuteurCourant auteur;
    private final ObjectMapper json;

    @Value("${app.frontend-url}")
    private String adresseDuSite;

    public enum Lecteur { DIRECTION, PERSONNEL, FAMILLE }

    /** L'original sort une seule fois, imprimé par la direction ; ensuite « DUPLICATA ». Les familles ont une « COPIE » (NOT-08). */
    byte[] imprimer(List<Bulletin> bulletins, Lecteur lecteur) {
        if (lecteur == Lecteur.DIRECTION) {
            List<String> retenus = bulletins.stream().filter(b -> b.getEtatRemise() == EtatRemise.RETENU).map(b -> b.getEleve().getPrenom() + " " + b.getEleve().getNom()).toList();
            if (!retenus.isEmpty()) {
                throw new RegleGestionException("Bulletin retenu pour impayé : " + String.join(", ", retenus) + ". Libérez-le d'abord, avec un motif, ou attendez le paiement.");
            }
        }
        Etablissement ecole = ecole();
        byte[] maquette = lire(ecole.getBulletinMaquettePdf());
        ReglageDocument r = documents.courant();
        BulletinPdf.Images images = new BulletinPdf.Images(lire(ecole.getLogo()), r.getSignature(), r.getCachet());
        Map<UUID, List<BulletinMatiere>> lignes = lignes(bulletins);
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            for (Bulletin b : bulletins) {
                String mention = mention(b, lecteur);
                if (maquette != null) {
                    ajouter(document, BulletinPdfGenerator.genererSurMaquette(b, lignes.getOrDefault(b.getId(), List.of()), maquette, positions(ecole), rangVisible(ecole, b), ecole.isBulletinAfficherAssiduite(), mention));
                } else {
                    BulletinPdf.ecrire(document, b.getContenu() != null ? defiger(b.getContenu()) : contenu(b, lignes.getOrDefault(b.getId(), List.of())), mention,
                            b.getCodeVerification() == null ? null : adresseDuSite.replaceAll("/+$", "") + "/#/verifier-document/" + b.getCodeVerification(), images);
                }
                if (lecteur == Lecteur.DIRECTION && b.getStatut() == StatutBulletin.PUBLIE) {
                    b.setImpressions(b.getImpressions() + 1);
                }
            }
            document.save(sortie);
            if (lecteur == Lecteur.DIRECTION) {
                bulletins.stream().filter(b -> b.getImpressions() > 1).forEach(b -> auteur.tracer("DUPLICATA_BULLETIN", "Bulletin", b.getId(), null, "Tirage " + b.getImpressions()));
            }
            return sortie.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Bulletin impossible à écrire", e);
        }
    }

    /** Pour le dossier remis à l'élève qui part : ce tirage n'est pas compté. */
    public byte[] copie(Bulletin b) {
        return imprimer(List.of(b), Lecteur.FAMILLE);
    }

    /** La pièce jointe d'un message, si ce bulletin est toujours celui de l'élève. */
    @Transactional(readOnly = true)
    public Optional<WhatsAppGateway.Document> piece(UUID id) {
        return repository.findById(id).filter(Bulletin::estRemis).map(b -> new WhatsAppGateway.Document(nomFichier(b), copie(b)));
    }

    static String nomFichier(Bulletin b) {
        return Orthographe.sansAccents("bulletin-" + b.getEleve().getMatricule() + "-" + b.getPeriode().getLibelle()).toLowerCase().replaceAll("[^a-z0-9]+", "-") + ".pdf";
    }

    private static String mention(Bulletin b, Lecteur lecteur) {
        return switch (b.getStatut()) {
            case BROUILLON, CONTROLE -> "PROJET, SANS VALEUR";
            case REMPLACE -> "REMPLACÉ PAR UNE VERSION CORRIGÉE";
            case PUBLIE -> lecteur == Lecteur.FAMILLE ? "COPIE" : lecteur == Lecteur.PERSONNEL ? "COPIE DE TRAVAIL" : b.getImpressions() > 0 ? "DUPLICATA" : null;
        };
    }

    private static void ajouter(PDDocument document, byte[] page) throws IOException {
        try (PDDocument autre = PDDocument.load(page)) {
            new PDFMergerUtility().appendDocument(document, autre);
        }
    }

    private Map<UUID, List<BulletinMatiere>> lignes(List<Bulletin> bulletins) {
        return ligneRepository.findByBulletinIdIn(bulletins.stream().map(Bulletin::getId).toList()).stream().sorted(ORDRE).collect(Collectors.groupingBy(l -> l.getBulletin().getId()));
    }

    static final Comparator<BulletinMatiere> ORDRE = Comparator.comparing(BulletinMatiere::getCoefficient, Comparator.nullsLast(Comparator.reverseOrder())).thenComparing(l -> l.getMatiere().getLibelle());

    String figer(Bulletin b) {
        try {
            return json.writeValueAsString(contenu(b, ligneRepository.findByBulletinId(b.getId()).stream().sorted(ORDRE).toList()));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private ContenuBulletin defiger(String contenu) {
        try {
            return json.readValue(contenu, ContenuBulletin.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    boolean rangVisible(Bulletin b) {
        return rangVisible(ecole(), b);
    }

    int bareme(Bulletin b) {
        return reglesCycle.pour(b.getClasse()).bareme().echelleMoyenne().intValue();
    }

    private boolean rangVisible(Etablissement ecole, Bulletin b) {
        return ecole.isBulletinAfficherRang() && reglesCycle.pour(b.getClasse()).utiliseRang();
    }

    private ContenuBulletin contenu(Bulletin b, List<BulletinMatiere> matieres) {
        Etablissement ecole = ecole();
        ReglageDocument r = documents.courant();
        ReglesCycle regles = reglesCycle.pour(b.getClasse());
        boolean rang = rangVisible(ecole, b);
        List<Ligne> lignes = new ArrayList<>();
        BigDecimal points = BigDecimal.ZERO, coefficients = BigDecimal.ZERO;
        for (BulletinMatiere l : matieres) {
            BigDecimal total = l.getTotalPoints() != null || l.getMoyenneMatiere() == null || l.getCoefficient() == null ? l.getTotalPoints() : l.getMoyenneMatiere().multiply(l.getCoefficient());
            if (total != null) {
                points = points.add(total);
                coefficients = coefficients.add(l.getCoefficient());
            }
            lignes.add(new Ligne(l.getMatiere().getLibelle(), l.getEnseignant(), ContenuBulletin.nombre(l.getNoteClasse()), ContenuBulletin.nombre(l.getNoteComposition()), ContenuBulletin.nombre(l.getMoyenneMatiere()),
                    ContenuBulletin.court(l.getCoefficient()), ContenuBulletin.nombre(total), ContenuBulletin.rang(l.getRang()), l.getAppreciationMatiere()));
        }
        BigDecimal poids = b.getTotalCoefficients() == null ? ecole.getBulletinCoefConduite() : b.getTotalCoefficients().subtract(coefficients);
        if (b.getNoteConduite() != null && poids.signum() > 0 && coefficients.signum() > 0) {
            BigDecimal total = b.getNoteConduite().multiply(poids);
            lignes.add(new Ligne("Conduite", null, "", "", ContenuBulletin.nombre(b.getNoteConduite()), ContenuBulletin.court(poids), ContenuBulletin.nombre(total), "", null));
            points = points.add(total);
            coefficients = coefficients.add(poids);
        }
        Eleve e = b.getEleve();
        AnneeScolaire annee = b.getPeriode().getAnneeScolaire();
        String jour = Francs.DATE.format(b.getPublieLe() == null ? LocalDate.now() : b.getPublieLe().toLocalDate());
        return new ContenuBulletin(vide(r.getEnTete()) ? List.of() : r.getEnTete().lines().toList(), ecole.getNom(), Stream.of(ecole.getAdresse(), ecole.getTelephone(), ecole.getEmail()).filter(x -> !vide(x)).collect(Collectors.joining(", ")),
                annee.getLibelle(), b.getPeriode().getLibelle(), e.getNom() + " " + e.getPrenom(), e.getMatricule(),
                (e.isNaissanceApproximative() ? "vers " + e.getDateNaissance().getYear() : "le " + Francs.DATE.format(e.getDateNaissance())) + (vide(e.getLieuNaissance()) ? "" : " à " + e.getLieuNaissance()),
                b.getClasse().getNom(), regles.bareme().echelleMoyenne().intValue(), rang && reglageRepository.de(ecole.getId()).isAfficherRangMatiere() && matieres.stream().anyMatch(l -> l.getRang() != null), lignes,
                ContenuBulletin.nombre(points), ContenuBulletin.court(coefficients), ContenuBulletin.nombre(b.getMoyenneGenerale()),
                !rang ? null : b.getRang() == null ? "non classé" : ContenuBulletin.rang(b.getRang()) + (b.isExAequo() ? " ex æquo" : "") + (b.getEffectifClasse() == null ? "" : " sur " + b.getEffectifClasse()),
                ContenuBulletin.nombre(b.getMoyenneClasse()), ContenuBulletin.nombre(b.getMoyenneMax()), ContenuBulletin.nombre(b.getMoyenneMin()), b.getMoyenneAnnuelle() == null ? null : ContenuBulletin.nombre(b.getMoyenneAnnuelle()),
                ContenuBulletin.court(b.getHeuresAbsence()), b.getNombreRetards() == null ? "-" : b.getNombreRetards().toString(),
                ecole.isBulletinAfficherAssiduite() && b.getTauxAssiduite() != null ? ContenuBulletin.court(b.getTauxAssiduite()) + " %" : null, b.getDecisionConseil(),
                vide(b.getAppreciationGenerale()) ? null : b.getAppreciationGenerale(), b.getDecisionConseilFinale(), professeur(b.getClasse()),
                (vide(r.getVille()) ? "Le " : "Fait à " + r.getVille() + ", le ") + jour, vide(r.getSignataire()) ? "" : r.getSignataire(), vide(r.getFonctionSignataire()) ? "La direction" : r.getFonctionSignataire(), b.getVersion());
    }

    private static String professeur(Classe c) {
        return c.getProfesseurPrincipal() == null ? "" : c.getProfesseurPrincipal().getPrenom() + " " + c.getProfesseurPrincipal().getNom();
    }

    private MaquetteBulletinConfig positions(Etablissement ecole) {
        try {
            return vide(ecole.getBulletinMaquettePositions()) ? null : json.readValue(ecole.getBulletinMaquettePositions(), MaquetteBulletinConfig.class);
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    /** Un fichier perdu n'empêche pas le bulletin de sortir. */
    private byte[] lire(String chemin) {
        try {
            return vide(chemin) ? null : fichiers.lire(chemin);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private Etablissement ecole() {
        return etablissementRepository.findById(TenantContext.get()).orElseThrow();
    }

    private static boolean vide(String s) {
        return s == null || s.isBlank();
    }
}
