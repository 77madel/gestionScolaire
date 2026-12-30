package com.gestionscolaire.examens;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.frais.Francs;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.TypeSessionExamen;
import com.gestionscolaire.pdf.PagePdf;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.security.TenantContext;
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
import java.util.*;
import java.util.stream.Collectors;

/** Papiers d'un examen organisé par l'école : programme, listes de salle, feuilles de présence et codes des copies. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DocumentsExamen {

    private static final PDType1Font GRAS = PDType1Font.HELVETICA_BOLD, NORMAL = PDType1Font.HELVETICA;

    private final ProgrammeExamen programme;
    private final EtablissementRepository etablissementRepository;

    private interface Ecriture {
        void ecrire(PagePdf page) throws IOException;
    }

    public byte[] programme(UUID session) {
        ProgrammeExamen.Etat etat = programme.etat(session);
        if (etat.epreuves().isEmpty()) {
            throw new RegleGestionException("Aucune épreuve n'est prévue.");
        }
        return document(page -> {
            entete(page, "Programme : " + etat.session().getLibelle());
            float[] largeurs = {76, 78, 130, 105, 134};
            Map<String, List<SurveillanceExamen>> surveillants = etat.surveillances().stream().collect(Collectors.groupingBy(v -> v.getEpreuve().getId() + "/" + v.getSalle().getId()));
            page.rangee(largeurs, GRAS, 9, true, List.of("Jour", "Heures", "Épreuve", "Salle", "Surveillants"));
            for (EpreuveExamen e : etat.epreuves()) {
                List<Salle> salles = new ArrayList<>(etat.salles(e).keySet());
                for (int i = 0; i < Math.max(1, salles.size()); i++) {
                    page.reserver(PagePdf.LIGNE);
                    page.rangee(largeurs, NORMAL, 9, false, List.of(i > 0 ? "" : Francs.DATE.format(e.getJour()), i > 0 ? "" : Francs.HEURE.format(e.getHeureDebut()) + " - " + Francs.HEURE.format(e.getHeureFin()),
                            i > 0 ? "" : e.getMatiere().getLibelle() + (ProgrammeExamen.pour(e) == null ? "" : ", " + ProgrammeExamen.pour(e)), salles.isEmpty() ? "" : salles.get(i).getNom(),
                            salles.isEmpty() ? "" : surveillants.getOrDefault(e.getId() + "/" + salles.get(i).getId(), List.of()).stream().map(v -> ProgrammeExamen.nom(v.getEnseignant())).collect(Collectors.joining(", "))));
                }
            }
        });
    }

    /** Une page par salle : la liste à afficher sur la porte. */
    public byte[] salles(UUID session) {
        ProgrammeExamen.Etat etat = programme.etat(session);
        Map<String, List<CandidatureExamen>> salles = parSalle(etat);
        return document(page -> {
            float[] largeurs = {45, 90, 268, 120};
            boolean premiere = true;
            for (Map.Entry<String, List<CandidatureExamen>> s : salles.entrySet()) {
                if (!premiere) {
                    page.suivante();
                }
                premiere = false;
                entete(page, "Salle " + s.getKey() + " : " + etat.session().getLibelle());
                lignes(page, largeurs, List.of("Place", "Matricule", "Élève", "Classe"), s.getValue().stream().map(c -> List.of(String.valueOf(c.getPlace()), c.getEleve().getMatricule(), nom(c), c.getClasse().getNom())).toList(), false);
            }
        });
    }

    /** Une feuille par salle pour cette épreuve, à signer par chaque élève. */
    public byte[] presence(UUID epreuve) {
        EpreuveExamen e = programme.epreuve(epreuve);
        ProgrammeExamen.Etat etat = programme.etat(e.getSession().getId());
        Map<Salle, List<CandidatureExamen>> salles = etat.salles(e);
        if (salles.isEmpty()) {
            throw new RegleGestionException("Placez d'abord les élèves dans les salles.");
        }
        return document(page -> {
            float[] largeurs = {40, 225, 90, 168};
            boolean premiere = true;
            for (Map.Entry<Salle, List<CandidatureExamen>> s : salles.entrySet()) {
                if (!premiere) {
                    page.suivante();
                }
                premiere = false;
                entete(page, "Présences, salle " + s.getKey().getNom());
                page.texte(etat.session().getLibelle() + " : " + e.getMatiere().getLibelle() + ", le " + Francs.DATE.format(e.getJour()) + " de " + Francs.HEURE.format(e.getHeureDebut()) + " à " + Francs.HEURE.format(e.getHeureFin()), NORMAL, 11);
                String surveillants = etat.surveillances().stream().filter(v -> v.getEpreuve().getId().equals(epreuve) && v.getSalle().getId().equals(s.getKey().getId())).map(v -> ProgrammeExamen.nom(v.getEnseignant())).collect(Collectors.joining(", "));
                page.texte("Surveillants : " + (surveillants.isEmpty() ? "........................................................" : surveillants), NORMAL, 10);
                page.espace(6);
                lignes(page, largeurs, List.of("Place", "Élève", "Classe", "Signature"), s.getValue().stream().sorted(Comparator.comparing(CandidatureExamen::getPlace)).map(c -> List.of(String.valueOf(c.getPlace()), nom(c), c.getClasse().getNom(), "")).toList(), true);
                page.espace(10);
                page.texte("Présents : ........   Absents : ........   Copies remises : ........", NORMAL, 10);
            }
        });
    }

    /** Le lien entre un nom et un code : à garder hors de portée des correcteurs. */
    public byte[] codes(UUID session) {
        ProgrammeExamen.Etat etat = programme.etat(session);
        if (etat.session().getType() != TypeSessionExamen.BLANC) {
            throw new RegleGestionException("Seules les copies d'un examen blanc sont anonymes.");
        }
        Map<String, List<CandidatureExamen>> salles = parSalle(etat);
        return document(page -> {
            entete(page, "Codes des copies : " + etat.session().getLibelle());
            page.texte("Confidentiel. À coller ou à écrire sur les copies à la place du nom ; à ne pas donner aux correcteurs.", GRAS, 10);
            page.espace(6);
            lignes(page, new float[]{110, 45, 268, 100}, List.of("Salle", "Place", "Élève", "Code"), salles.entrySet().stream().flatMap(s -> s.getValue().stream().map(c -> List.of(s.getKey(), String.valueOf(c.getPlace()), nom(c), c.getCodeAnonymat()))).toList(), false);
        });
    }

    private static Map<String, List<CandidatureExamen>> parSalle(ProgrammeExamen.Etat etat) {
        Map<String, List<CandidatureExamen>> salles = etat.candidats().stream().filter(c -> c.getSalle() != null).sorted(Comparator.comparing(CandidatureExamen::getPlace))
                .collect(Collectors.groupingBy(c -> c.getSalle().getNom(), TreeMap::new, Collectors.toList()));
        if (salles.isEmpty()) {
            throw new RegleGestionException("Placez d'abord les élèves dans les salles.");
        }
        return salles;
    }

    private static String nom(CandidatureExamen c) {
        return c.getEleve().getNom() + " " + c.getEleve().getPrenom();
    }

    private void entete(PagePdf page, String titre) throws IOException {
        page.texte(ecole(), GRAS, 11);
        page.texte(titre, GRAS, 15);
        page.espace(6);
    }

    private static void lignes(PagePdf page, float[] largeurs, List<String> titres, List<List<String>> lignes, boolean hautes) throws IOException {
        page.rangee(largeurs, GRAS, 10, true, titres);
        for (List<String> l : lignes) {
            if (page.reserver(hautes ? 25 : PagePdf.LIGNE)) {
                page.rangee(largeurs, GRAS, 10, true, titres);
            }
            if (hautes) {
                page.rangeeHaute(largeurs, NORMAL, 10, l.stream().map(List::of).toList(), 20);
            } else {
                page.rangee(largeurs, NORMAL, 10, false, l);
            }
        }
    }

    private String ecole() {
        return etablissementRepository.findById(TenantContext.get()).orElseThrow().getNom();
    }

    private byte[] document(Ecriture contenu) {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            try (PagePdf page = new PagePdf(document, PDRectangle.A4, ecole() + ", édité le " + Francs.DATE.format(LocalDate.now()))) {
                contenu.ecrire(page);
            }
            document.save(sortie);
            return sortie.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Document impossible à écrire", e);
        }
    }
}
