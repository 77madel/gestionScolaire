package com.gestionscolaire.personnel;

import com.gestionscolaire.dto.PersonnelDtos.MoisEnseignantDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.frais.Francs;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.HeureEffectuee;
import com.gestionscolaire.model.enums.StatutHeure;
import com.gestionscolaire.model.enums.TypePersonnel;
import com.gestionscolaire.pdf.PagePdf;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.HeureEffectueeRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.ClasseurSimple;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/** État mensuel à signer, sans aucun montant : la paie se fait ailleurs (PER-03). */
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EtatHeures {

    private static final PDType1Font GRAS = PDType1Font.HELVETICA_BOLD, NORMAL = PDType1Font.HELVETICA;

    private final HeuresPersonnel heures;
    private final HeureEffectueeRepository repository;
    private final EtablissementRepository etablissementRepository;

    /** Seulement ce qui est validé. */
    private List<MoisEnseignantDto> valides(String mois, boolean vacataires) {
        List<MoisEnseignantDto> liste = heures.duMois(mois).stream().filter(e -> e.validees().signum() > 0 && (!vacataires || e.type() == TypePersonnel.VACATAIRE)).toList();
        if (liste.isEmpty()) {
            throw new RegleGestionException("Aucune heure validée pour ce mois. Validez d'abord les heures.");
        }
        return liste;
    }

    public byte[] pdf(String mois, boolean vacataires) {
        List<MoisEnseignantDto> liste = valides(mois, vacataires);
        Etablissement ecole = etablissementRepository.findById(TenantContext.get()).orElseThrow();
        String titre = (vacataires ? "Heures des vacataires, " : "Heures des enseignants, ") + HeuresPersonnel.MOIS.format(HeuresPersonnel.mois(mois));
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            try (PagePdf page = new PagePdf(document, PDRectangle.A4, titre)) {
                page.texte(ecole.getNom(), NORMAL, 10);
                page.espace(14);
                page.centre(titre, GRAS, 15);
                page.espace(16);
                float[] largeurs = {page.largeur() * 0.4f, page.largeur() * 0.2f, page.largeur() * 0.15f, page.largeur() * 0.25f};
                List<String> entetes = List.of("Enseignant", "Situation", "Heures", "Signature");
                page.rangee(largeurs, GRAS, 10, true, entetes);
                for (MoisEnseignantDto e : liste) {
                    if (page.reserver(PagePdf.LIGNE)) {
                        page.rangee(largeurs, GRAS, 10, true, entetes);
                    }
                    page.rangee(largeurs, NORMAL, 10, false, List.of(e.enseignant(), libelle(e.type()), nombre(e.validees()), ""));
                }
                page.rangee(largeurs, GRAS, 10, true, List.of("Total", "", nombre(liste.stream().map(MoisEnseignantDto::validees).reduce(BigDecimal.ZERO, BigDecimal::add)), ""));
                page.espace(30);
                page.reserver(80);
                float[] cotes = {page.largeur() / 2, page.largeur() / 2};
                page.colonnes(cotes, NORMAL, 10, List.of("Le responsable pédagogique", "La direction"));
            }
            document.save(sortie);
            return sortie.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("État des heures impossible à écrire", e);
        }
    }

    /** Une ligne par cours validé. */
    public byte[] excel(String mois, boolean vacataires) {
        List<List<?>> lignes = new ArrayList<>();
        YearMonth m = HeuresPersonnel.mois(mois);
        for (MoisEnseignantDto e : valides(mois, vacataires)) {
            for (HeureEffectuee h : repository.findByEnseignantIdAndDateCoursBetweenOrderByDateCoursAscHeureDebutAsc(e.enseignantId(), m.atDay(1), m.atEndOfMonth())) {
                if (h.getStatut() == StatutHeure.VALIDEE) {
                    lignes.add(List.of(e.enseignant(), libelle(e.type()), Francs.DATE.format(h.getDateCours()), h.getHeureDebut().toString(), h.getHeureFin().toString(), h.getDureeHeures(), h.getCours(), h.isRemplacement() ? "oui" : "",
                            h.getMotif() == null ? "" : h.getMotif()));
                }
            }
        }
        return ClasseurSimple.generer("Heures", List.of("Enseignant", "Situation", "Date", "Début", "Fin", "Heures", "Cours", "Remplacement", "Remarque"), lignes);
    }

    private static String libelle(TypePersonnel type) {
        return switch (type) {
            case PERMANENT -> "Permanent";
            case VACATAIRE -> "Vacataire";
            case FONCTIONNAIRE -> "Fonctionnaire";
        };
    }

    private static String nombre(BigDecimal heures) {
        return heures.stripTrailingZeros().toPlainString().replace('.', ',') + " h";
    }
}
