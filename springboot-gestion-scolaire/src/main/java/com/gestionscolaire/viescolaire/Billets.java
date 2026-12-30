package com.gestionscolaire.viescolaire;

import com.gestionscolaire.dto.VieScolaireDtos.BilletDto;
import com.gestionscolaire.dto.VieScolaireDtos.BilletSaisiDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.BilletEleve;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.model.enums.TypeBillet;
import com.gestionscolaire.pdf.PagePdf;
import com.gestionscolaire.repository.BilletEleveRepository;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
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
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Billets d'entrée, de sortie et de retard, à imprimer sur une petite feuille (VIE-02). */
@Service
@RequiredArgsConstructor
@Transactional
public class Billets {

    private static final DateTimeFormatter QUAND = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH'h'mm");

    private final BilletEleveRepository repository;
    private final EleveRepository eleveRepository;
    private final EtablissementRepository etablissementRepository;
    private final ElevesPresents eleves;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public List<BilletDto> duJour(LocalDate jour) {
        return presenter(repository.findByEtablissementIdAndDateHeureBetweenOrderByDateHeureDesc(TenantContext.get(), jour.atStartOfDay(), jour.plusDays(1).atStartOfDay().minusNanos(1000)));
    }

    private List<BilletDto> presenter(List<BilletEleve> billets) {
        Map<UUID, Inscription> classes = billets.isEmpty() ? Map.of() : eleves.parEleve();
        return billets.stream().map(b -> new BilletDto(b.getId(), b.getEleve().getId(), ElevesPresents.nom(b.getEleve()), ElevesPresents.classe(classes, b.getEleve().getId()), b.getType(), b.getDateHeure(), b.getMotif(),
                b.getEmisPar() == null ? null : b.getEmisPar().getPrenom() + " " + b.getEmisPar().getNom())).toList();
    }

    public UUID remettre(BilletSaisiDto dto) {
        Eleve e = eleveRepository.findById(dto.eleveId()).orElseThrow(() -> new ResourceNotFoundException("Élève", dto.eleveId()));
        if (e.getStatutScolarite() == StatutScolarite.SORTI) {
            throw new RegleGestionException("Cet élève a quitté l'école.");
        }
        boolean motif = dto.motif() != null && !dto.motif().isBlank();
        if (dto.type() == TypeBillet.SORTIE && !motif) {
            throw new RegleGestionException("Écrivez pourquoi l'élève sort, et avec qui.");
        }
        BilletEleve b = repository.save(BilletEleve.builder().eleve(e).type(dto.type()).dateHeure(LocalDateTime.now()).motif(motif ? dto.motif().trim() : null).emisPar(auteur.utilisateur()).build());
        auteur.tracer("BILLET_" + dto.type(), "BilletEleve", b.getId(), null, ElevesPresents.nom(e) + (motif ? " : " + b.getMotif() : ""));
        return b.getId();
    }

    @Transactional(readOnly = true)
    public byte[] pdf(UUID id) {
        BilletEleve b = repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Billet", id));
        String classe = ElevesPresents.classe(eleves.parEleve(), b.getEleve().getId());
        String titre = switch (b.getType()) {
            case ENTREE -> "Billet d'entrée";
            case SORTIE -> "Billet de sortie";
            case RETARD -> "Billet de retard";
        };
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            try (PagePdf page = new PagePdf(document, new PDRectangle(PDRectangle.A6.getHeight(), PDRectangle.A6.getWidth()), titre)) {
                page.texte(etablissementRepository.findById(TenantContext.get()).orElseThrow().getNom(), PDType1Font.HELVETICA, 9);
                page.espace(6);
                page.centre(titre, PDType1Font.HELVETICA_BOLD, 15);
                page.espace(10);
                page.texte(ElevesPresents.nom(b.getEleve()) + (classe == null ? "" : ", " + classe), PDType1Font.HELVETICA_BOLD, 12);
                page.espace(4);
                page.texte("Le " + QUAND.format(b.getDateHeure()), PDType1Font.HELVETICA, 11);
                if (b.getMotif() != null) {
                    page.espace(4);
                    page.paragraphe("Motif : " + b.getMotif(), 11);
                }
                page.espace(16);
                page.texte("La surveillance" + (b.getEmisPar() == null ? "" : ", " + b.getEmisPar().getPrenom() + " " + b.getEmisPar().getNom()), PDType1Font.HELVETICA, 10);
            }
            document.save(sortie);
            return sortie.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException("Billet impossible à écrire", ex);
        }
    }

    /** Les derniers billets d'un élève, pour sa famille. */
    @Transactional(readOnly = true)
    public List<BilletDto> deLEleve(UUID eleveId) {
        return presenter(repository.findFirst20ByEleveIdOrderByDateHeureDesc(eleveId));
    }
}
