package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.model.enums.StatutCompte;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.NotificationInterneRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.AffectationCours;
import com.gestionscolaire.universite.model.AnnonceUniversite;
import com.gestionscolaire.universite.model.CibleAnnonce;
import com.gestionscolaire.universite.model.Formation;
import com.gestionscolaire.universite.model.Groupe;
import com.gestionscolaire.universite.model.GroupeMembre;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.ModeleMessage;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.StatutMessage;
import com.gestionscolaire.universite.model.TypeMessage;
import com.gestionscolaire.universite.model.Unite;
import com.gestionscolaire.universite.repository.AffectationCoursRepository;
import com.gestionscolaire.universite.repository.AnnonceUniversiteRepository;
import com.gestionscolaire.universite.repository.GroupeMembreRepository;
import com.gestionscolaire.universite.repository.GroupeRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.MessageEnvoyeRepository;
import com.gestionscolaire.universite.service.Contacts.Personne;
import com.gestionscolaire.universite.web.MessageDtos.AnnonceSaisieDto;
import com.gestionscolaire.universite.web.MessageDtos.AnnonceUniversiteDto;
import com.gestionscolaire.universite.web.MessageDtos.ApercuAnnonceDto;
import com.gestionscolaire.universite.web.MessageDtos.ApercuDto;
import com.gestionscolaire.universite.web.UniversiteDto.FormationDto;
import com.gestionscolaire.universite.web.UniversiteDto.UniteDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Annonces à toute l'université, une faculté, un département, une formation ou un groupe (EF-POR-07). */
@Service
@RequiredArgsConstructor
@Transactional
public class AnnonceUniversiteService {

    private final AnnonceUniversiteRepository annonceRepository;
    private final MessageEnvoyeRepository messageRepository;
    private final NotificationInterneRepository notificationRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final GroupeRepository groupeRepository;
    private final GroupeMembreRepository membreRepository;
    private final AffectationCoursRepository affectationRepository;
    private final EleveRepository eleveRepository;
    private final EnseignantRepository enseignantRepository;
    private final AnneeUniversitaireService anneeService;
    private final StructureService structureService;
    private final SituationService situationService;
    private final MessageService messageService;
    private final Messagerie messagerie;
    private final Contacts contacts;
    private final AccesPublic accesPublic;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    /** formations : null pour toute l'université. */
    private record Cible(String libelle, Set<UUID> formations, Formation formation, Groupe groupe) {
    }

    private record Public(Cible cible, List<Personne> etudiants, List<Personne> enseignants) {

        List<Personne> tous() {
            List<Personne> tous = new ArrayList<>(etudiants);
            tous.addAll(enseignants);
            return tous;
        }
    }

    @Transactional(readOnly = true)
    public List<AnnonceUniversiteDto> lister(UUID anneeId) {
        anneeService.annee(anneeId);
        Perimetre perimetre = contexte.perimetre();
        UUID moi = contexte.utilisateurId();
        return presenter(annonceRepository.findByAnneeIdOrderByPublieeLeDesc(anneeId).stream()
                .filter(a -> !perimetre.limite() || a.getFormationId() != null && perimetre.contient(a.getFormationId()) || Objects.equals(a.getAuteurId(), moi)).toList());
    }

    /** À qui l'annonce ira et ce qu'elle coûtera en SMS, avant de l'envoyer. */
    @Transactional(readOnly = true)
    public ApercuAnnonceDto apercu(AnnonceSaisieDto dto) {
        Public p = destinataires(dto);
        List<Personne> tous = p.tous();
        ModeleMessage modele = messagerie.modele(TypeMessage.ANNONCE);
        String universite = accesPublic.nomUniversite();
        Messagerie.Avis avis = avis(dto);
        int sms = dto.parSms() ? tous.stream().filter(x -> x.telephone() != null).mapToInt(x -> TexteSms.segments(Messagerie.sms(modele, Messagerie.valeurs(x, avis, Map.of(), universite)))).sum() : 0;
        long nonJoints = tous.stream().filter(x -> x.compte() == null && !(dto.parEmail() && x.email() != null) && !(dto.parSms() && x.telephone() != null)).count();
        ApercuDto message = tous.isEmpty() ? null : MessageService.rendre(modele, Messagerie.valeurs(tous.get(0), avis, Map.of(), universite));
        return new ApercuAnnonceDto(p.cible().libelle(), p.etudiants().size(), p.enseignants().size(), dto.parEmail() ? (int) tous.stream().filter(x -> x.email() != null).count() : 0, sms,
                (int) nonJoints, messageService.smsRestants(), message);
    }

    public AnnonceUniversiteDto publier(AnnonceSaisieDto dto) {
        anneeService.nonCloturee(dto.anneeId());
        contexte.verrouiller("ANNONCES");
        ApercuAnnonceDto apercu = apercu(dto);
        if (apercu.etudiants() + apercu.enseignants() == 0) {
            throw new RegleGestionException("Cette annonce n'a aucun destinataire.");
        }
        if (apercu.smsRestants() != null && apercu.sms() > apercu.smsRestants()) {
            throw new RegleGestionException("Cette annonce demande " + apercu.sms() + " SMS, et il en reste " + apercu.smsRestants() + " ce mois-ci : envoyez-la sans SMS ou réduisez les destinataires.");
        }
        Public p = destinataires(dto);
        Cible cible = p.cible();
        AnnonceUniversite a = annonceRepository.saveAndFlush(AnnonceUniversite.builder().anneeId(dto.anneeId()).titre(dto.titre().trim()).texte(dto.texte().trim()).cible(dto.cible())
                .uniteId(dto.cible() == CibleAnnonce.UNITE ? dto.uniteId() : null).formationId(cible.formation() == null ? null : cible.formation().getId())
                .niveau(dto.cible() == CibleAnnonce.FORMATION ? dto.niveau() : null).groupeId(cible.groupe() == null ? null : cible.groupe().getId()).cibleLibelle(cible.libelle())
                .etudiants(dto.etudiants()).enseignants(dto.enseignants()).parEmail(dto.parEmail()).parSms(dto.parSms()).destinataires(p.tous().size()).auteurId(contexte.utilisateurId())
                .publieeLe(LocalDateTime.now()).build());
        messagerie.ecrire(p.tous(), avis(dto), Map.of(), messagerie.modele(TypeMessage.ANNONCE), dto.parEmail(), dto.parSms(), a.getId());
        contexte.tracer("ANNONCE", "Annonce", a.getId(), null, a.getTitre() + " ; " + a.getCibleLibelle() + " ; " + a.getDestinataires() + " destinataire(s)");
        return presenter(List.of(a)).get(0);
    }

    /** L'annonce disparaît de l'application, et ce qui n'est pas encore parti ne part plus. Un courriel ou un SMS parti ne se rattrape pas. */
    public AnnonceUniversiteDto retirer(UUID id) {
        AnnonceUniversite a = annonceRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Annonce", id));
        securityService.verifierMemeEtablissement(a.getEtablissementId());
        if (!modifiable(a)) {
            throw new RegleGestionException("Seuls l'auteur de l'annonce et la direction peuvent la retirer.");
        }
        if (a.getRetireeLe() == null) {
            a.setRetireeLe(LocalDateTime.now());
            annonceRepository.saveAndFlush(a);
            notificationRepository.deleteByTypeAndReferenceId(TypeNotificationInterne.INFO, id);
            messageRepository.annuler(id);
            contexte.tracer("RETRAIT_ANNONCE", "Annonce", id, a.getTitre() + " ; " + a.getCibleLibelle(), null);
        }
        return presenter(List.of(annonceRepository.findById(id).orElseThrow())).get(0);
    }

    private boolean modifiable(AnnonceUniversite a) {
        var moi = contexte.utilisateur();
        return moi != null && (moi.getRole() == Role.ADMINISTRATEUR || moi.getId().equals(a.getAuteurId()));
    }

    private static Messagerie.Avis avis(AnnonceSaisieDto dto) {
        return new Messagerie.Avis(TypeMessage.ANNONCE, TypeNotificationInterne.INFO, dto.titre().trim(), dto.texte().trim(), null);
    }

    // --- Destinataires ---

    private Public destinataires(AnnonceSaisieDto dto) {
        if (!dto.etudiants() && !dto.enseignants()) {
            throw new RegleGestionException("Choisissez les étudiants, les enseignants ou les deux.");
        }
        UUID annee = anneeService.annee(dto.anneeId()).getId();
        Cible cible = cible(dto, annee);
        return new Public(cible, dto.etudiants() ? contacts.etudiants(etudiants(dto, annee, cible)) : List.of(),
                dto.enseignants() ? enseignants(dto, annee, cible).stream().map(contacts::enseignant).toList() : List.of());
    }

    private Cible cible(AnnonceSaisieDto dto, UUID annee) {
        Cible cible = switch (dto.cible()) {
            case UNIVERSITE -> new Cible("Toute l'université", null, null, null);
            case UNITE -> {
                Unite unite = structureService.unite(exiger(dto.uniteId(), "la faculté ou le département"));
                Set<UUID> unites = structureService.unites().stream().filter(u -> unite.getId().equals(u.parentId())).map(UniteDto::id).collect(Collectors.toCollection(HashSet::new));
                unites.add(unite.getId());
                yield new Cible(unite.getIntitule(), structureService.formations().stream().filter(f -> unites.contains(f.uniteId())).map(FormationDto::id).collect(Collectors.toSet()), null, null);
            }
            case FORMATION -> {
                Formation formation = structureService.formation(exiger(dto.formationId(), "la formation"));
                if (dto.niveau() != null) {
                    StructureService.verifierNiveau(formation, dto.niveau());
                }
                yield new Cible(formation.getIntitule() + (dto.niveau() == null ? "" : ", année " + dto.niveau()), Set.of(formation.getId()), formation, null);
            }
            case GROUPE -> {
                UUID id = exiger(dto.groupeId(), "le groupe");
                Groupe groupe = groupeRepository.findById(id).filter(g -> g.getAnneeId().equals(annee)).orElseThrow(() -> new ResourceNotFoundException("Groupe", id));
                Formation formation = structureService.formation(groupe.getFormationId());
                yield new Cible(formation.getIntitule() + ", semestre " + groupe.getSemestre() + ", " + groupe.getType() + " " + groupe.getCode(), Set.of(formation.getId()), formation, groupe);
            }
        };
        Perimetre perimetre = contexte.perimetre();
        if (perimetre.limite() && (cible.formations() == null || !cible.formations().stream().allMatch(perimetre::contient))) {
            throw new RegleGestionException("Votre compte est limité à une partie de l'université : choisissez une cible qui en fait partie.");
        }
        return cible;
    }

    private static UUID exiger(UUID id, String quoi) {
        if (id == null) {
            throw new RegleGestionException("Choisissez " + quoi + ".");
        }
        return id;
    }

    /** Étudiants présents dont l'inscription est validée cette année. */
    private Collection<Eleve> etudiants(AnnonceSaisieDto dto, UUID annee, Cible cible) {
        Set<UUID> membres = cible.groupe() == null ? null
                : membreRepository.findByGroupeIdIn(List.of(cible.groupe().getId())).stream().map(GroupeMembre::getInscriptionId).collect(Collectors.toSet());
        List<UUID> eleves = inscriptionRepository.findByAnneeIdAndStatut(annee, StatutInscription.VALIDEE).stream()
                .filter(i -> cible.formations() == null || cible.formations().contains(i.getFormationId()))
                .filter(i -> dto.cible() != CibleAnnonce.FORMATION || dto.niveau() == null || i.getNiveau() == dto.niveau())
                .filter(i -> membres == null || membres.contains(i.getId())).map(InscriptionUniversitaire::getEleveId).distinct().toList();
        return situationService.presents(eleveRepository.findAllById(eleves)).values();
    }

    /** Toute l'université : les enseignants en activité ; sinon, ceux qui ont un cours dans la cible. */
    private List<Enseignant> enseignants(AnnonceSaisieDto dto, UUID annee, Cible cible) {
        List<Enseignant> trouves;
        if (cible.formations() == null) {
            trouves = enseignantRepository.findByEtablissementId(TenantContext.get());
        } else {
            List<UUID> groupes = cible.groupe() != null ? List.of(cible.groupe().getId()) : groupeRepository.findByAnneeIdOrderByFormationIdAscSemestreAscTypeAscCodeAsc(annee).stream()
                    .filter(g -> cible.formations().contains(g.getFormationId()))
                    .filter(g -> dto.cible() != CibleAnnonce.FORMATION || dto.niveau() == null || (g.getSemestre() + 1) / 2 == dto.niveau()).map(Groupe::getId).toList();
            trouves = enseignantRepository.findAllById(affectationRepository.findByGroupeIdIn(groupes).stream().map(AffectationCours::getEnseignantId).collect(Collectors.toSet()));
        }
        return trouves.stream().filter(e -> e.getStatut() == StatutCompte.ACTIF).toList();
    }

    private List<AnnonceUniversiteDto> presenter(List<AnnonceUniversite> annonces) {
        Map<UUID, Map<StatutMessage, Long>> comptes = new HashMap<>();
        if (!annonces.isEmpty()) {
            messageRepository.compter(annonces.stream().map(AnnonceUniversite::getId).toList())
                    .forEach(l -> comptes.computeIfAbsent((UUID) l[0], id -> new EnumMap<>(StatutMessage.class)).put((StatutMessage) l[1], (Long) l[2]));
        }
        Map<UUID, String> auteurs = new HashMap<>();
        return annonces.stream().map(a -> {
            Map<StatutMessage, Long> c = comptes.getOrDefault(a.getId(), Map.of());
            return new AnnonceUniversiteDto(a.getId(), a.getTitre(), a.getTexte(), a.getCibleLibelle(), a.isEtudiants(), a.isEnseignants(), a.isParEmail(), a.isParSms(), a.getDestinataires(),
                    c.getOrDefault(StatutMessage.ENVOYE, 0L), c.getOrDefault(StatutMessage.EN_ATTENTE, 0L), c.getOrDefault(StatutMessage.ECHEC, 0L) + c.getOrDefault(StatutMessage.PLAFOND, 0L)
                    + c.getOrDefault(StatutMessage.SANS_ADRESSE, 0L), a.getAuteurId() == null ? null : auteurs.computeIfAbsent(a.getAuteurId(), contexte::nomComplet), a.getPublieeLe(), a.getRetireeLe(),
                    modifiable(a));
        }).toList();
    }
}
