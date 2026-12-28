package com.gestionscolaire.universite.service;

import com.gestionscolaire.backup.BackupService;
import com.gestionscolaire.backup.ExecutionSauvegarde;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.RefreshTokenService;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.DoubleAuthentification;
import com.gestionscolaire.universite.model.ReglageSecurite;
import com.gestionscolaire.universite.repository.DoubleAuthentificationRepository;
import com.gestionscolaire.universite.repository.JournalRepository;
import com.gestionscolaire.universite.repository.ReglageSecuriteRepository;
import com.gestionscolaire.universite.repository.SessionOuverteRepository;
import com.gestionscolaire.universite.web.SecuriteDtos.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Écrans de la direction : double authentification, sessions, sauvegardes et journal (EF-SEC-04 à 09). */
@Service
@RequiredArgsConstructor
@Transactional
public class SecuriteService {

    private static final int LIGNES_PAR_PAGE = 50;
    private static final int LIGNES_EXPORTEES = 10_000;
    /** Longueur maximale d'une cellule Excel. */
    private static final int CELLULE_MAX = 32_767;
    private static final DateTimeFormatter DATE_HEURE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    /** La sauvegarde est quotidienne : au-delà, une nuit a été manquée. */
    private static final int RETARD_HEURES = 36;
    private static final Set<Role> SANS_DOUBLE = EnumSet.of(Role.ELEVE, Role.PARENT, Role.SUPER_ADMIN);

    private final ReglageSecuriteRepository reglageRepository;
    private final DoubleAuthentificationRepository doubleRepository;
    private final SessionOuverteRepository sessionRepository;
    private final JournalRepository journalRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final RefreshTokenService refreshTokenService;
    private final SecurityService securityService;
    private final BackupService backupService;
    private final ContexteUniversite contexte;

    // --- Vue d'ensemble ---

    @Transactional(readOnly = true)
    public SecuriteDto vue() {
        UUID id = TenantContext.get();
        ReglageSecurite reglage = lireReglage();
        List<Utilisateur> actifs = utilisateurRepository.findByEtablissementIdAndRoleNot(id, Role.SUPER_ADMIN).stream().filter(u -> Boolean.TRUE.equals(u.getStatutActif())).toList();
        Map<UUID, DoubleAuthentification> doubles = doubleRepository.findByEtablissementId(id).stream().filter(d -> d.getConfirmeeLe() != null)
                .collect(Collectors.toMap(DoubleAuthentification::getUtilisateurId, Function.identity()));
        Set<UUID> jurys = reglage.isJurys() ? new HashSet<>(doubleRepository.membresDeJury(id)) : Set.of();
        List<Role> roles = reglage.listeRoles();
        List<CompteDoubleDto> comptes = actifs.stream().filter(u -> roles.contains(u.getRole()) || jurys.contains(u.getId()))
                .sorted(Comparator.comparing(Utilisateur::getNom, String.CASE_INSENSITIVE_ORDER).thenComparing(Utilisateur::getPrenom)).map(u -> {
                    DoubleAuthentification d = doubles.get(u.getId());
                    return new CompteDoubleDto(u.getId(), nom(u), u.getLogin(), u.getRole(), d == null ? null : d.getConfirmeeLe(), d == null ? 0 : d.empreintesSecours().size());
                }).toList();
        ExecutionDto sauvegarde = derniereSauvegarde();
        return new SecuriteDto(new ReglageSecuriteDto(roles, reglage.isJurys()), comptes, (int) actifs.stream().filter(u -> u.getRole() == Role.ADMINISTRATEUR).count(), sauvegarde,
                sauvegarde.date() == null || sauvegarde.date().isBefore(LocalDateTime.now().minusHours(RETARD_HEURES)),
                backupService.derniere(ExecutionSauvegarde.Type.TEST_RESTAURATION).map(e -> new ExecutionDto(e.debut(), e.reussie())).orElse(new ExecutionDto(null, false)));
    }

    /** Une sauvegarde faite avant le suivi n'a laissé que son fichier. */
    private ExecutionDto derniereSauvegarde() {
        return backupService.derniere(ExecutionSauvegarde.Type.SAUVEGARDE).map(e -> new ExecutionDto(e.debut(), e.reussie()))
                .orElseGet(() -> backupService.lister().stream().filter(s -> s.baseDisponible() && s.dateCreation() != null).findFirst()
                        .map(s -> new ExecutionDto(s.dateCreation(), true)).orElse(new ExecutionDto(null, false)));
    }

    // --- Double authentification ---

    public SecuriteDto regler(ReglageSecuriteDto dto) {
        if (dto.roles().stream().anyMatch(SANS_DOUBLE::contains)) {
            throw new RegleGestionException("La double authentification concerne le personnel de l'université.");
        }
        ReglageSecurite reglage = lireReglage();
        String avant = decrire(reglage);
        reglage.setRoles(dto.roles().stream().distinct().sorted().map(Role::name).collect(Collectors.joining(",")));
        reglage.setJurys(dto.jurys());
        reglageRepository.saveAndFlush(reglage);
        contexte.tracer("REGLAGE_SECURITE", "ReglageSecurite", reglage.getEtablissementId(), avant, decrire(reglage));
        return vue();
    }

    /** Téléphone perdu ou changé : le titulaire en relie un autre à sa prochaine connexion. */
    public SecuriteDto reinitialiser(UUID utilisateurId) {
        Utilisateur u = compte(utilisateurId);
        DoubleAuthentification d = doubleRepository.findById(utilisateurId).orElseThrow(() -> new ResourceNotFoundException("Double authentification", utilisateurId));
        doubleRepository.delete(d);
        doubleRepository.flush();
        contexte.tracer("DOUBLE_AUTHENTIFICATION_REINITIALISEE", "Utilisateur", utilisateurId, u.getLogin(), null);
        return vue();
    }

    private ReglageSecurite lireReglage() {
        UUID id = TenantContext.get();
        return reglageRepository.findById(id).orElseGet(() -> ReglageSecurite.builder().etablissementId(id).build());
    }

    private static String decrire(ReglageSecurite r) {
        return "Double authentification : " + (r.getRoles().isEmpty() ? "aucun rôle" : r.getRoles()) + (r.isJurys() ? ", membres des jurys" : "");
    }

    // --- Sessions ---

    @Transactional(readOnly = true)
    public List<SessionDto> sessions() {
        UUID moi = contexte.utilisateurId();
        return sessionRepository.ouvertes(TenantContext.get(), LocalDateTime.now()).stream()
                .map(s -> new SessionDto(s.getId(), s.getPrenom() + " " + s.getNom(), s.getLogin(), s.getRole(), s.getOuverteLe(), s.getAdresse(), s.getAppareil(), s.getId().equals(moi))).toList();
    }

    /** Sans session active, le jeton de l'appareil est refusé dès la requête suivante (JwtAuthenticationFilter). */
    public List<SessionDto> fermer(UUID utilisateurId) {
        Utilisateur u = compte(utilisateurId);
        if (utilisateurId.equals(contexte.utilisateurId())) {
            throw new RegleGestionException("Pour fermer votre session, déconnectez-vous.");
        }
        u.setSessionId(null);
        utilisateurRepository.saveAndFlush(u);
        refreshTokenService.revoquerTous(u);
        contexte.tracer("FERMETURE_SESSION", "Utilisateur", utilisateurId, u.getLogin(), null);
        return sessions();
    }

    private Utilisateur compte(UUID id) {
        Utilisateur u = utilisateurRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Utilisateur", id));
        securityService.verifierMemeEtablissement(u.getEtablissementId());
        return u;
    }

    private static String nom(Utilisateur u) {
        return u.getPrenom() + " " + u.getNom();
    }

    // --- Journal ---

    @Transactional(readOnly = true)
    public List<String> actions() {
        return journalRepository.actions(TenantContext.get());
    }

    @Transactional(readOnly = true)
    public JournalDto journal(LocalDate du, LocalDate au, String action, String recherche, int page) {
        Page<JournalRepository.Ligne> lignes = chercher(du, au, action, recherche, PageRequest.of(Math.max(0, page), LIGNES_PAR_PAGE));
        return new JournalDto(lignes.map(SecuriteService::ligne).getContent(), lignes.getTotalElements(), lignes.getNumber(), lignes.getTotalPages());
    }

    /** L'export du journal est lui-même inscrit au journal. */
    public byte[] exporter(LocalDate du, LocalDate au, String action, String recherche) {
        Page<JournalRepository.Ligne> lignes = chercher(du, au, action, recherche, PageRequest.of(0, LIGNES_EXPORTEES));
        if (lignes.getTotalElements() > LIGNES_EXPORTEES) {
            throw new RegleGestionException("Plus de " + LIGNES_EXPORTEES + " lignes : choisissez une période plus courte.");
        }
        contexte.tracer("EXPORT_JOURNAL", "JournalAudit", TenantContext.get(), null, "Du " + du.format(ControlePlanning.DATE) + " au " + au.format(ControlePlanning.DATE));
        return ClasseurSimple.generer("Journal", List.of("Date", "Auteur", "Identifiant", "Action", "Objet", "Avant", "Après", "Adresse"), lignes.stream()
                .map(l -> Stream.of(l.getDate().format(DATE_HEURE), l.getAuteur(), l.getLogin(), l.getAction(), l.getObjet(), l.getAvant(), l.getApres(), l.getAdresse()).map(SecuriteService::cellule).toList()).toList());
    }

    private static String cellule(String texte) {
        return texte == null ? "" : texte.substring(0, Math.min(texte.length(), CELLULE_MAX));
    }

    private Page<JournalRepository.Ligne> chercher(LocalDate du, LocalDate au, String action, String recherche, PageRequest page) {
        if (au.isBefore(du)) {
            throw new RegleGestionException("La fin de la période doit suivre son début.");
        }
        return journalRepository.chercher(TenantContext.get(), du.atStartOfDay(), au.plusDays(1).atStartOfDay(), action == null ? "" : action, recherche == null ? "" : recherche.trim(), page);
    }

    private static LigneJournalDto ligne(JournalRepository.Ligne l) {
        return new LigneJournalDto(l.getDate(), l.getAuteur(), l.getLogin(), l.getAction(), l.getObjet(), l.getAvant(), l.getApres(), l.getAdresse());
    }
}
