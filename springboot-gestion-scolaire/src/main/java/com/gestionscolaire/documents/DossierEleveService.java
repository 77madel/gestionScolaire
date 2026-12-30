package com.gestionscolaire.documents;

import com.gestionscolaire.bulletins.ImpressionBulletins;
import com.gestionscolaire.dto.DocumentsDtos.AncienEleveDto;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.frais.Francs;
import com.gestionscolaire.model.Bulletin;
import com.gestionscolaire.model.ChangementClasse;
import com.gestionscolaire.model.DocumentEmis;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.EleveTuteur;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.PieceJustificative;
import com.gestionscolaire.model.SortieEleve;
import com.gestionscolaire.model.enums.MotifSortie;
import com.gestionscolaire.pdf.PagePdf;
import com.gestionscolaire.regles.Orthographe;
import com.gestionscolaire.repository.BulletinRepository;
import com.gestionscolaire.repository.ChangementClasseRepository;
import com.gestionscolaire.repository.DocumentEmisRepository;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EleveTuteurRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.PieceJustificativeRepository;
import com.gestionscolaire.repository.SortieEleveRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Retrouve un ancien élève des années plus tard, et réunit tout son dossier dans un fichier à remettre (DOC-04, DOC-05). */
@Service
@RequiredArgsConstructor
@Transactional
public class DossierEleveService {

    private static final PDType1Font GRAS = PDType1Font.HELVETICA_BOLD, NORMAL = PDType1Font.HELVETICA;

    private final EleveRepository eleveRepository;
    private final SortieEleveRepository sortieRepository;
    private final InscriptionRepository inscriptionRepository;
    private final ChangementClasseRepository changementRepository;
    private final EleveTuteurRepository familleRepository;
    private final BulletinRepository bulletinRepository;
    private final PieceJustificativeRepository pieceRepository;
    private final DocumentEmisRepository documentRepository;
    private final DocumentsScolairesService documents;
    private final EtablissementRepository etablissementRepository;
    private final ImpressionBulletins impression;
    private final StorageService fichiers;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public Page<AncienEleveDto> anciens(String mot, MotifSortie motif, Pageable page) {
        Page<SortieEleve> sorties = sortieRepository.chercher(TenantContext.get(), mot == null ? "" : Orthographe.sansAccents(mot), motif, page);
        List<UUID> ids = sorties.stream().map(s -> s.getEleve().getId()).toList();
        Map<UUID, Integer> comptes = new HashMap<>();
        Map<UUID, Inscription> dernieres = new HashMap<>();
        if (!ids.isEmpty()) {
            documentRepository.compterParEleve(ids).forEach(l -> comptes.put((UUID) l[0], ((Number) l[1]).intValue()));
            inscriptionRepository.findByEleveIdIn(ids).stream().filter(i -> i.getStatut().estAdmis()).sorted(Comparator.comparing(i -> i.getAnneeScolaire().getDateDebut())).forEach(i -> dernieres.put(i.getEleve().getId(), i));
        }
        return sorties.map(s -> {
            Eleve e = s.getEleve();
            Inscription i = dernieres.get(e.getId());
            return new AncienEleveDto(e.getId(), e.getMatricule(), e.getNom(), e.getPrenom(), e.getDateNaissance(), s.getMotif(), s.getDateSortie(), i == null ? null : i.getClasse().getNom(),
                    i == null ? null : i.getAnneeScolaire().getLibelle(), comptes.getOrDefault(e.getId(), 0));
        });
    }

    /** Fiche et parcours, bulletins publiés, documents délivrés et pièces. Ni santé, ni finances : elles ne regardent pas l'école d'accueil. */
    public DocumentsScolairesService.Fichier dossier(UUID eleveId) {
        Eleve e = eleveRepository.findById(eleveId).orElseThrow(() -> new ResourceNotFoundException("Élève", eleveId));
        List<Inscription> parcours = inscriptionRepository.findByEleveIdIn(List.of(eleveId)).stream().sorted(Comparator.comparing(i -> i.getAnneeScolaire().getDateDebut())).toList();
        Map<UUID, List<Bulletin>> bulletins = new HashMap<>();
        parcours.forEach(i -> bulletins.put(i.getAnneeScolaire().getId(), bulletinRepository.publiesDeLAnnee(eleveId, i.getAnneeScolaire().getId())));
        List<String> absents = new ArrayList<>();
        Set<String> noms = new HashSet<>();
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(sortie, StandardCharsets.UTF_8)) {
            ajouter(zip, noms, "fiche-et-parcours.pdf", fiche(e, parcours, bulletins));
            for (Inscription i : parcours) {
                for (Bulletin b : bulletins.get(i.getAnneeScolaire().getId())) {
                    String nom = "bulletins/" + i.getAnneeScolaire().getLibelle() + "-" + b.getPeriode().getLibelle() + ".pdf";
                    ajouter(zip, noms, nom, impression.copie(b));
                }
            }
            for (DocumentEmis d : documentRepository.findByEleveIdOrderByEmisLeDesc(eleveId)) {
                if (d.getAnnuleLe() == null) {
                    ajouter(zip, noms, "documents/" + d.getType().getLibelle() + "-" + d.getNumero() + ".pdf", documents.pdf(d.getId(), true).contenu());
                }
            }
            for (PieceJustificative p : pieceRepository.findByInscriptionEleveIdIn(List.of(eleveId))) {
                String nom = "pieces/" + p.getType().name().toLowerCase().replace('_', '-') + "-" + p.getNomFichierOriginal();
                ajouter(zip, noms, nom, contenu(p.getCheminFichier(), nom, absents));
            }
            if (!absents.isEmpty()) {
                ajouter(zip, noms, "fichiers-manquants.txt", ("Ces fichiers ne sont plus sur le serveur :\n" + String.join("\n", absents) + "\n").getBytes(StandardCharsets.UTF_8));
            }
        } catch (IOException x) {
            throw new UncheckedIOException("Dossier impossible à réunir", x);
        }
        auteur.tracer("DOSSIER_EXPORTE", "Eleve", eleveId, null, e.getPrenom() + " " + e.getNom());
        return new DocumentsScolairesService.Fichier("dossier-" + e.getMatricule() + ".zip", sortie.toByteArray());
    }

    private byte[] contenu(String chemin, String nom, List<String> absents) {
        try {
            if (chemin != null && !chemin.isBlank()) {
                return fichiers.lire(chemin);
            }
        } catch (RuntimeException x) {
            // Signalé dans le dossier lui-même.
        }
        absents.add(nom);
        return null;
    }

    private static void ajouter(ZipOutputStream zip, Set<String> noms, String nom, byte[] contenu) throws IOException {
        if (contenu == null) {
            return;
        }
        // Un nom de fichier envoyé par une famille ne doit pas sortir de son dossier.
        String propre = nom.replaceAll("[\\\\:*?\"<>|\\p{Cntrl}]", "-").replace("..", "-"), unique = propre;
        int coupe = propre.indexOf('/');
        if (coupe >= 0) {
            propre = unique = propre.substring(0, coupe + 1) + propre.substring(coupe + 1).replace('/', '-');
        }
        for (int n = 2; !noms.add(unique); n++) {
            int point = propre.lastIndexOf('.');
            unique = point < 0 ? propre + "-" + n : propre.substring(0, point) + "-" + n + propre.substring(point);
        }
        zip.putNextEntry(new ZipEntry(unique));
        zip.write(contenu);
        zip.closeEntry();
    }

    private byte[] fiche(Eleve e, List<Inscription> parcours, Map<UUID, List<Bulletin>> bulletins) {
        String ecole = etablissementRepository.findById(TenantContext.get()).map(Etablissement::getNom).orElse("");
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            try (PagePdf page = new PagePdf(document, PDRectangle.A4, "Dossier de " + e.getPrenom() + " " + e.getNom() + ", édité le " + Francs.DATE.format(LocalDate.now()))) {
                page.texte(ecole, GRAS, 12);
                page.espace(8);
                page.texte("DOSSIER DE L'ÉLÈVE", GRAS, 16);
                page.espace(10);
                ligne(page, "Nom et prénom", e.getNom() + " " + e.getPrenom());
                ligne(page, "Naissance", (e.isNaissanceApproximative() ? "vers " + e.getDateNaissance().getYear() : "le " + Francs.DATE.format(e.getDateNaissance())) + (e.getLieuNaissance() == null ? "" : " à " + e.getLieuNaissance()));
                ligne(page, "Matricule", e.getMatricule() + (e.getMatriculeOfficiel() == null ? "" : ", officiel " + e.getMatriculeOfficiel()));
                ligne(page, "Nationalité", e.getNationalite());
                ligne(page, "Père", e.getNomPere());
                ligne(page, "Mère", e.getNomMere());
                ligne(page, "Adresse", e.getAdresse());
                for (EleveTuteur l : familleRepository.findByEleveIdOrderByTuteurPrincipalDescId(e.getId())) {
                    ligne(page, l.getLienParente(), l.getTuteur().getPrenom() + " " + l.getTuteur().getNom() + ", " + l.getTuteur().getTelephone());
                }
                titre(page, "Parcours");
                float[] trois = {120, 160, 243};
                page.rangee(trois, GRAS, 10, true, List.of("Année", "Classe", "Inscription"));
                for (Inscription i : parcours) {
                    page.reserver(PagePdf.LIGNE);
                    page.rangee(trois, NORMAL, 10, false, List.of(i.getAnneeScolaire().getLibelle(), i.getClasse().getNom(), "le " + Francs.DATE.format(i.getDateInscription()) + ", " + i.getStatut().libelle().toLowerCase()));
                }
                List<ChangementClasse> changements = changementRepository.findByInscriptionEleveIdOrderByEnregistreLeDesc(e.getId());
                for (ChangementClasse c : changements) {
                    page.texte("Le " + Francs.DATE.format(c.getDateEffet()) + " : passage de " + c.getAncienneClasse().getNom() + " en " + c.getNouvelleClasse().getNom() + ".", NORMAL, 9.5f);
                }
                if (bulletins.values().stream().anyMatch(b -> !b.isEmpty())) {
                    titre(page, "Résultats");
                    float[] quatre = {120, 160, 121, 122};
                    page.rangee(quatre, GRAS, 10, true, List.of("Année", "Période", "Moyenne", "Rang"));
                    for (Inscription i : parcours) {
                        for (Bulletin b : bulletins.get(i.getAnneeScolaire().getId())) {
                            page.reserver(PagePdf.LIGNE);
                            page.rangee(quatre, NORMAL, 10, false, List.of(i.getAnneeScolaire().getLibelle(), b.getPeriode().getLibelle(), DocumentsScolairesService.nombre(b.getMoyenneGenerale()),
                                    b.getRang() == null ? "-" : String.valueOf(b.getRang())));
                        }
                    }
                }
                sortieRepository.findByEleveId(e.getId()).ifPresent(s -> depart(page, s));
            }
            document.save(sortie);
            return sortie.toByteArray();
        } catch (IOException x) {
            throw new UncheckedIOException("Fiche impossible à écrire", x);
        }
    }

    private static void depart(PagePdf page, SortieEleve s) {
        try {
            titre(page, "Départ");
            page.texte("Le " + Francs.DATE.format(s.getDateSortie()) + ", motif : " + switch (s.getMotif()) {
                case DIPLOME -> "études terminées";
                case DEMISSION -> "départ volontaire";
                case TRANSFERT -> "transfert";
                case EXCLUSION -> "exclusion";
                case ORIENTE_LYCEE -> "orientation vers un lycée";
                case NON_ADMIS -> "non admis à l'examen, sans redoublement";
            } + ".", NORMAL, 10.5f);
        } catch (IOException x) {
            throw new UncheckedIOException(x);
        }
    }

    private static void titre(PagePdf page, String titre) throws IOException {
        page.espace(12);
        page.reserver(60);
        page.texte(titre, GRAS, 12);
        page.espace(6);
    }

    private static void ligne(PagePdf page, String titre, String valeur) throws IOException {
        if (valeur != null && !valeur.isBlank()) {
            page.colonnes(new float[]{120, 403}, NORMAL, 10.5f, List.of(titre, valeur));
        }
    }
}
