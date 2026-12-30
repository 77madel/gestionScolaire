package com.gestionscolaire.personnel;

import com.gestionscolaire.acces.DetenteursDroit;
import com.gestionscolaire.acces.DroitEcole;
import com.gestionscolaire.dto.PersonnelDtos.*;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.fichier.DocumentRecu;
import com.gestionscolaire.frais.Francs;
import com.gestionscolaire.model.ContratPersonnel;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.PiecePersonnel;
import com.gestionscolaire.model.enums.TypeContrat;
import com.gestionscolaire.repository.ContratPersonnelRepository;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.PiecePersonnelRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.storage.StorageService;
import com.gestionscolaire.viescolaire.ReglagesVieScolaire;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Contrats et pièces des enseignants, avec un rappel avant leur fin (PER-01, PER-05). */
@Service
@RequiredArgsConstructor
@Transactional
public class ContratsPersonnel {

    private static final int DERNIERS_JOURS = 7;

    private final ContratPersonnelRepository repository;
    private final PiecePersonnelRepository pieceRepository;
    private final EnseignantRepository enseignantRepository;
    private final ReglagesVieScolaire reglages;
    private final StorageService stockage;
    private final DetenteursDroit personnel;
    private final AuteurCourant auteur;

    /** Papier gardé avec son nom d'origine. */
    public record Papier(String nom, String chemin, byte[] contenu) {
    }

    @Transactional(readOnly = true)
    public DossierPersonnelDto dossier(UUID enseignantId) {
        enseignant(enseignantId);
        return new DossierPersonnelDto(repository.findByEnseignantIdOrderByDateDebutDesc(enseignantId).stream().map(c -> new ContratDto(c.getId(), c.getType(), c.getDateDebut(), c.getDateFin(), c.getNomFichier())).toList(),
                pieceRepository.findByEnseignantIdOrderByLibelle(enseignantId).stream().map(p -> new PiecePersonnelDto(p.getId(), p.getLibelle(), p.getExpireLe(), p.getNomFichier())).toList());
    }

    // --- Contrats ---

    public UUID ajouter(UUID enseignantId, ContratSaisiDto dto) {
        return enregistrer(ContratPersonnel.builder().enseignant(enseignant(enseignantId)).build(), dto);
    }

    public void modifier(UUID id, ContratSaisiDto dto) {
        enregistrer(contrat(id), dto);
    }

    private UUID enregistrer(ContratPersonnel c, ContratSaisiDto dto) {
        if (dto.dateFin() != null && dto.dateFin().isBefore(dto.dateDebut())) {
            throw new RegleGestionException("Le contrat doit finir après son début.");
        }
        if (dto.type() == TypeContrat.CDD && dto.dateFin() == null) {
            throw new RegleGestionException("Un contrat à durée déterminée a une date de fin.");
        }
        for (ContratPersonnel autre : repository.findByEnseignantIdOrderByDateDebutDesc(c.getEnseignant().getId())) {
            if (!autre.getId().equals(c.getId()) && (dto.dateFin() == null || !autre.getDateDebut().isAfter(dto.dateFin())) && (autre.getDateFin() == null || !autre.getDateFin().isBefore(dto.dateDebut()))) {
                throw new RegleGestionException("Un autre contrat couvre déjà ces dates, à partir du " + Francs.DATE.format(autre.getDateDebut()) + ". Donnez-lui d'abord une date de fin.");
            }
        }
        if (dto.dateFin() == null || !dto.dateFin().equals(c.getDateFin())) {
            c.setDernierRappel(null);
        }
        c.setType(dto.type());
        c.setDateDebut(dto.dateDebut());
        c.setDateFin(dto.dateFin());
        repository.save(c);
        auteur.tracer("CONTRAT_PERSONNEL", "Enseignant", c.getEnseignant().getId(), null, dto.type() + " à partir du " + Francs.DATE.format(dto.dateDebut()));
        return c.getId();
    }

    public void supprimerContrat(UUID id) {
        ContratPersonnel c = contrat(id);
        repository.delete(c);
        auteur.tracer("CONTRAT_SUPPRIME", "Enseignant", c.getEnseignant().getId(), c.getType() + " à partir du " + Francs.DATE.format(c.getDateDebut()), null);
    }

    public void joindreAuContrat(UUID id, MultipartFile fichier) {
        ContratPersonnel c = contrat(id);
        c.setFichier(DocumentRecu.garder(stockage, "personnel", fichier));
        c.setNomFichier(DocumentRecu.nom(fichier));
    }

    // --- Pièces ---

    public UUID ajouter(UUID enseignantId, PieceSaisieDto dto) {
        return enregistrer(PiecePersonnel.builder().enseignant(enseignant(enseignantId)).build(), dto);
    }

    public void modifier(UUID id, PieceSaisieDto dto) {
        enregistrer(piece(id), dto);
    }

    private UUID enregistrer(PiecePersonnel p, PieceSaisieDto dto) {
        if (dto.expireLe() == null || !dto.expireLe().equals(p.getExpireLe())) {
            p.setDernierRappel(null);
        }
        p.setLibelle(dto.libelle().trim());
        p.setExpireLe(dto.expireLe());
        return pieceRepository.save(p).getId();
    }

    public void supprimerPiece(UUID id) {
        PiecePersonnel p = piece(id);
        pieceRepository.delete(p);
        auteur.tracer("PIECE_PERSONNEL_SUPPRIMEE", "Enseignant", p.getEnseignant().getId(), p.getLibelle(), null);
    }

    public void joindreALaPiece(UUID id, MultipartFile fichier) {
        PiecePersonnel p = piece(id);
        p.setFichier(DocumentRecu.garder(stockage, "personnel", fichier));
        p.setNomFichier(DocumentRecu.nom(fichier));
    }

    /** Contrat ou pièce. enseignantId : seulement si c'est le sien. */
    @Transactional(readOnly = true)
    public Papier papier(UUID id, UUID enseignantId) {
        ContratPersonnel c = repository.findById(id).orElse(null);
        PiecePersonnel p = c == null ? piece(id) : null;
        Enseignant e = c == null ? p.getEnseignant() : c.getEnseignant();
        String chemin = c == null ? p.getFichier() : c.getFichier();
        if (chemin == null || enseignantId != null && !enseignantId.equals(e.getId())) {
            throw new ResourceNotFoundException("Document", id);
        }
        return new Papier(c == null ? p.getNomFichier() : c.getNomFichier(), chemin, stockage.lire(chemin));
    }

    // --- Échéances ---

    /** Ce qui finit bientôt ou est fini depuis moins d'un an sans être remplacé. */
    @Transactional(readOnly = true)
    public List<EcheancePersonnelDto> echeances() {
        LocalDate jour = LocalDate.now(), du = jour.minusYears(1), au = jour.plusDays(reglages.courant().getAlerteContratJours());
        List<EcheancePersonnelDto> liste = new ArrayList<>();
        repository.finissant(TenantContext.get(), du, au).forEach(c -> liste.add(new EcheancePersonnelDto(c.getEnseignant().getId(), nom(c.getEnseignant()), "Contrat", c.getDateFin())));
        pieceRepository.expirant(TenantContext.get(), du, au).forEach(p -> liste.add(new EcheancePersonnelDto(p.getEnseignant().getId(), nom(p.getEnseignant()), p.getLibelle(), p.getExpireLe())));
        liste.sort(Comparator.comparing(EcheancePersonnelDto::le));
        return liste;
    }

    /** Chaque matin : un rappel au délai choisi par l'école, puis un autre la dernière semaine. */
    public void rappeler() {
        LocalDate jour = LocalDate.now(), au = jour.plusDays(reglages.courant().getAlerteContratJours());
        List<String> lignes = new ArrayList<>();
        for (ContratPersonnel c : repository.finissant(TenantContext.get(), jour, au)) {
            if (aRappeler(c.getDernierRappel(), jour, c.getDateFin())) {
                c.setDernierRappel((int) ChronoUnit.DAYS.between(jour, c.getDateFin()));
                lignes.add("contrat de " + nom(c.getEnseignant()) + " le " + Francs.DATE.format(c.getDateFin()));
            }
        }
        for (PiecePersonnel p : pieceRepository.expirant(TenantContext.get(), jour, au)) {
            if (aRappeler(p.getDernierRappel(), jour, p.getExpireLe())) {
                p.setDernierRappel((int) ChronoUnit.DAYS.between(jour, p.getExpireLe()));
                lignes.add(p.getLibelle() + " de " + nom(p.getEnseignant()) + " le " + Francs.DATE.format(p.getExpireLe()));
            }
        }
        if (!lignes.isEmpty()) {
            personnel.prevenir(DroitEcole.ENSEIGNANTS_GERER, "Contrats et pièces à renouveler", "Bientôt à la fin : " + String.join(" ; ", lignes.subList(0, Math.min(10, lignes.size()))) + (lignes.size() > 10 ? " ; et " + (lignes.size() - 10) + " autres" : "") + ".",
                    "/ecole/personnel/echeances");
        }
    }

    private static boolean aRappeler(Integer dernier, LocalDate jour, LocalDate fin) {
        return dernier == null || dernier > DERNIERS_JOURS && ChronoUnit.DAYS.between(jour, fin) <= DERNIERS_JOURS;
    }

    static String nom(Enseignant e) {
        return e.getPrenom() + " " + e.getNom();
    }

    private Enseignant enseignant(UUID id) {
        return enseignantRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Enseignant", id));
    }

    private ContratPersonnel contrat(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Contrat", id));
    }

    private PiecePersonnel piece(UUID id) {
        return pieceRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Pièce", id));
    }
}
