package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.storage.StorageService;
import com.gestionscolaire.universite.model.CahierTexte;
import com.gestionscolaire.universite.model.Seance;
import com.gestionscolaire.universite.model.SupportCours;
import com.gestionscolaire.universite.repository.CahierTexteRepository;
import com.gestionscolaire.universite.repository.SupportCoursRepository;
import com.gestionscolaire.universite.service.ReferentielNotes.Cours;
import com.gestionscolaire.universite.web.CoursDtos.CahierSaisieDto;
import com.gestionscolaire.universite.web.CoursDtos.EspaceCoursDto;
import com.gestionscolaire.universite.web.CoursDtos.SupportSaisieDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Documents et cahier de textes, tenus par l'enseignant du cours (EF-CRS-01, 03 et 04). */
@Service
@RequiredArgsConstructor
@Transactional
public class ContenuCoursService {

    static final String DOSSIER = "universite-cours";

    private final SupportCoursRepository supportRepository;
    private final CahierTexteRepository cahierRepository;
    private final EspaceCours espace;
    private final CoursUniversitaireService cours;
    private final AnnonceCours annonce;
    private final AnneeUniversitaireService anneeService;
    private final PieceDeposee pieceDeposee;
    private final StorageService storageService;
    private final ContexteUniversite contexte;

    // --- Documents ---

    public EspaceCoursDto ajouterSupport(UUID anneeId, UUID ecId, SupportSaisieDto dto) {
        Cours c = ouvert(anneeId, ecId);
        SupportCours s = SupportCours.builder().anneeId(anneeId).ecCode(c.code()).auteurId(contexte.utilisateurId()).creeLe(LocalDateTime.now()).publieLe(LocalDateTime.now()).build();
        remplir(c, s, dto);
        contexte.tracer("AJOUT_SUPPORT_COURS", "SupportCours", s.getId(), null, decrire(s));
        annonce.annoncer(c, s);
        return cours.detail(c);
    }

    public EspaceCoursDto modifierSupport(UUID id, SupportSaisieDto dto) {
        SupportCours s = support(id);
        Cours c = espace.modifiable(s);
        String avant = decrire(s);
        remplir(c, s, dto);
        contexte.tracer("MODIFICATION_SUPPORT_COURS", "SupportCours", id, avant, decrire(s));
        annonce.annoncer(c, s);
        return cours.detail(c);
    }

    private void remplir(Cours c, SupportCours s, SupportSaisieDto dto) {
        espace.verifierCible(c, s, dto.groupeId(), dto.seanceId());
        s.setGroupeId(dto.groupeId());
        s.setSeanceId(dto.seanceId());
        s.setTitre(dto.titre().trim());
        s.setDescription(AdmissionService.vide(dto.description()));
        s.setLien(AdmissionService.vide(dto.lien()));
        if (dto.publieLe() != null) {
            verifierDansLAnnee(c, dto.publieLe().toLocalDate(), "La date de publication");
            s.setPublieLe(dto.publieLe());
        } else if (s.getPublieLe().isAfter(LocalDateTime.now())) {
            s.setPublieLe(LocalDateTime.now());
        }
        if (dto.fichier() != null && !dto.fichier().isEmpty()) {
            PieceDeposee.FichierCours f = pieceDeposee.rangerPourCours(DOSSIER, dto.fichier(), cours.tailles().getSupportMo());
            s.setFichier(f.chemin());
            s.setNomFichier(f.nom());
            s.setPoids(f.poids());
        }
        if (s.getFichier() == null && s.getLien() == null) {
            throw new RegleGestionException("Joignez un document ou indiquez un lien.");
        }
        supportRepository.saveAndFlush(s);
    }

    public EspaceCoursDto retirerSupport(UUID id) {
        SupportCours s = support(id);
        Cours c = espace.modifiable(s);
        supportRepository.delete(s);
        supportRepository.flush();
        contexte.tracer("RETRAIT_SUPPORT_COURS", "SupportCours", id, decrire(s), null);
        return cours.detail(c);
    }

    @Transactional(readOnly = true)
    public AdmissionService.Fichier fichier(UUID id) {
        SupportCours s = support(id);
        espace.enseignement(s);
        return lire(s);
    }

    /** Refusé à qui n'est pas inscrit au cours, et avant la date de publication. */
    @Transactional(readOnly = true)
    public AdmissionService.Fichier fichierPourEtudiant(UUID id) {
        SupportCours s = support(id);
        espace.suivi(s);
        if (s.getPublieLe().isAfter(LocalDateTime.now())) {
            throw new ResourceNotFoundException("Document", id);
        }
        return lire(s);
    }

    private AdmissionService.Fichier lire(SupportCours s) {
        if (s.getFichier() == null) {
            throw new ResourceNotFoundException("Document", s.getId());
        }
        return new AdmissionService.Fichier(s.getNomFichier(), s.getFichier(), storageService.lire(s.getFichier()));
    }

    private SupportCours support(UUID id) {
        return supportRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Document", id));
    }

    private static String decrire(SupportCours s) {
        return s.getEcCode() + " ; " + s.getTitre() + " ; " + (s.getNomFichier() == null ? s.getLien() : s.getNomFichier()) + " ; publié le " + s.getPublieLe().format(AnnonceCours.INSTANT);
    }

    // --- Cahier de textes ---

    public EspaceCoursDto ajouterAuCahier(UUID anneeId, UUID ecId, CahierSaisieDto dto) {
        Cours c = ouvert(anneeId, ecId);
        if (dto.seanceId() != null && cahierRepository.existsBySeanceId(dto.seanceId())) {
            throw new RegleGestionException("Cette séance est déjà au cahier de textes : modifiez-la.");
        }
        CahierTexte x = CahierTexte.builder().anneeId(anneeId).ecCode(c.code()).auteurId(contexte.utilisateurId()).creeLe(LocalDateTime.now()).build();
        remplir(c, x, dto);
        contexte.tracer("AJOUT_CAHIER_TEXTES", "CahierTexte", x.getId(), null, decrire(x));
        return cours.detail(c);
    }

    public EspaceCoursDto modifierCahier(UUID id, CahierSaisieDto dto) {
        CahierTexte x = page(id);
        Cours c = espace.modifiable(x);
        if (dto.seanceId() != null && !dto.seanceId().equals(x.getSeanceId()) && cahierRepository.existsBySeanceId(dto.seanceId())) {
            throw new RegleGestionException("Cette séance est déjà au cahier de textes.");
        }
        String avant = decrire(x);
        remplir(c, x, dto);
        contexte.tracer("MODIFICATION_CAHIER_TEXTES", "CahierTexte", id, avant, decrire(x));
        return cours.detail(c);
    }

    private void remplir(Cours c, CahierTexte x, CahierSaisieDto dto) {
        Seance seance = espace.verifierCible(c, x, dto.groupeId(), dto.seanceId());
        LocalDate jour = seance != null ? seance.getDebut().toLocalDate() : dto.seanceId() != null ? x.getJour() : dto.jour();
        if (jour == null) {
            throw new RegleGestionException("Choisissez une séance ou indiquez le jour.");
        }
        if (jour.isAfter(LocalDate.now()) || seance != null && seance.getDebut().isAfter(LocalDateTime.now())) {
            throw new RegleGestionException("Ce cours n'a pas encore eu lieu : le cahier de textes se remplit après.");
        }
        verifierDansLAnnee(c, jour, "Le jour");
        String travail = AdmissionService.vide(dto.travail());
        if (travail != null) {
            if (dto.travailPour() == null) {
                throw new RegleGestionException("Indiquez pour quand le travail est demandé.");
            }
            if (dto.travailPour().isBefore(jour)) {
                throw new RegleGestionException("Le travail ne peut pas être demandé pour avant le cours.");
            }
            verifierDansLAnnee(c, dto.travailPour(), "La date du travail demandé");
        }
        x.setSeanceId(dto.seanceId());
        x.setGroupeId(dto.groupeId());
        x.setJour(jour);
        x.setContenu(dto.contenu().trim());
        x.setTravail(travail);
        x.setTravailPour(travail == null ? null : dto.travailPour());
        cahierRepository.saveAndFlush(x);
    }

    public EspaceCoursDto retirerDuCahier(UUID id) {
        CahierTexte x = page(id);
        Cours c = espace.modifiable(x);
        cahierRepository.delete(x);
        cahierRepository.flush();
        contexte.tracer("RETRAIT_CAHIER_TEXTES", "CahierTexte", id, decrire(x), null);
        return cours.detail(c);
    }

    private CahierTexte page(UUID id) {
        return cahierRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Page du cahier de textes", id));
    }

    private static String decrire(CahierTexte x) {
        return x.getEcCode() + " ; " + x.getJour().format(ControlePlanning.DATE) + " ; " + x.getContenu() + (x.getTravail() == null ? "" : " ; à faire : " + x.getTravail());
    }

    // --- Commun ---

    private Cours ouvert(UUID anneeId, UUID ecId) {
        Cours c = espace.enseignement(anneeId, ecId).cours();
        anneeService.nonCloturee(anneeId);
        return c;
    }

    static void verifierDansLAnnee(Cours c, LocalDate date, String quoi) {
        if (date.isBefore(c.annee().getDateDebut()) || date.isAfter(c.annee().getDateFin())) {
            throw new RegleGestionException(quoi + " doit être dans l'année académique, du " + c.annee().getDateDebut().format(ControlePlanning.DATE) + " au "
                    + c.annee().getDateFin().format(ControlePlanning.DATE) + ".");
        }
    }
}
