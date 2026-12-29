package com.gestionscolaire.security;

import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.AbsenceRepository;
import com.gestionscolaire.repository.AffectationEnseignantRepository;
import com.gestionscolaire.repository.BulletinRepository;
import com.gestionscolaire.repository.CarteEleveRepository;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.PaiementScolariteRepository;
import com.gestionscolaire.repository.TuteurRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Vérifie qu'un utilisateur authentifié de rôle ÉLÈVE ou PARENT n'accède qu'à
 * son propre dossier (ou celui de son enfant). Utilisé via @PreAuthorize sur
 * les endpoints de consultation sensibles. Les rôles du personnel (administration,
 * secrétariat, enseignant, responsable pédagogique) passent toujours - cette
 * classe ne restreint que les comptes ÉLÈVE et PARENT.
 */
@Component("securityService")
@RequiredArgsConstructor
public class SecurityService {

    private final UtilisateurRepository utilisateurRepository;
    private final EleveRepository eleveRepository;
    private final TuteurRepository tuteurRepository;
    private final EnseignantRepository enseignantRepository;
    private final AffectationEnseignantRepository affectationEnseignantRepository;
    private final EtablissementRepository etablissementRepository;
    private final AbsenceRepository absenceRepository;
    private final BulletinRepository bulletinRepository;
    private final PaiementScolariteRepository paiementScolariteRepository;
    private final CarteEleveRepository carteEleveRepository;

    /** Vrai si le compte authentifié est de rôle ÉLÈVE ou PARENT (jamais le personnel) - cf. COM-03. */
    public boolean estEleveOuParent(Authentication authentication) {
        if (authentication == null) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ELEVE") || a.getAuthority().equals("ROLE_PARENT"));
    }

    public boolean isSelfOrChild(UUID eleveId, Authentication authentication) {
        if (eleveId == null || authentication == null) {
            return false;
        }

        // Le personnel (rôles autres que ELEVE/PARENT) n'est jamais restreint ici :
        // la règle de rôle au niveau de la route a déjà autorisé l'accès.
        if (!estEleveOuParent(authentication)) {
            return true;
        }

        return utilisateurRepository.findByLogin(authentication.getName())
                .map(utilisateur -> {
                    UUID utilisateurId = utilisateur.getId();

                    // Cas ÉLÈVE : le compte est directement rattaché au dossier élève.
                    boolean estLElevelui = eleveRepository.findById(eleveId)
                            .map(Eleve::getUtilisateur)
                            .map(u -> u.getId().equals(utilisateurId))
                            .orElse(false);
                    if (estLElevelui) {
                        return true;
                    }

                    // Cas PARENT : le compte est rattaché en tant que tuteur de cet élève.
                    return tuteurRepository.existsByEleveIdAndUtilisateurId(eleveId, utilisateurId);
                })
                .orElse(false);
    }

    /**
     * Variante de isSelfOrChild pour les endpoints identifiés par l'ID de l'absence (pas par
     * l'élève) - cf. COM-03. Une absence sans élève rattaché (absence enseignant) n'est jamais
     * consultable par un compte ÉLÈVE/PARENT ; le personnel passe toujours via hasAnyRole en amont.
     */
    public boolean isSelfOrChildAbsence(UUID absenceId, Authentication authentication) {
        if (absenceId == null) {
            return false;
        }
        return absenceRepository.findById(absenceId)
                .map(absence -> absence.getEleve() != null
                        && isSelfOrChild(absence.getEleve().getId(), authentication))
                .orElse(true);
    }

    /**
     * Variante de isSelfOrChild pour les endpoints identifiés par l'ID du bulletin (pas par
     * l'élève) - cf. COM-03. Pour un compte ÉLÈVE/PARENT, un bulletin encore BROUILLON (moyenne/
     * appréciations provisoires, pas encore publiées par l'administration) n'est jamais visible,
     * même s'il s'agit bien de son propre bulletin.
     */
    public boolean isSelfOrChildBulletin(UUID bulletinId, Authentication authentication) {
        if (bulletinId == null) {
            return false;
        }
        return bulletinRepository.findById(bulletinId)
                .map(bulletin -> {
                    if (estEleveOuParent(authentication)
                            && bulletin.getStatut() != com.gestionscolaire.model.enums.StatutBulletin.PUBLIE) {
                        return false;
                    }
                    return recoitLesBulletins(bulletin.getEleve().getId(), authentication);
                })
                .orElse(true);
    }

    /** Comme isSelfOrChild ; un responsable à qui l'école n'a pas ouvert les bulletins n'en voit aucun. */
    public boolean recoitLesBulletins(UUID eleveId, Authentication authentication) {
        if (!isSelfOrChild(eleveId, authentication)) {
            return false;
        }
        return authentication.getAuthorities().stream().noneMatch(a -> a.getAuthority().equals("ROLE_PARENT"))
                || utilisateurRepository.findByLogin(authentication.getName()).map(u -> tuteurRepository.recoitLesBulletins(eleveId, u.getId())).orElse(false);
    }

    /**
     * Variante de isSelfOrChild pour les endpoints identifiés par l'ID du paiement (pas par
     * l'élève) - cf. COM-03. Sans cette vérification, un compte ÉLÈVE/PARENT pouvait consulter
     * le paiement de n'importe quel élève du même établissement en devinant/énumérant son UUID
     * (GET /api/paiements-scolarite/{id} ne portait aucune restriction de rôle ni de propriétaire).
     */
    public boolean isSelfOrChildPaiement(UUID paiementId, Authentication authentication) {
        if (paiementId == null) {
            return false;
        }
        return paiementScolariteRepository.findById(paiementId)
                .map(paiement -> isSelfOrChild(paiement.getEleve().getId(), authentication))
                .orElse(true);
    }

    /**
     * Variante de isSelfOrChild pour les endpoints identifiés par l'ID de la carte élève (pas par
     * l'élève) - cf. COM-03. Sans cette vérification, un compte ÉLÈVE/PARENT pouvait consulter ou
     * télécharger la carte scolaire PDF de n'importe quel autre élève en devinant/énumérant son
     * UUID (GET /api/cartes-eleves/{id} et /{id}/pdf ne portaient aucune restriction).
     */
    public boolean isSelfOrChildCarte(UUID carteId, Authentication authentication) {
        if (carteId == null) {
            return false;
        }
        return carteEleveRepository.findById(carteId)
                .map(carte -> isSelfOrChild(carte.getEleve().getId(), authentication))
                .orElse(true);
    }

    /**
     * Vérifie qu'un enseignant ne consulte le dossier (absences, incidents, notes) d'un élève que
     * si celui-ci est inscrit (année active) dans une classe où il a une affectation - "ses
     * élèves" au sens de la matrice de rôles, pas tous les élèves de l'établissement.
     * L'administration/le secrétariat/la pédagogie ne sont jamais restreints ici ; les comptes
     * ÉLÈVE/PARENT sont filtrés séparément par isSelfOrChild (cf. @PreAuthorize appelant).
     */
    public boolean enseignantAffecteAEleve(UUID eleveId) {
        Enseignant enseignant = enseignantConnecteSiRestriction();
        if (enseignant == null) {
            return true;
        }
        if (eleveId == null) {
            return false;
        }
        Etablissement etablissement = etablissementRepository.findById(TenantContext.get()).orElse(null);
        if (etablissement == null || etablissement.getAnneeScolaireActive() == null) {
            return false;
        }
        return eleveRepository.existsInscritDansClasseEnseignant(
                eleveId, enseignant.getId(), etablissement.getAnneeScolaireActive().getId());
    }

    /**
     * Vérifie qu'un enseignant ne gère (crée/modifie/supprime) que ses propres cours - espace élève
     * "Mes cours". L'administration n'est jamais restreinte ici.
     *
     * @throws AccessDeniedException si l'enseignant authentifié n'est pas l'auteur de ce cours.
     */
    public void verifierProprietaireCours(UUID enseignantProprietaireId) {
        Enseignant enseignant = enseignantConnecteSiRestriction();
        if (enseignant == null) {
            return;
        }
        if (enseignantProprietaireId == null || !enseignant.getId().equals(enseignantProprietaireId)) {
            throw new AccessDeniedException("Vous ne pouvez gérer que vos propres cours.");
        }
    }

    /**
     * Vérifie qu'un enseignant ne gère (crée/modifie/supprime/corrige) que ses propres devoirs.
     * L'administration n'est jamais restreinte ici.
     *
     * @throws AccessDeniedException si l'enseignant authentifié n'est pas l'auteur de ce devoir.
     */
    public void verifierProprietaireDevoir(UUID enseignantProprietaireId) {
        Enseignant enseignant = enseignantConnecteSiRestriction();
        if (enseignant == null) {
            return;
        }
        if (enseignantProprietaireId == null || !enseignant.getId().equals(enseignantProprietaireId)) {
            throw new AccessDeniedException("Vous ne pouvez gérer que vos propres devoirs.");
        }
    }

    /**
     * Vérifie qu'un utilisateur de rôle ENSEIGNANT ne crée/modifie une évaluation ou une note
     * que pour une classe/matière à laquelle il est réellement affecté (cf. AffectationEnseignant),
     * et qu'il n'attribue pas l'évaluation à un autre enseignant - cf. NOT-01. L'administration
     * n'est jamais restreinte ici (déjà autorisée par la règle de rôle au niveau de la route).
     *
     * @throws AccessDeniedException si l'enseignant authentifié n'est pas affecté à cette classe/matière.
     */
    public void verifierEnseignantAffecte(UUID enseignantId, UUID classeId, UUID matiereId) {
        Enseignant enseignant = enseignantConnecteSiRestriction();
        if (enseignant == null) {
            return;
        }
        if (enseignantId == null || !enseignant.getId().equals(enseignantId)) {
            throw new AccessDeniedException("Vous ne pouvez pas saisir une évaluation ou une note au nom d'un autre enseignant.");
        }
        verifierAffectationClasseMatiere(enseignant.getId(), classeId, matiereId);
    }

    /**
     * Vérifie que l'enseignant authentifié est bien affecté à cette classe/matière (sans comparer
     * à un enseignant_id de référence) - utilisé pour la saisie d'une appréciation par matière,
     * où l'on ne connaît que la classe/matière concernées, pas un "auteur" déclaré - cf. NOT-04.
     *
     * @throws AccessDeniedException si l'enseignant authentifié n'est pas affecté à cette classe/matière.
     */
    public void verifierEnseignantAffecte(UUID classeId, UUID matiereId) {
        Enseignant enseignant = enseignantConnecteSiRestriction();
        if (enseignant == null) {
            return;
        }
        verifierAffectationClasseMatiere(enseignant.getId(), classeId, matiereId);
    }

    /**
     * Vérifie que l'enseignant authentifié est le professeur principal de cette classe - seul
     * habilité à saisir l'appréciation générale du conseil de classe sur le bulletin - cf. NOT-04.
     * L'administration/la pédagogie ne sont jamais restreintes ici.
     *
     * @throws AccessDeniedException si l'enseignant authentifié n'est pas le professeur principal de cette classe.
     */
    public void verifierProfesseurPrincipal(Classe classe) {
        Enseignant enseignant = enseignantConnecteSiRestriction();
        if (enseignant == null) {
            return;
        }
        if (classe.getProfesseurPrincipal() == null || !classe.getProfesseurPrincipal().getId().equals(enseignant.getId())) {
            throw new AccessDeniedException("Seul le professeur principal de cette classe peut saisir l'appréciation générale.");
        }
    }

    /**
     * Vérifie qu'une ressource appartient bien à l'établissement de la requête en cours -
     * cf. V32__multi_etablissement.sql / docs/MULTI_ETABLISSEMENT.md. À appeler avant toute
     * lecture/modification d'une ressource identifiée par son id, dès lors que le module a été
     * basculé en isolation multi-établissement (en cours de déploiement module par module :
     * tant qu'un module n'appelle pas cette méthode, il reste visible depuis n'importe quel
     * établissement, comme avant l'introduction du multi-établissement).
     *
     * @throws AccessDeniedException si la ressource appartient à un autre établissement, ou si
     *                                aucun établissement n'est résolu pour la requête en cours.
     */
    public void verifierMemeEtablissement(UUID etablissementIdDeLaRessource) {
        UUID etablissementCourant = TenantContext.get();
        if (etablissementCourant == null || etablissementIdDeLaRessource == null
                || !etablissementCourant.equals(etablissementIdDeLaRessource)) {
            throw new AccessDeniedException("Cette ressource n'appartient pas à votre établissement.");
        }
    }

    /**
     * Variante de verifierMemeEtablissement pour les ressources Etablissement elles-mêmes (pas
     * de colonne etablissementId propre, l'id de la ressource EST l'id de l'établissement) -
     * cf. EtablissementServiceImpl.findById. Le rôle plateforme SUPER_ADMIN n'est restreint à
     * aucun établissement en particulier (son rattachement à un établissement n'est qu'une
     * contrainte technique de clé étrangère, pas une appartenance) et passe toujours.
     */
    public void verifierMemeEtablissementOuSuperAdmin(UUID idEtablissement) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        boolean estSuperAdmin = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN"));
        if (estSuperAdmin) {
            return;
        }
        verifierMemeEtablissement(idEtablissement);
    }

    /**
     * Variante de verifierMemeEtablissement pour une ressource qui appartient délibérément à
     * DEUX établissements à la fois (ex. DemandeTransfertEleve) - contrairement à toute autre
     * ressource du projet, qui n'a qu'un seul propriétaire. Autorise l'accès si le tenant courant
     * est l'un ou l'autre des deux établissements concernés.
     */
    public void verifierPartiePrenanteTransfert(UUID etablissementOrigineId, UUID etablissementDestinationId) {
        UUID etablissementCourant = TenantContext.get();
        if (etablissementCourant != null
                && (etablissementCourant.equals(etablissementOrigineId) || etablissementCourant.equals(etablissementDestinationId))) {
            return;
        }
        throw new AccessDeniedException("Vous n'êtes pas autorisé à accéder à cette ressource.");
    }

    /** Vrai pour un enseignant à qui la direction n'a pas ouvert davantage. */
    public boolean limiteASesCours() {
        return enseignantConnecteSiRestriction() != null;
    }

    /** Résout l'enseignant authentifié si le rôle courant est ENSEIGNANT ; sinon null (aucune restriction à appliquer). */
    private Enseignant enseignantConnecteSiRestriction() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            throw new AccessDeniedException("Utilisateur non authentifié.");
        }
        boolean estEnseignant = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ENSEIGNANT"));
        if (!estEnseignant || RolesOuverts.ouvertParUnDroit()) {
            return null;
        }

        Utilisateur utilisateur = utilisateurRepository.findByLogin(authentication.getName())
                .orElseThrow(() -> new AccessDeniedException("Utilisateur introuvable."));
        return enseignantRepository.findByUtilisateurId(utilisateur.getId())
                .orElseThrow(() -> new AccessDeniedException("Aucun profil enseignant n'est lié à ce compte."));
    }

    private void verifierAffectationClasseMatiere(UUID enseignantId, UUID classeId, UUID matiereId) {
        Etablissement etablissement = etablissementRepository.findById(TenantContext.get()).orElse(null);
        if (etablissement == null || etablissement.getAnneeScolaireActive() == null) {
            throw new AccessDeniedException("Aucune année scolaire active n'est configurée.");
        }

        boolean estAffecte = !affectationEnseignantRepository.findByEnseignantIdAndClasseIdAndMatiereIdAndAnneeScolaireId(
                enseignantId, classeId, matiereId, etablissement.getAnneeScolaireActive().getId()).isEmpty();
        if (!estAffecte) {
            throw new AccessDeniedException("Vous n'êtes pas affecté à cette classe pour cette matière.");
        }
    }
}
