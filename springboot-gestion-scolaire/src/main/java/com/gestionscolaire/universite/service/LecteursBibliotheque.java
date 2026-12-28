package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.StatutCompte;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.ProfilLecteur;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.TypeMessage;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.LecteurRepository;
import com.gestionscolaire.universite.web.BibliothequeDtos.LecteurCourtDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Lecteurs de la bibliothèque : étudiants et enseignants. */
@Component
@RequiredArgsConstructor
class LecteursBibliotheque {

    private static final Limit PROPOSES = Limit.of(10);

    private final LecteurRepository lecteurRepository;
    private final EleveRepository eleveRepository;
    private final EnseignantRepository enseignantRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final AnneeUniversitaireService anneeService;
    private final StructureService structureService;
    private final SituationService situationService;
    private final JustificatifService justificatifService;
    private final ReferentielNotes referentielNotes;
    private final AlertePresence alerte;
    private final Messagerie messagerie;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    record Lecteur(ProfilLecteur profil, UUID id, String nom, String matricule, Utilisateur compte) {

        static Lecteur de(Eleve e) {
            return new Lecteur(ProfilLecteur.ETUDIANT, e.getId(), e.getPrenom() + " " + e.getNom(), e.getMatricule(), e.getUtilisateur());
        }

        static Lecteur de(Enseignant e) {
            return new Lecteur(ProfilLecteur.ENSEIGNANT, e.getId(), ReferentielPlanning.nom(e), e.getMatriculeEnseignant(), e.getUtilisateur());
        }

        UUID eleveId() {
            return profil == ProfilLecteur.ETUDIANT ? id : null;
        }

        UUID enseignantId() {
            return profil == ProfilLecteur.ENSEIGNANT ? id : null;
        }

        LecteurCourtDto dto() {
            return new LecteurCourtDto(profil, id, nom, matricule, compte != null);
        }
    }

    Lecteur connecte() {
        if (referentielNotes.estEnseignant()) {
            return enseignantRepository.findByUtilisateurId(contexte.utilisateurId()).map(Lecteur::de)
                    .orElseThrow(() -> new RegleGestionException("Ce compte n'est rattaché à aucun enseignant."));
        }
        return Lecteur.de(justificatifService.etudiantConnecte());
    }

    Lecteur lecteur(ProfilLecteur profil, UUID id) {
        if (profil == ProfilLecteur.ETUDIANT) {
            Eleve e = eleveRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Étudiant", id));
            securityService.verifierMemeEtablissement(e.getEtablissementId());
            return Lecteur.de(e);
        }
        Enseignant e = enseignantRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Enseignant", id));
        securityService.verifierMemeEtablissement(e.getEtablissementId());
        return Lecteur.de(e);
    }

    Lecteur parMatricule(String matricule) {
        String m = matricule.trim();
        return rechercher(m).stream().filter(l -> m.equalsIgnoreCase(l.matricule())).findFirst()
                .orElseThrow(() -> new RegleGestionException("Aucun lecteur ne porte le matricule « " + m + " »."));
    }

    List<Lecteur> rechercher(String texte) {
        String motif = "%" + texte.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT).replaceAll("[!%_]", "!$0") + "%";
        return Stream.concat(lecteurRepository.etudiants(TenantContext.get(), motif, PROPOSES).stream().map(Lecteur::de),
                lecteurRepository.enseignants(TenantContext.get(), motif, PROPOSES).stream().map(Lecteur::de)).toList();
    }

    /** Par identifiant d'étudiant ou d'enseignant. */
    Map<UUID, Lecteur> parId(Collection<UUID> eleveIds, Collection<UUID> enseignantIds) {
        return Stream.concat(eleveRepository.findAllById(eleveIds.stream().filter(Objects::nonNull).distinct().toList()).stream().map(Lecteur::de),
                        enseignantRepository.findAllById(enseignantIds.stream().filter(Objects::nonNull).distinct().toList()).stream().map(Lecteur::de))
                .collect(Collectors.toMap(Lecteur::id, Function.identity()));
    }

    /** Pourquoi cette personne n'a pas droit à la bibliothèque ; vide si elle y a droit. */
    Optional<String> empechement(Lecteur l) {
        if (l.profil() == ProfilLecteur.ENSEIGNANT) {
            return enseignantRepository.findById(l.id()).orElseThrow().getStatut() == StatutCompte.ACTIF ? Optional.empty() : Optional.of(l.nom() + " n'est plus en activité.");
        }
        try {
            situationService.exigerPresent(eleveRepository.findById(l.id()).orElseThrow());
        } catch (RegleGestionException e) {
            return Optional.of(e.getMessage());
        }
        return inscription(l).filter(i -> anneeService.estOuverte(i.getAnneeId())).isPresent() ? Optional.empty()
                : Optional.of(l.nom() + " n'a pas d'inscription validée dans l'année ouverte.");
    }

    /** Dernière inscription validée d'un étudiant, d'abord dans une année ouverte. */
    Optional<InscriptionUniversitaire> inscription(Lecteur l) {
        return l.profil() == ProfilLecteur.ENSEIGNANT ? Optional.empty() : inscriptionRepository.findByEleveId(l.id()).stream().filter(i -> i.getStatut() == StatutInscription.VALIDEE)
                .max(Comparator.comparing((InscriptionUniversitaire i) -> anneeService.estOuverte(i.getAnneeId())).thenComparing(InscriptionUniversitaire::getDateInscription)
                        .thenComparing(InscriptionUniversitaire::getNiveau));
    }

    String detail(Lecteur l) {
        return l.profil() == ProfilLecteur.ENSEIGNANT ? "Enseignant"
                : inscription(l).map(i -> structureService.formation(i.getFormationId()).getIntitule() + ", année " + i.getNiveau()).orElse("Sans inscription validée");
    }

    /** false si rien ne peut joindre le lecteur. */
    boolean prevenir(Lecteur l, String titre, String message) {
        if (l.profil() == ProfilLecteur.ETUDIANT) {
            return messagerie.etudiant(eleveRepository.findById(l.id()).orElseThrow(), new Messagerie.Avis(TypeMessage.BIBLIOTHEQUE, TypeNotificationInterne.INFO, titre, message, "/espace-eleve/bibliotheque"));
        }
        if (l.compte() == null) {
            return false;
        }
        alerte.creer(l.compte(), TypeNotificationInterne.INFO, titre, message, "/universite/ma-bibliotheque");
        return true;
    }
}
