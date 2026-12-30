package com.gestionscolaire.service.impl;

import com.gestionscolaire.dto.ParentConnuDto;
import com.gestionscolaire.dto.TuteurDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.EleveTuteur;
import com.gestionscolaire.model.Tuteur;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.CanalFamille;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.regles.Orthographe;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EleveTuteurRepository;
import com.gestionscolaire.repository.TuteurRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.util.Telephone;
import com.gestionscolaire.service.CompteGenere;
import com.gestionscolaire.service.TuteurService;
import com.gestionscolaire.service.UtilisateurService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Transactional
public class TuteurServiceImpl implements TuteurService {

    private static final int PARENTS_PROPOSES = 10;
    
    private final TuteurRepository tuteurRepository;
    private final EleveTuteurRepository lienRepository;
    private final EleveRepository eleveRepository;
    private final SecurityService securityService;
    private final UtilisateurService utilisateurService;
    private final UtilisateurRepository utilisateurRepository;

    @Override
    public TuteurDto create(TuteurDto dto) {
        Eleve eleve = eleve(dto.eleveId());
        Tuteur parent = parentConnu(dto).orElseGet(() -> Tuteur.builder().build());
        if (parent.getId() != null && lienRepository.existsByEleveIdAndTuteurId(eleve.getId(), parent.getId())) {
            throw new RegleGestionException(parent.getPrenom() + " " + parent.getNom() + " est déjà enregistré pour cet élève.");
        }
        return enregistrer(EleveTuteur.builder().eleve(eleve).build(), parent, dto);
    }

    @Override
    public void rattacher(TuteurDto dto) {
        Tuteur connu = parentConnu(dto).orElse(null);
        create(connu == null ? dto : new TuteurDto(null, dto.eleveId(), connu.getNom(), connu.getPrenom(), dto.lienParente(), connu.getTelephone(), null, null, dto.tuteurPrincipal(),
                null, null, null, connu.getId(), null, connu.getCanalPrefere(), connu.getLangue(), dto.recoitBulletin(), dto.recoitAlertes(), null, null));
    }

    @Override
    public TuteurDto update(UUID id, TuteurDto dto) {
        EleveTuteur lien = lien(id);
        if (!lien.getEleve().getId().equals(dto.eleveId())) {
            throw new RegleGestionException("Ce responsable est relié à un autre élève : ajoutez-le depuis la fiche de l'élève.");
        }
        return enregistrer(lien, lien.getTuteur(), dto);
    }

    private TuteurDto enregistrer(EleveTuteur lien, Tuteur parent, TuteurDto dto) {
        String telephone = finDuNumero(parent.getTelephone()), whatsapp = parent.getTelephone() == null ? null : finDuNumero(parent.whatsapp());
        parent.setNom(dto.nom().trim());
        parent.setPrenom(dto.prenom().trim());
        parent.setTelephone(dto.telephone().trim());
        // Un formulaire incomplet n'efface pas ce que l'école savait déjà d'un parent retrouvé.
        boolean ajout = lien.getId() == null;
        parent.setEmail(garder(dto.email(), parent.getEmail(), ajout));
        parent.setAdresse(garder(dto.adresse(), parent.getAdresse(), ajout));
        parent.setNumeroWhatsapp(garder(dto.numeroWhatsapp(), parent.getNumeroWhatsapp(), ajout));
        parent.setCanalPrefere(dto.canalPrefere() != null ? dto.canalPrefere() : parent.getCanalPrefere() != null ? parent.getCanalPrefere() : CanalFamille.SMS);
        parent.setLangue(dto.langue() != null && !dto.langue().isBlank() ? dto.langue().trim() : parent.getLangue() != null ? parent.getLangue() : "Français");

        if (!Objects.equals(telephone, finDuNumero(parent.getTelephone()))) {
            parent.setInjoignableLe(null);
            parent.setInjoignableMotif(null);
        }
        if (!Objects.equals(whatsapp, finDuNumero(parent.whatsapp()))) {
            // L'accord vaut pour le numéro qui l'a donné.
            parent.setWhatsappDemandeLe(null);
            parent.setWhatsappAccordLe(null);
        }

        Optional<Utilisateur> aPrevenir = Optional.empty();
        if (lien.getEleve().getStatutDossier() != null && lien.getEleve().getStatutDossier().estAdmis()) {
            aPrevenir = donnerCompte(parent);
        } else {
            refuserEmailDUnAutre(parent);
        }
        Tuteur enregistre = tuteurRepository.saveAndFlush(parent);

        boolean principal = Boolean.TRUE.equals(dto.tuteurPrincipal());
        if (principal) {
            demarquerAutresPrincipaux(lien.getEleve().getId(), lien.getId());
        }
        lien.setTuteur(enregistre);
        lien.setLienParente(dto.lienParente().trim());
        lien.setTuteurPrincipal(principal);
        lien.setRecoitBulletin(!Boolean.FALSE.equals(dto.recoitBulletin()));
        lien.setRecoitAlertes(!Boolean.FALSE.equals(dto.recoitAlertes()));
        lien.setResponsablePaiement(dto.responsablePaiement() != null ? dto.responsablePaiement() : principal);
        EleveTuteur fait = lienRepository.saveAndFlush(lien);
        // L'e-mail d'identifiants ne part qu'une fois tout enregistré : sinon un échec annulerait un compte déjà annoncé au parent.
        aPrevenir.ifPresent(utilisateurService::envoyerIdentifiants);
        return presenter(List.of(fait)).get(0);
    }

    private static String garder(String saisi, String connu, boolean ajout) {
        String propre = saisi == null || saisi.isBlank() ? null : saisi.trim();
        return propre == null && ajout ? connu : propre;
    }

    /** Celui choisi à l'écran, sinon la personne du même nom qui a ce téléphone ou cet e-mail. */
    private Optional<Tuteur> parentConnu(TuteurDto dto) {
        if (dto.personneId() != null) {
            Tuteur choisi = tuteurRepository.findById(dto.personneId()).orElseThrow(() -> new ResourceNotFoundException("Parent", dto.personneId()));
            securityService.verifierMemeEtablissement(choisi.getEtablissementId());
            return Optional.of(choisi);
        }
        String numero = finDuNumero(dto.telephone());
        return Stream.concat(numero == null ? Stream.empty() : tuteurRepository.findParTelephone(TenantContext.get(), numero).stream(),
                        dto.email() == null || dto.email().isBlank() ? Stream.empty() : tuteurRepository.findByEtablissementIdAndEmailIgnoreCase(TenantContext.get(), dto.email().trim()).stream())
                .filter(t -> Orthographe.pareils(t.getPrenom() + t.getNom(), dto.prenom() + dto.nom())).findFirst();
    }

    /** Huit derniers chiffres : l'indicatif et les espaces ne comptent pas ; null si le numéro est trop court pour comparer. */
    static String finDuNumero(String telephone) {
        return Telephone.fin(telephone);
    }

    /**
     * Compte de connexion (rôle PARENT). Avec un e-mail, le parent reçoit un lien ; sans e-mail, il entre avec un code envoyé à son
     * téléphone. Un compte de l'école qui porte déjà cet e-mail est repris. Renvoie le compte à prévenir, s'il vient d'être créé.
     */
    private Optional<Utilisateur> donnerCompte(Tuteur parent) {
        if (parent.getUtilisateur() != null && parent.getUtilisateur().getEmail() == null && parent.getEmail() != null && !parent.getEmail().isBlank()
                && utilisateurRepository.findByEmail(parent.getEmail().trim()).isEmpty()) {
            // Avec cet e-mail, il pourra aussi se donner un mot de passe.
            parent.getUtilisateur().setEmail(parent.getEmail().trim());
        }
        boolean sansEmail = parent.getEmail() == null || parent.getEmail().isBlank();
        if (parent.getUtilisateur() != null || sansEmail && !utilisateurService.telephoneSuffit(parent.getTelephone())) {
            return Optional.empty();
        }
        Optional<Utilisateur> existant = sansEmail ? Optional.empty() : utilisateurRepository.findFirstByEmailIgnoreCaseAndRoleAndEtablissementIdAndStatutActifTrue(
                parent.getEmail().trim(), Role.PARENT, TenantContext.get());
        if (existant.isPresent()) {
            parent.setUtilisateur(existant.get());
            return Optional.empty();
        }
        CompteGenere compte = utilisateurService.genererCompteSansEnvoi(Utilisateur.builder().nom(parent.getNom()).prenom(parent.getPrenom())
                .login(utilisateurService.genererLoginUnique(parent.getPrenom(), parent.getNom())).email(parent.getEmail()).telephone(parent.getTelephone())
                .role(Role.PARENT).build());
        parent.setUtilisateur(compte.utilisateur());
        return Optional.of(compte.utilisateur());
    }

    /** Mieux vaut le dire à la saisie qu'au moment où la direction valide l'inscription. */
    private void refuserEmailDUnAutre(Tuteur parent) {
        if (parent.getUtilisateur() == null && parent.getEmail() != null && utilisateurRepository.findByEmail(parent.getEmail())
                .filter(u -> u.getRole() != Role.PARENT || !TenantContext.get().equals(u.getEtablissementId())).isPresent()) {
            throw new RegleGestionException("Cette adresse e-mail est déjà utilisée par un autre compte : " + parent.getEmail());
        }
    }

    @Override
    public void ouvrirComptes(UUID eleveId) {
        for (Tuteur parent : tuteurRepository.findByEleveId(eleveId)) {
            Optional<Utilisateur> aPrevenir = donnerCompte(parent);
            tuteurRepository.saveAndFlush(parent);
            aPrevenir.ifPresent(utilisateurService::envoyerIdentifiants);
        }
    }

    /** Un seul contact principal par élève : on retire le drapeau des autres avant d'enregistrer le nouveau. */
    private void demarquerAutresPrincipaux(UUID eleveId, UUID idAConserver) {
        lienRepository.findByEleveIdOrderByTuteurPrincipalDescId(eleveId).stream()
                .filter(l -> Boolean.TRUE.equals(l.getTuteurPrincipal()) && !l.getId().equals(idAConserver))
                .forEach(l -> {
                    l.setTuteurPrincipal(false);
                    lienRepository.saveAndFlush(l);
                });
    }

    private EleveTuteur lien(UUID id) {
        EleveTuteur lien = lienRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Tuteur", id));
        securityService.verifierMemeEtablissement(lien.getEtablissementId());
        return lien;
    }

    private Eleve eleve(UUID id) {
        Eleve eleve = eleveRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Élève", id));
        securityService.verifierMemeEtablissement(eleve.getEtablissementId());
        return eleve;
    }

    @Override
    @Transactional(readOnly = true)
    public List<TuteurDto> findByEleve(UUID eleveId) {
        eleve(eleveId);
        return presenter(lienRepository.findByEleveIdOrderByTuteurPrincipalDescId(eleveId));
    }

    @Override
    @Transactional(readOnly = true)
    public TuteurDto findContactPrincipal(UUID eleveId) {
        eleve(eleveId);
        return presenter(List.of(lienRepository.findByEleveIdAndTuteurPrincipalTrue(eleveId)
                .orElseThrow(() -> new ResourceNotFoundException("Aucun tuteur principal défini pour l'élève " + eleveId)))).get(0);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TuteurDto> findByCompte(UUID utilisateurId) {
        return presenter(lienRepository.findByTuteurUtilisateurId(utilisateurId));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TuteurDto> rechercher(String q, Pageable pageable) {
        Page<EleveTuteur> page = lienRepository.rechercher(TenantContext.get(), q, pageable);
        Map<UUID, TuteurDto> fiches = presenter(page.getContent()).stream().collect(Collectors.toMap(TuteurDto::id, d -> d));
        return page.map(l -> fiches.get(l.getId()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ParentConnuDto> parentsConnus(String q) {
        if (q == null || q.trim().length() < 2) {
            return List.of();
        }
        List<Tuteur> trouves = tuteurRepository.chercher(TenantContext.get(), q.trim(), PageRequest.of(0, PARENTS_PROPOSES));
        Map<UUID, List<EleveTuteur>> enfants = parParent(trouves.stream().map(Tuteur::getId).toList());
        return trouves.stream().map(t -> new ParentConnuDto(t.getId(), t.getNom(), t.getPrenom(), t.getTelephone(), t.getEmail(), t.getAdresse(), t.getNumeroWhatsapp(),
                t.getCanalPrefere(), t.getLangue(), enfants.getOrDefault(t.getId(), List.of()).stream().map(l -> nom(l.getEleve())).sorted().toList())).toList();
    }

    @Override
    public void deleteById(UUID id) {
        EleveTuteur lien = lien(id);
        UUID parent = lien.getTuteur().getId();
        lienRepository.delete(lien);
        lienRepository.flush();
        if (!lienRepository.existsByTuteurId(parent)) {
            tuteurRepository.deleteById(parent);
        }
    }

    private Map<UUID, List<EleveTuteur>> parParent(List<UUID> parents) {
        return parents.isEmpty() ? Map.of() : lienRepository.findByTuteurIdIn(parents).stream().collect(Collectors.groupingBy(l -> l.getTuteur().getId()));
    }

    private List<TuteurDto> presenter(List<EleveTuteur> liens) {
        Map<UUID, List<EleveTuteur>> fratries = parParent(liens.stream().map(l -> l.getTuteur().getId()).distinct().toList());
        return liens.stream().map(l -> {
            Tuteur t = l.getTuteur();
            Eleve e = l.getEleve();
            return new TuteurDto(l.getId(), e.getId(), t.getNom(), t.getPrenom(), l.getLienParente(), t.getTelephone(), t.getEmail(), t.getAdresse(), l.getTuteurPrincipal(),
                    nom(e), e.getMatricule(), t.getUtilisateur() != null ? t.getUtilisateur().getId() : null, t.getId(), t.getNumeroWhatsapp(), t.getCanalPrefere(), t.getLangue(),
                    l.getRecoitBulletin(), l.getRecoitAlertes(), l.getResponsablePaiement(),
                    fratries.getOrDefault(t.getId(), List.of()).stream().filter(a -> !a.getEleve().getId().equals(e.getId())).map(a -> nom(a.getEleve())).sorted().toList());
        }).toList();
    }

    private static String nom(Eleve e) {
        return e.getPrenom() + " " + e.getNom();
    }
}
