package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.storage.StorageService;
import com.gestionscolaire.universite.model.Diffusion;
import com.gestionscolaire.universite.model.EtatExemplaire;
import com.gestionscolaire.universite.model.Exemplaire;
import com.gestionscolaire.universite.model.GenreOuvrage;
import com.gestionscolaire.universite.model.Memoire;
import com.gestionscolaire.universite.model.Ouvrage;
import com.gestionscolaire.universite.model.Pret;
import com.gestionscolaire.universite.model.Reservation;
import com.gestionscolaire.universite.model.VersionMemoire;
import com.gestionscolaire.universite.repository.ExemplaireRepository;
import com.gestionscolaire.universite.repository.MemoireRepository;
import com.gestionscolaire.universite.repository.OuvrageRepository;
import com.gestionscolaire.universite.repository.PretRepository;
import com.gestionscolaire.universite.repository.ReservationRepository;
import com.gestionscolaire.universite.repository.SoutenanceRepository;
import com.gestionscolaire.universite.repository.VersionMemoireRepository;
import com.gestionscolaire.universite.web.BibliothequeDtos.AjoutExemplairesDto;
import com.gestionscolaire.universite.web.BibliothequeDtos.CatalogageMemoireDto;
import com.gestionscolaire.universite.web.BibliothequeDtos.CatalogueDto;
import com.gestionscolaire.universite.web.BibliothequeDtos.DiffusionDto;
import com.gestionscolaire.universite.web.BibliothequeDtos.ExemplaireDto;
import com.gestionscolaire.universite.web.BibliothequeDtos.MemoireACataloguerDto;
import com.gestionscolaire.universite.web.BibliothequeDtos.OuvrageDetailDto;
import com.gestionscolaire.universite.web.BibliothequeDtos.OuvrageSaisieDto;
import com.gestionscolaire.universite.web.BibliothequeDtos.PretDto;
import com.gestionscolaire.universite.web.BibliothequeDtos.ReservationDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Catalogue : ouvrages, exemplaires, mémoires soutenus et documents numériques (EF-BIB-01 et 06). */
@Service
@RequiredArgsConstructor
@Transactional
public class CatalogueService {

    private static final String DOSSIER = "universite-bibliotheque";
    private static final String PREFIXE = "BIB";
    private static final int PAR_PAGE = 20;

    private final OuvrageRepository ouvrageRepository;
    private final ExemplaireRepository exemplaireRepository;
    private final PretRepository pretRepository;
    private final ReservationRepository reservationRepository;
    private final MemoireRepository memoireRepository;
    private final VersionMemoireRepository versionRepository;
    private final SoutenanceRepository soutenanceRepository;
    private final MemoireService memoireService;
    private final ReservationService reservations;
    private final VueBibliotheque vue;
    private final PieceDeposee pieceDeposee;
    private final StorageService storageService;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    /** Chaque mot doit se trouver dans le titre, les auteurs, les sujets, la cote ou l'ISBN. Seule la bibliothèque voit les ouvrages archivés. */
    @Transactional(readOnly = true)
    public CatalogueDto chercher(String texte, GenreOuvrage genre, boolean archives, int page) {
        UUID etablissement = TenantContext.get();
        boolean avecArchives = archives && vue.personnel();
        Specification<Ouvrage> filtre = (o, q, c) -> c.and(c.equal(o.get("etablissementId"), etablissement), c.equal(o.get("archive"), avecArchives));
        if (genre != null) {
            filtre = filtre.and((o, q, c) -> c.equal(o.get("genre"), genre));
        }
        for (String mot : ThemeProche.sansAccents(texte == null ? "" : texte).trim().split("\\s+")) {
            String motif = "%" + mot.replaceAll("[!%_]", "!$0") + "%";
            filtre = filtre.and((o, q, c) -> c.like(o.get("recherche"), motif, '!'));
        }
        Page<Ouvrage> trouves = ouvrageRepository.findAll(filtre, PageRequest.of(Math.max(page, 0), PAR_PAGE, Sort.by("titre", "id")));
        return new CatalogueDto(trouves.getTotalElements(), PAR_PAGE, vue.ouvrages(trouves.getContent()));
    }

    @Transactional(readOnly = true)
    public OuvrageDetailDto detail(UUID id) {
        return detail(reservations.ouvrage(id));
    }

    private OuvrageDetailDto detail(Ouvrage o) {
        List<Exemplaire> exemplaires = exemplaireRepository.findByOuvrageIdInOrderByCode(List.of(o.getId()));
        Map<String, PretDto> prets = vue.prets(pretRepository.findByExemplaireIdInAndRenduLeIsNull(exemplaires.stream().map(Exemplaire::getId).toList()), p -> null).stream()
                .collect(Collectors.toMap(PretDto::code, Function.identity()));
        List<ReservationDto> demandes = vue.reservations(actives(o));
        Map<String, ReservationDto> misDeCote = demandes.stream().filter(r -> r.code() != null).collect(Collectors.toMap(ReservationDto::code, Function.identity()));
        return new OuvrageDetailDto(vue.ouvrages(List.of(o)).get(0),
                exemplaires.stream().map(e -> new ExemplaireDto(e.getId(), e.getCode(), e.getEtat(), prets.get(e.getCode()), misDeCote.get(e.getCode()))).toList(), demandes);
    }

    private List<Reservation> actives(Ouvrage o) {
        return reservationRepository.findByOuvrageIdInAndStatutInOrderByDemandeeLe(List.of(o.getId()), VueBibliotheque.ACTIVES);
    }

    // --- Ouvrages ---

    public OuvrageDetailDto creer(OuvrageSaisieDto dto) {
        Ouvrage o = Ouvrage.builder().diffusion(Diffusion.LIBRE).creeLe(LocalDateTime.now()).build();
        remplir(o, dto);
        contexte.tracer("AJOUT_OUVRAGE", "Ouvrage", o.getId(), null, decrire(o));
        return detail(o);
    }

    public OuvrageDetailDto modifier(UUID id, OuvrageSaisieDto dto) {
        contexte.verrouiller(ReservationService.VERROU);
        Ouvrage o = reservations.ouvrage(id);
        String avant = decrire(o);
        if (o.getMemoireId() != null && dto.genre() != GenreOuvrage.MEMOIRE) {
            throw new RegleGestionException("Ce mémoire a été soutenu dans DoniSo : il garde son genre.");
        }
        if (dto.genre() == GenreOuvrage.NUMERIQUE && !exemplaireRepository.findByOuvrageIdInOrderByCode(List.of(id)).isEmpty()) {
            throw new RegleGestionException("Cet ouvrage a des exemplaires : il n'est pas seulement numérique.");
        }
        remplir(o, dto);
        exigerSansAttente(o);
        contexte.tracer("MODIFICATION_OUVRAGE", "Ouvrage", id, avant, decrire(o));
        return detail(o);
    }

    private void remplir(Ouvrage o, OuvrageSaisieDto dto) {
        String isbn = isbn(dto.isbn());
        if (isbn != null && !isbn.equals(o.getIsbn()) && ouvrageRepository.existsByEtablissementIdAndIsbnAndArchiveFalse(TenantContext.get(), isbn)) {
            throw new RegleGestionException("L'ISBN " + isbn + " est déjà au catalogue : ajoutez un exemplaire à cet ouvrage.");
        }
        o.setGenre(dto.genre());
        o.setTitre(uneLigne(dto.titre()));
        o.setAuteurs(uneLigne(dto.auteurs()));
        o.setSujets(uneLigne(dto.sujets()));
        o.setCote(uneLigne(dto.cote()));
        o.setEditeur(uneLigne(dto.editeur()));
        o.setAnnee(dto.annee());
        o.setIsbn(isbn);
        o.setResume(AdmissionService.vide(dto.resume()));
        o.setSurPlace(dto.surPlace());
        o.setLien(AdmissionService.vide(dto.lien()));
        if (o.getMemoireId() == null && dto.diffusion() != null) {
            o.setDiffusion(dto.diffusion());
        }
        ranger(o);
    }

    private void ranger(Ouvrage o) {
        o.setRecherche(ThemeProche.sansAccents(Stream.of(o.getTitre(), o.getAuteurs(), o.getSujets(), o.getCote(), o.getIsbn()).filter(Objects::nonNull).collect(Collectors.joining(" "))));
        ouvrageRepository.saveAndFlush(o);
    }

    /** ISBN de 10 ou 13 caractères, ISSN de 8 ; les tirets et les espaces ne comptent pas. */
    private static String isbn(String saisi) {
        String isbn = saisi == null ? "" : saisi.replaceAll("[\\s-]", "").toUpperCase();
        if (isbn.isEmpty()) {
            return null;
        }
        if (!isbn.matches("\\d{7}[\\dX]|\\d{9}[\\dX]|\\d{13}")) {
            throw new RegleGestionException("L'ISBN a 10 ou 13 chiffres, l'ISSN d'une revue en a 8.");
        }
        return isbn;
    }

    private static String uneLigne(String texte) {
        String net = AdmissionService.vide(texte);
        return net == null ? null : net.replaceAll("\\s+", " ");
    }

    /** Un ouvrage qui ne s'emprunte plus ne laisse personne attendre pour rien. */
    private void exigerSansAttente(Ouvrage o) {
        if (reservations.empechement(o).isPresent() && !actives(o).isEmpty()) {
            throw new RegleGestionException("Des lecteurs ont réservé cet ouvrage : annulez d'abord leurs réservations.");
        }
    }

    public OuvrageDetailDto archiver(UUID id, boolean archive) {
        contexte.verrouiller(ReservationService.VERROU);
        Ouvrage o = reservations.ouvrage(id);
        List<UUID> exemplaires = exemplaireRepository.findByOuvrageIdInOrderByCode(List.of(id)).stream().map(Exemplaire::getId).toList();
        if (archive && !pretRepository.findByExemplaireIdInAndRenduLeIsNull(exemplaires).isEmpty()) {
            throw new RegleGestionException("Des exemplaires sont encore chez des lecteurs.");
        }
        o.setArchive(archive);
        exigerSansAttente(o);
        ouvrageRepository.saveAndFlush(o);
        contexte.tracer(archive ? "ARCHIVAGE_OUVRAGE" : "RETOUR_AU_CATALOGUE", "Ouvrage", id, null, decrire(o));
        return detail(o);
    }

    private static String decrire(Ouvrage o) {
        return o.getCote() + " ; " + o.getTitre() + " ; " + o.getAuteurs() + (o.isSurPlace() ? " ; sur place" : "") + (o.getDiffusion() == null ? "" : " ; " + o.getDiffusion());
    }

    // --- Exemplaires ---

    public OuvrageDetailDto ajouter(UUID id, AjoutExemplairesDto dto) {
        contexte.verrouiller(ReservationService.VERROU);
        Ouvrage o = reservations.ouvrage(id);
        if (o.getGenre() == GenreOuvrage.NUMERIQUE || o.isArchive()) {
            throw new RegleGestionException(o.isArchive() ? "Cet ouvrage n'est plus au catalogue." : "Une ressource numérique n'a pas d'exemplaire.");
        }
        String code = AdmissionService.vide(dto.code());
        if (code != null) {
            if (dto.nombre() > 1) {
                throw new RegleGestionException("Un code ne sert qu'à un exemplaire : ajoutez-les un par un.");
            }
            if (code.toUpperCase().startsWith(PREFIXE + "-")) {
                throw new RegleGestionException("Les codes « " + PREFIXE + "- » sont donnés par DoniSo : laissez le code vide.");
            }
            if (exemplaireRepository.findByEtablissementIdAndCodeIgnoreCase(TenantContext.get(), code).isPresent()) {
                throw new RegleGestionException("Le code « " + code + " » est déjà pris.");
            }
        }
        for (int i = 0; i < dto.nombre(); i++) {
            Exemplaire e = exemplaireRepository.saveAndFlush(Exemplaire.builder().ouvrageId(id).code(code != null ? code : contexte.numeroSuivant(PREFIXE, exemplaireRepository::dernierNumero))
                    .etat(EtatExemplaire.EN_SERVICE).ajouteLe(LocalDateTime.now()).build());
            reservations.attribuer(e.getId());
        }
        return detail(o);
    }

    /** Retire un exemplaire abîmé ou égaré, ou le remet en service. */
    public OuvrageDetailDto changerEtat(UUID exemplaireId, EtatExemplaire etat) {
        contexte.verrouiller(ReservationService.VERROU);
        Exemplaire e = exemplaireRepository.findById(exemplaireId).orElseThrow(() -> new ResourceNotFoundException("Exemplaire", exemplaireId));
        securityService.verifierMemeEtablissement(e.getEtablissementId());
        Optional<Pret> pret = pretRepository.findByExemplaireIdInAndRenduLeIsNull(List.of(exemplaireId)).stream().findFirst();
        if (pret.isPresent()) {
            throw new RegleGestionException("L'exemplaire " + e.getCode() + " est chez un lecteur : passez par la page des prêts.");
        }
        String avant = e.getEtat().name();
        e.setEtat(etat);
        exemplaireRepository.saveAndFlush(e);
        contexte.tracer("ETAT_EXEMPLAIRE", "Exemplaire", exemplaireId, avant, e.getCode() + " ; " + etat);
        if (etat == EtatExemplaire.EN_SERVICE) {
            reservations.attribuer(exemplaireId);
        } else {
            reservations.liberer(exemplaireId);
        }
        return detail(reservations.ouvrage(e.getOuvrageId()));
    }

    // --- Mémoires soutenus (EF-STG-09) ---

    @Transactional(readOnly = true)
    public List<MemoireACataloguerDto> memoires() {
        return ouvrageRepository.memoiresACataloguer(TenantContext.get()).stream()
                .map(m -> new MemoireACataloguerDto(m.getId(), m.getTheme(), VueMemoire.nom(memoireService.etudiant(m)), annee(m), m.getDiffusion(), m.getTransmisLe())).toList();
    }

    private Integer annee(Memoire m) {
        return soutenanceRepository.findById(m.getId()).map(s -> s.getDebut().getYear()).orElse(null);
    }

    public OuvrageDetailDto cataloguer(UUID memoireId, CatalogageMemoireDto dto) {
        contexte.verrouiller(ReservationService.VERROU);
        Memoire m = ouvrageRepository.memoiresACataloguer(TenantContext.get()).stream().filter(x -> x.getId().equals(memoireId)).findFirst()
                .orElseThrow(() -> new RegleGestionException("Ce mémoire est déjà au catalogue, ou n'a pas encore été remis à la bibliothèque."));
        Ouvrage o = Ouvrage.builder().genre(GenreOuvrage.MEMOIRE).titre(m.getTheme()).auteurs(VueMemoire.nom(memoireService.etudiant(m))).annee(annee(m)).resume(m.getResume())
                .cote(uneLigne(dto.cote())).sujets(uneLigne(dto.sujets())).memoireId(memoireId).creeLe(LocalDateTime.now()).build();
        ranger(o);
        contexte.tracer("AJOUT_OUVRAGE", "Ouvrage", o.getId(), null, decrire(o));
        return detail(o);
    }

    /** L'auteur peut changer d'avis après la remise ; la bibliothèque note sa demande. */
    public OuvrageDetailDto changerAccord(UUID id, DiffusionDto dto) {
        contexte.verrouiller(ReservationService.VERROU);
        Ouvrage o = reservations.ouvrage(id);
        if (o.getMemoireId() == null) {
            throw new RegleGestionException("L'accord de l'auteur ne concerne que les mémoires soutenus dans DoniSo.");
        }
        Memoire m = memoireRepository.verrouiller(o.getMemoireId()).orElseThrow();
        String avant = m.getDiffusion().name();
        m.setDiffusion(dto.diffusion());
        m.setAccordLe(LocalDateTime.now());
        memoireRepository.saveAndFlush(m);
        exigerSansAttente(o);
        contexte.tracer("ACCORD_DIFFUSION", "Memoire", m.getId(), avant, dto.diffusion() + " ; " + dto.motif().trim());
        memoireService.informer(m, "Diffusion de votre mémoire", "La bibliothèque a modifié l'accès à votre mémoire : " + dto.motif().trim());
        return detail(o);
    }

    // --- Fichiers ---

    public OuvrageDetailDto joindre(UUID id, MultipartFile fichier) {
        Ouvrage o = reservations.ouvrage(id);
        if (o.getMemoireId() != null) {
            throw new RegleGestionException("Le fichier de ce mémoire est la version finale déposée par l'étudiant.");
        }
        String avant = o.getNomFichier();
        o.setFichier(pieceDeposee.rangerManuscrit(DOSSIER, fichier));
        o.setNomFichier(PieceDeposee.nomAffichable(fichier.getOriginalFilename(), "document.pdf"));
        ouvrageRepository.saveAndFlush(o);
        contexte.tracer("FICHIER_OUVRAGE", "Ouvrage", id, avant, o.getNomFichier());
        return detail(o);
    }

    @Transactional(readOnly = true)
    public AdmissionService.Fichier fichier(UUID id) {
        Ouvrage o = reservations.ouvrage(id);
        Diffusion diffusion = vue.diffusion(o);
        if (!VueBibliotheque.telechargeable(diffusion, vue.personnel())) {
            throw new RegleGestionException(diffusion == Diffusion.CONFIDENTIEL ? "Ce document est confidentiel : il ne se télécharge pas."
                    : "Ce document se lit à la bibliothèque : il ne se télécharge pas.");
        }
        if (o.getMemoireId() == null) {
            if (o.getFichier() == null) {
                throw new ResourceNotFoundException("Fichier", id);
            }
            return new AdmissionService.Fichier(o.getNomFichier(), o.getFichier(), storageService.lire(o.getFichier()));
        }
        VersionMemoire v = versionRepository.findByMemoireIdOrderByNumeroDesc(o.getMemoireId()).stream().filter(VersionMemoire::isFinale).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Fichier", id));
        return new AdmissionService.Fichier(v.getNomFichier(), v.getFichier(), storageService.lire(v.getFichier()));
    }
}
