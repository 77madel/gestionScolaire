package com.gestionscolaire.universite.service;

import com.gestionscolaire.service.ClasseurSimple;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.enums.Sexe;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.storage.StorageService;
import com.gestionscolaire.universite.model.Diplome;
import com.gestionscolaire.universite.model.DocumentOfficiel;
import com.gestionscolaire.universite.model.EtatDocument;
import com.gestionscolaire.universite.model.Formation;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.ModeleDocument;
import com.gestionscolaire.universite.model.Quitus;
import com.gestionscolaire.universite.model.SemestreReconnu;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.TypeDocument;
import com.gestionscolaire.universite.repository.DocumentOfficielRepository;
import com.gestionscolaire.universite.repository.FormationRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.QuitusRepository;
import com.gestionscolaire.universite.repository.SemestreReconnuRepository;
import com.gestionscolaire.universite.service.DossierDiplome.Dossier;
import com.gestionscolaire.universite.web.DiplomeDtos.CandidatDto;
import com.gestionscolaire.universite.web.DiplomeDtos.CandidatsDto;
import com.gestionscolaire.universite.web.DiplomeDtos.ContenuDocument;
import com.gestionscolaire.universite.web.DiplomeDtos.DocumentDto;
import com.gestionscolaire.universite.web.DiplomeDtos.EditionDto;
import com.gestionscolaire.universite.web.DiplomeDtos.ModeleDto;
import com.gestionscolaire.universite.web.DiplomeDtos.MonDocumentDto;
import com.gestionscolaire.universite.web.DiplomeDtos.ParcoursDto;
import com.gestionscolaire.universite.web.DiplomeDtos.QuitusSaisieDto;
import com.gestionscolaire.universite.web.DiplomeDtos.ReconnaissanceDto;
import com.gestionscolaire.universite.web.DiplomeDtos.RegistreDto;
import com.gestionscolaire.universite.web.DiplomeDtos.RemiseDto;
import com.gestionscolaire.universite.web.DiplomeDtos.SemestreDiplomeDto;
import com.gestionscolaire.universite.web.DiplomeDtos.SignataireDto;
import com.gestionscolaire.universite.web.DiplomeDtos.UeDiplomeDto;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.File;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** Attestations de réussite, diplômes et suppléments : contrôle, édition, remise, duplicata, annulation et registre (EF-DIP-02 à 09). */
@Service
@RequiredArgsConstructor
@Transactional
public class DiplomeService {

    private final DocumentOfficielRepository documentRepository;
    private final QuitusRepository quitusRepository;
    private final DettesBibliotheque dettes;
    private final SemestreReconnuRepository reconnuRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final FormationRepository formationRepository;
    private final DossierDiplome dossierDiplome;
    private final ModelesDiplome modeles;
    private final FondsDocument fonds;
    private final SignaturesDocument signatures;
    private final StructureService structureService;
    private final AnneeUniversitaireService anneeService;
    private final PlanningService planningService;
    private final JustificatifService justificatifService;
    private final StorageService storageService;
    private final SecurityService securityService;
    private final AccesPublic accesPublic;
    private final ContexteUniversite contexte;
    private final ObjectMapper json;

    /** Adresse du site : celle que le QR code ouvre. */
    @Value("${app.frontend-url}")
    private String adresseDuSite;

    // --- Contrôle avant l'édition (EF-DIP-06) ---

    /** Étudiants inscrits en dernière année de la formation. */
    @Transactional(readOnly = true)
    public CandidatsDto candidats(UUID anneeId, UUID formationId) {
        anneeService.annee(anneeId);
        Formation formation = structureService.formation(formationId);
        List<InscriptionUniversitaire> inscriptions = inscriptionRepository.findByAnneeIdAndFormationIdAndNiveauAndStatut(anneeId, formationId, dernierNiveau(formation), StatutInscription.VALIDEE);
        return new CandidatsDto(dossierDiplome.dossiers(formation, inscriptions, modeles.reglage()).stream().map(Dossier::dto).toList(), modeles.valides().keySet().stream().sorted().toList(),
                formation.getCompetences());
    }

    private static int dernierNiveau(Formation formation) {
        return (formation.getNombreSemestres() + 1) / 2;
    }

    public void noterQuitus(QuitusSaisieDto dto) {
        if (!modeles.reglage().quitus().contains(dto.service())) {
            throw new RegleGestionException("« " + dto.service() + " » n'est plus dans les règles des diplômes.");
        }
        boolean bibliotheque = dto.donne() && DettesBibliotheque.estBibliotheque(dto.service());
        if (bibliotheque) {
            contexte.verrouiller(ReservationService.VERROU);
        }
        contexte.verrouiller("diplomes");
        for (InscriptionUniversitaire i : inscriptions(dto.inscriptionIds())) {
            if (bibliotheque) {
                dettes.exigerAucune(i.getEleveId());
            }
            Quitus actuel = quitusRepository.findByFormationIdAndEleveIdIn(i.getFormationId(), List.of(i.getEleveId())).stream().filter(q -> q.getService().equals(dto.service())).findFirst()
                    .orElse(null);
            if (dto.donne() == (actuel != null)) {
                continue;
            }
            if (dto.donne()) {
                actuel = quitusRepository.saveAndFlush(Quitus.builder().eleveId(i.getEleveId()).formationId(i.getFormationId()).service(dto.service()).donneLe(LocalDateTime.now())
                        .enregistreParId(contexte.utilisateurId()).build());
            } else {
                exigerAucunDocument(i);
                quitusRepository.delete(actuel);
            }
            contexte.tracer(dto.donne() ? "QUITUS_RECU" : "QUITUS_RETIRE", "Eleve", i.getEleveId(), null, dto.service());
        }
    }

    /** Admet un semestre acquis avant DoniSo ou ailleurs. Un échec prononcé ici ne se contourne pas ainsi. */
    public void reconnaitre(ReconnaissanceDto dto) {
        contexte.verrouiller("diplomes");
        for (InscriptionUniversitaire i : inscriptions(dto.inscriptionIds())) {
            Formation formation = structureService.formation(i.getFormationId());
            Dossier dossier = dossierDiplome.dossiers(formation, List.of(i), modeles.reglage()).get(0);
            for (int numero : dto.semestres().stream().distinct().toList()) {
                SemestreDiplomeDto semestre = dossier.dto().semestres().stream().filter(s -> s.semestre() == numero).findFirst()
                        .orElseThrow(() -> new RegleGestionException("Cette formation n'a pas de semestre " + numero + "."));
                if (!semestre.reconnaissable()) {
                    throw new RegleGestionException("Le semestre " + numero + " de " + nom(dossier.eleve()) + (semestre.blocage() == null ? " est déjà acquis." : " a été jugé dans DoniSo : seul un jury peut changer ce résultat."));
                }
                reconnuRepository.saveAndFlush(SemestreReconnu.builder().eleveId(i.getEleveId()).formationId(formation.getId()).semestre(numero).moyenne(dto.moyenne())
                        .reference(dto.reference().trim()).reconnuLe(LocalDateTime.now()).reconnuParId(contexte.utilisateurId()).build());
                contexte.tracer("RECONNAISSANCE_SEMESTRE", "Eleve", i.getEleveId(), null, formation.getCode() + " semestre " + numero + " ; " + dto.reference().trim());
            }
        }
    }

    public void retirerReconnaissance(UUID id) {
        SemestreReconnu r = reconnuRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Semestre reconnu", id));
        securityService.verifierMemeEtablissement(r.getEtablissementId());
        contexte.verrouiller("diplomes");
        exigerAucunDocument(r.getEleveId(), r.getFormationId());
        reconnuRepository.delete(r);
        contexte.tracer("RETRAIT_RECONNAISSANCE", "Eleve", r.getEleveId(), "semestre " + r.getSemestre() + " ; " + r.getReference(), null);
    }

    private void exigerAucunDocument(InscriptionUniversitaire i) {
        exigerAucunDocument(i.getEleveId(), i.getFormationId());
    }

    private void exigerAucunDocument(UUID eleveId, UUID formationId) {
        documentRepository.findByEleveIdInAndEtat(List.of(eleveId), EtatDocument.VALIDE).stream().filter(d -> d.getFormationId().equals(formationId)).findFirst().ifPresent(d -> {
            throw new RegleGestionException("Le document " + d.getNumero() + " s'appuie sur cette information : annulez-le d'abord.");
        });
    }

    public void decrireCompetences(UUID formationId, String competences) {
        Formation formation = structureService.formation(formationId);
        String avant = formation.getCompetences();
        formation.setCompetences(AdmissionService.vide(competences));
        formationRepository.saveAndFlush(formation);
        contexte.tracer("COMPETENCES_FORMATION", "Formation", formationId, avant, formation.getCompetences());
    }

    // --- Édition ---

    /** Un document par étudiant, dans l'ordre alphabétique. Demander deux fois le même rend le même numéro. */
    public PlanningService.Document editer(EditionDto dto) {
        TypeDocument type = dto.type();
        ModeleDocument modele = modele(type);
        contexte.verrouiller("diplomes");
        List<InscriptionUniversitaire> inscriptions = inscriptions(dto.inscriptionIds());
        if (inscriptions.stream().map(InscriptionUniversitaire::getFormationId).distinct().count() > 1) {
            throw new RegleGestionException("Éditez une formation à la fois.");
        }
        Formation formation = structureService.formation(inscriptions.get(0).getFormationId());
        if (type == TypeDocument.SUPPLEMENT && formation.getCompetences() == null) {
            throw new RegleGestionException("Décrivez d'abord les compétences de cette formation : le supplément les reprend.");
        }
        List<Dossier> dossiers = dossierDiplome.dossiers(formation, inscriptions, modeles.reglage());
        List<String> refus = dossiers.stream().filter(d -> valide(d, type) == null).map(d -> refus(d, formation, type)).filter(Objects::nonNull).toList();
        if (!refus.isEmpty()) {
            throw new RegleGestionException(String.join(" ", refus.subList(0, Math.min(3, refus.size()))) + (refus.size() > 3 ? " Et " + (refus.size() - 3) + " autres dossiers." : ""));
        }
        List<DocumentOfficiel> documents = dossiers.stream().map(d -> valide(d, type) != null ? document(valide(d, type)) : emettre(type, d.eleve().getId(), formation.getId(),
                contenu(modeles.toDto(modele), formation, d), null)).toList();
        return produire(documents);
    }

    private static UUID valide(Dossier d, TypeDocument type) {
        return d.dto().documents().stream().filter(x -> x.type() == type).map(x -> x.id()).findFirst().orElse(null);
    }

    private static String refus(Dossier d, Formation formation, TypeDocument type) {
        if (d.inscription().getNiveau() != dernierNiveau(formation)) {
            return nom(d.eleve()) + " n'est pas en dernière année.";
        }
        if (!d.dto().bloquants().isEmpty()) {
            return nom(d.eleve()) + " : " + String.join(" ", d.dto().bloquants());
        }
        return type == TypeDocument.SUPPLEMENT && valide(d, TypeDocument.DIPLOME) == null ? nom(d.eleve()) + " : le diplôme doit être édité avant son supplément." : null;
    }

    private ModeleDocument modele(TypeDocument type) {
        ModeleDocument modele = modeles.valides().get(type);
        if (modele == null) {
            throw new RegleGestionException("La direction doit d'abord valider le modèle « " + type.getLibelle() + " ».");
        }
        return modele;
    }

    private DocumentOfficiel emettre(TypeDocument type, UUID eleveId, UUID formationId, ContenuDocument contenu, UUID remplace) {
        DocumentOfficiel d = documentRepository.saveAndFlush(DocumentOfficiel.builder().type(type).numero(contexte.numeroSuivant(type.getPrefixe(), documentRepository::dernierNumero))
                .signatureId(contenu.signataires().get(0).signatureId()).secondeSignatureId(contenu.signataires().size() < 2 ? null : contenu.signataires().get(1).signatureId())
                .fondId(contenu.maquette() == null ? null : contenu.maquette().fondId()).code(AccesPublic.tirerCode()).eleveId(eleveId).formationId(formationId).contenu(ecrire(contenu)).etat(EtatDocument.VALIDE).emisLe(LocalDateTime.now())
                .emisParId(contexte.utilisateurId()).remplaceId(remplace).build());
        contexte.tracer("EDITION_DOCUMENT", "DocumentOfficiel", d.getId(), null, d.getNumero() + ", " + contenu.matricule() + (contenu.duplicataDe() == null ? "" : ", duplicata de " + contenu.duplicataDe()));
        return d;
    }

    private ContenuDocument contenu(ModeleDto modele, Formation f, Dossier d) {
        Eleve e = d.eleve();
        Map<String, String> valeurs = new HashMap<>();
        valeurs.put("nom", e.getNom());
        valeurs.put("prenom", e.getPrenom());
        valeurs.put("ne", e.getSexe() == null ? "né(e)" : e.getSexe() == Sexe.F ? "née" : "né");
        valeurs.put("date_naissance", e.getDateNaissance().format(ControlePlanning.DATE));
        valeurs.put("lieu_naissance", e.getLieuNaissance());
        valeurs.put("matricule", e.getMatricule());
        valeurs.put("diplome", ModelesDiplome.diplome(f));
        valeurs.put("formation", f.getIntitule());
        valeurs.put("domaine", AdmissionService.vide(f.getDomaine()));
        valeurs.put("mention_formation", AdmissionService.vide(f.getMention()));
        valeurs.put("specialite", AdmissionService.vide(f.getSpecialite()));
        valeurs.put("mention", d.dto().mention());
        valeurs.put("moyenne", d.dto().moyenne() == null ? null : d.dto().moyenne().toPlainString().replace('.', ','));
        valeurs.put("credits", String.valueOf(d.dto().requis()));
        valeurs.put("annee", d.annee());
        valeurs.put("date_obtention", d.obtenuLe() == null ? null : d.obtenuLe().format(ControlePlanning.DATE));
        String universite = planningService.etablissement().getNom();
        valeurs.put("universite", universite);
        return new ContenuDocument(universite, modele.entete(), modele.titre(), ModelesDiplome.remplir(modele.corps(), valeurs), modele.paysage(), signataires(modele), e.getMatricule(), e.getNom(),
                e.getPrenom(), e.getDateNaissance(), e.getLieuNaissance(), ModelesDiplome.diplome(f), f.getIntitule(), d.annee(), d.obtenuLe(), d.dto().moyenne(), d.dto().mention(),
                d.dto().requis(), d.dto().semestres(), d.parcours().stream().map(i -> new ParcoursDto(anneeService.annee(i.getAnneeId()).getLibelle(), i.getNiveau())).toList(), f.getCompetences(), null,
                modele.maquette(), modele.maquette() == null ? null : valeurs);
    }

    private static List<SignataireDto> signataires(ModeleDto m) {
        return Stream.of(new SignataireDto(m.signataire(), m.fonction(), m.signatureId()), new SignataireDto(m.secondSignataire(), m.secondeFonction(), m.secondeSignatureId())).filter(s -> s.nom() != null).toList();
    }

    /** Montre un modèle avec un étudiant inventé, sans rien enregistrer. */
    @Transactional(readOnly = true)
    public PlanningService.Document apercu(ModeleDto dto) {
        Formation f = Formation.builder().diplome(Diplome.LICENCE).intitule("Licence en informatique").domaine("Sciences et technologies").specialite("Génie logiciel")
                .competences("Concevoir et réaliser une application.\nTravailler en équipe.").nombreSemestres(6).build();
        Eleve e = Eleve.builder().matricule("EXEMPLE").nom("Diallo").prenom("Awa").sexe(Sexe.F).dateNaissance(LocalDate.of(2004, 5, 6)).lieuNaissance("Bamako").build();
        List<SemestreDiplomeDto> semestres = IntStream.rangeClosed(1, 6).mapToObj(s -> new SemestreDiplomeDto(s, 30, 30, new BigDecimal("14.20"), "PV-EXEMPLE", null, false, null,
                List.of(new UeDiplomeDto("UE" + s + "1", "Programmation", 18, new BigDecimal("14.20")), new UeDiplomeDto("UE" + s + "2", "Mathématiques", 12, new BigDecimal("14.20"))))).toList();
        CandidatDto candidat = new CandidatDto(null, e.getMatricule(), e.getNom(), e.getPrenom(), 180, 180,
                new BigDecimal("14.20"), "Bien", semestres, List.of(), List.of(), List.of());
        String annee = LocalDate.now().getYear() - 1 + "-" + LocalDate.now().getYear();
        ContenuDocument contenu = contenu(modeles.verifier(dto), f, new Dossier(null, e, candidat, LocalDate.now(), annee, List.of()));
        return DocumentDiplome.generer(List.of(new DocumentDiplome.Feuille("SPÉCIMEN", "XXXX-XXXX-XXXX", adresse("/#/document/EXEMPLE"), adresse("/#/verifier/" + accesPublic.identifiantPublic()),
                LocalDateTime.now(), contenu, dto.type())), logo(), this::fond, signatures::image, "apercu.pdf");
    }

    // --- Impression ---

    /** Réimprime des documents valables à l'identique : un lot reprend au document voulu (EF-DIP-09). */
    @Transactional(readOnly = true)
    public PlanningService.Document imprimer(Collection<UUID> ids) {
        List<DocumentOfficiel> documents = ids.stream().distinct().map(this::document).sorted(Comparator.comparing(DocumentOfficiel::getNumero)).toList();
        documents.stream().filter(d -> d.getEtat() != EtatDocument.VALIDE).findFirst().ifPresent(d -> {
            throw new RegleGestionException("Le document " + d.getNumero() + " n'est plus valable.");
        });
        return produire(documents);
    }

    private PlanningService.Document produire(List<DocumentOfficiel> documents) {
        String verification = adresse("/#/verifier/" + accesPublic.identifiantPublic());
        String nom = documents.size() == 1 ? documents.get(0).getNumero() : documents.get(0).getNumero() + "-et-" + (documents.size() - 1) + "-autres";
        return DocumentDiplome.generer(documents.stream().map(d -> new DocumentDiplome.Feuille(d.getNumero(), d.getCode(), adresse("/#/document/" + d.getCode()), verification, d.getEmisLe(),
                lire(d), d.getType())).toList(), logo(), this::fond, signatures::image, nom + ".pdf");
    }

    private String adresse(String page) {
        return adresseDuSite.replaceAll("/+$", "") + page;
    }

    private byte[] fond(UUID id) {
        return fonds.fond(id).getPdf();
    }

    private File logo() {
        Etablissement e = planningService.etablissement();
        File logo = e.getLogo() == null || e.getLogo().isBlank() ? null : storageService.resoudre(e.getLogo()).toFile();
        return logo != null && logo.isFile() ? logo : null;
    }

    // --- Registre (EF-DIP-05) ---

    /** Documents d'un type édités dans une année civile, dans l'ordre des numéros. */
    @Transactional(readOnly = true)
    public RegistreDto registre(TypeDocument type, int annee) {
        List<DocumentOfficiel> documents = contexte.perimetre().parFormation(documentRepository.findByEtablissementIdAndNumeroStartingWithOrderByNumero(TenantContext.get(),
                type.getPrefixe() + "-" + annee + "-"), DocumentOfficiel::getFormationId);
        return new RegistreDto(documentRepository.annees(TenantContext.get(), type), presenter(documents));
    }

    @Transactional(readOnly = true)
    public PlanningService.Document classeur(TypeDocument type, int annee) {
        List<List<String>> lignes = registre(type, annee).documents().stream().map(d -> Stream.of(d.numero(), switch (d.etat()) {
            case VALIDE -> "Valable";
            case REMPLACE -> "Remplacé";
            case ANNULE -> "Annulé";
        }, d.matricule(), d.nom(), d.prenom(), d.diplome(), d.formation(), d.annee(), d.mention(), String.join(", ", d.signataires()), d.emisLe().format(ControlePlanning.DATE),
                d.remplace(), d.remisLe() == null ? null : d.remisLe().format(ControlePlanning.DATE), d.remisA(), d.motif()).map(v -> v == null ? "" : v).toList()).toList();
        return new PlanningService.Document("registre-" + type.name().toLowerCase() + "s-" + annee + ".xlsx", ClasseurSimple.generer("Registre", List.of("Numéro", "État", "Matricule", "Nom",
                "Prénom", "Diplôme", "Formation", "Année académique", "Mention", "Signataires", "Édité le", "Duplicata de", "Remis le", "Remis à", "Motif"), lignes));
    }

    public DocumentDto remettre(UUID id, RemiseDto dto) {
        DocumentOfficiel d = verrouille(id);
        if (dto.le().isBefore(d.getEmisLe().toLocalDate()) || dto.le().isAfter(LocalDate.now())) {
            throw new RegleGestionException("La date de remise se place entre le " + d.getEmisLe().format(ControlePlanning.DATE) + " et aujourd'hui.");
        }
        String avant = d.getRemisLe() == null ? null : d.getRemisLe() + " à " + d.getRemisA();
        d.setRemisLe(dto.le());
        d.setRemisA(dto.a().trim());
        d.setRemisParId(contexte.utilisateurId());
        documentRepository.saveAndFlush(d);
        contexte.tracer("REMISE_DOCUMENT", "DocumentOfficiel", id, avant, d.getNumero() + " le " + dto.le() + " à " + d.getRemisA());
        return presenter(List.of(d)).get(0);
    }

    // --- Duplicata et annulation (EF-DIP-07) ---

    /** Même contenu sous un nouveau numéro, signé par les signataires actuels. L'ancien document cesse d'être valable. */
    public DocumentDto dupliquer(UUID id, String motif) {
        DocumentOfficiel ancien = verrouille(id);
        ModeleDto modele = modeles.toDto(modele(ancien.getType()));
        ContenuDocument c = lire(ancien);
        invalider(ancien, EtatDocument.REMPLACE, motif);
        return presenter(List.of(emettre(ancien.getType(), ancien.getEleveId(), ancien.getFormationId(), new ContenuDocument(c.universite(), c.entete(), c.titre(), c.corps(), c.paysage(),
                signataires(modele), c.matricule(), c.nom(), c.prenom(), c.dateNaissance(), c.lieuNaissance(), c.diplome(), c.formation(), c.annee(), c.obtenuLe(), c.moyenne(), c.mention(),
                c.credits(), c.semestres(), c.parcours(), c.competences(), c.duplicataDe() == null ? ancien.getNumero() : c.duplicataDe(),
                c.maquette(), c.valeurs()), ancien.getId()))).get(0);
    }

    /** Le supplément suit le sort de son diplôme. */
    public DocumentDto annuler(UUID id, String motif) {
        DocumentOfficiel d = verrouille(id);
        invalider(d, EtatDocument.ANNULE, motif);
        if (d.getType() == TypeDocument.DIPLOME) {
            documentRepository.findByEleveIdInAndEtat(List.of(d.getEleveId()), EtatDocument.VALIDE).stream()
                    .filter(s -> s.getType() == TypeDocument.SUPPLEMENT && s.getFormationId().equals(d.getFormationId())).forEach(s -> invalider(s, EtatDocument.ANNULE, motif));
        }
        return presenter(List.of(d)).get(0);
    }

    private void invalider(DocumentOfficiel d, EtatDocument etat, String motif) {
        d.setEtat(etat);
        d.setMotif(motif.trim());
        d.setAnnuleLe(LocalDateTime.now());
        d.setAnnuleParId(contexte.utilisateurId());
        documentRepository.saveAndFlush(d);
        contexte.tracer(etat == EtatDocument.ANNULE ? "ANNULATION_DOCUMENT" : "REMPLACEMENT_DOCUMENT", "DocumentOfficiel", d.getId(), null, d.getNumero() + " ; " + motif.trim());
    }

    // --- Étudiant ---

    @Transactional(readOnly = true)
    public List<MonDocumentDto> miens() {
        return documentsDe(justificatifService.etudiantConnecte().getId());
    }

    List<MonDocumentDto> documentsDe(UUID eleveId) {
        return documentRepository.findByEleveIdInAndEtat(List.of(eleveId), EtatDocument.VALIDE).stream()
                .sorted(Comparator.comparing(DocumentOfficiel::getEmisLe).reversed()).map(d -> {
                    ContenuDocument c = lire(d);
                    return new MonDocumentDto(d.getType(), d.getNumero(), c.diplome(), c.annee(), d.getEmisLe(), d.getRemisLe());
                }).toList();
    }

    // --- Outils ---

    private List<InscriptionUniversitaire> inscriptions(List<UUID> ids) {
        List<UUID> demandees = ids.stream().distinct().toList();
        List<InscriptionUniversitaire> inscriptions = inscriptionRepository.findAllById(demandees);
        if (inscriptions.size() < demandees.size() || inscriptions.stream().anyMatch(i -> i.getStatut() != StatutInscription.VALIDEE)) {
            throw new RegleGestionException("Une de ces inscriptions n'est plus validée : rechargez la page.");
        }
        inscriptions.forEach(i -> securityService.verifierMemeEtablissement(i.getEtablissementId()));
        return inscriptions;
    }

    private DocumentOfficiel document(UUID id) {
        DocumentOfficiel d = documentRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Document", id));
        securityService.verifierMemeEtablissement(d.getEtablissementId());
        return d;
    }

    private DocumentOfficiel verrouille(UUID id) {
        contexte.verrouiller("diplomes");
        DocumentOfficiel d = document(id);
        if (d.getEtat() != EtatDocument.VALIDE) {
            throw new RegleGestionException("Le document " + d.getNumero() + " n'est plus valable.");
        }
        return d;
    }

    private List<DocumentDto> presenter(List<DocumentOfficiel> documents) {
        Map<UUID, String> numeros = documentRepository.findAllById(documents.stream().map(DocumentOfficiel::getRemplaceId).filter(Objects::nonNull).toList()).stream()
                .collect(Collectors.toMap(DocumentOfficiel::getId, DocumentOfficiel::getNumero));
        Map<UUID, String> noms = documents.stream().flatMap(d -> Stream.of(d.getEmisParId(), d.getRemisParId(), d.getAnnuleParId())).filter(Objects::nonNull).distinct()
                .collect(Collectors.toMap(Function.identity(), contexte::nomComplet));
        return documents.stream().map(d -> {
            ContenuDocument c = lire(d);
            return new DocumentDto(d.getId(), d.getType(), d.getNumero(), d.getEtat(), c.matricule(), c.nom(), c.prenom(), c.diplome(), c.formation(), c.annee(), c.mention(),
                    c.signataires().stream().map(SignataireDto::nom).toList(), d.getEmisLe(), noms.get(d.getEmisParId()), numeros.get(d.getRemplaceId()), d.getRemisLe(), d.getRemisA(),
                    noms.get(d.getRemisParId()), d.getMotif(), d.getAnnuleLe(), noms.get(d.getAnnuleParId()));
        }).toList();
    }

    private static String nom(Eleve e) {
        return e.getPrenom() + " " + e.getNom();
    }

    private String ecrire(ContenuDocument contenu) {
        try {
            return json.writeValueAsString(contenu);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    ContenuDocument lire(DocumentOfficiel d) {
        try {
            return json.readValue(d.getContenu(), ContenuDocument.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
