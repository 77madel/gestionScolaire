package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.pdf.QrCodeGenerator;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.CleApplication;
import com.gestionscolaire.security.EtapeConnexion;
import com.gestionscolaire.security.EtapeConnexion.Etape;
import com.gestionscolaire.security.ExtensionSecurite;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.JournalAuditService;
import com.gestionscolaire.universite.model.DoubleAuthentification;
import com.gestionscolaire.universite.model.ReglageSecurite;
import com.gestionscolaire.universite.model.SessionOuverte;
import com.gestionscolaire.universite.repository.DoubleAuthentificationRepository;
import com.gestionscolaire.universite.repository.JournalRepository;
import com.gestionscolaire.universite.repository.ReglageSecuriteRepository;
import com.gestionscolaire.universite.repository.SessionOuverteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Connexion, mots de passe et comptes d'une université (EF-SEC-01 à 08). Une école garde les règles du socle. */
@Service
@RequiredArgsConstructor
@Transactional
public class SecuriteConnexion implements ExtensionSecurite {

    /** Un garant n'atteint rien d'autre : le reste du socle montrerait la fiche et les listes de l'établissement (EF-POR-03). */
    private static final List<String> ADRESSES_GARANT = List.of("/api/universite/garant/", "/api/mon-compte", "/api/auth/", "/api/public/", "/api/etablissement/profil", "/api/espace-eleve/notifications");
    /** Une université change l'identité dans le dossier, qui en garde l'historique ; un étudiant ne se supprime pas, son dossier se réunit à un autre ou s'archive. */
    private static final Pattern FICHE_ECOLE = Pattern.compile("/api/eleves/[^/]+(/restaurer)?/?");
    private static final int CODES_SECOURS = 8;
    private static final int LONGUEUR_MOT_DE_PASSE = 12;
    private static final int TAILLE_QR = 260;
    private static final String CODE_TEMPORAIRE = "\\d{6}";
    private static final String CODE_FAUX = "Ce code n'est pas bon. Attendez le code suivant et réessayez.";

    private final ReglageSecuriteRepository reglageRepository;
    private final DoubleAuthentificationRepository doubleRepository;
    private final SessionOuverteRepository sessionRepository;
    private final JournalRepository journalRepository;
    private final EtablissementRepository etablissementRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final JournalAuditService journal;
    private final RequeteEnCours requete;
    private final DroitsCompte droitsCompte;
    private final PerimetreCompte perimetreCompte;
    private final CleApplication cleApplication;

    @Value("${app.securite.tentatives-max-connexion}")
    private int essaisMax;

    @Value("${app.securite.duree-verrouillage-minutes}")
    private long blocageMinutes;

    // --- Double authentification ---

    @Override
    public Optional<EtapeConnexion> avantOuverture(Utilisateur utilisateur, String code) {
        if (!soumis(utilisateur)) {
            return Optional.empty();
        }
        String saisi = code == null ? "" : code.replaceAll("[\\s-]", "");
        DoubleAuthentification d = doubleRepository.verrouiller(utilisateur.getId()).orElse(null);
        if (d == null || d.getConfirmeeLe() == null && saisi.isEmpty()) {
            return Optional.of(relier(utilisateur, d));
        }
        Etape etape = d.getConfirmeeLe() == null ? Etape.ENROLEMENT : Etape.CODE;
        if (d.getBloqueeJusqua() != null && d.getBloqueeJusqua().isAfter(LocalDateTime.now())) {
            return Optional.of(EtapeConnexion.message(etape, "Trop de codes faux. Réessayez dans " + blocageMinutes + " minutes."));
        }
        if (saisi.isEmpty()) {
            return Optional.of(EtapeConnexion.message(etape, "Saisissez le code de votre application d'authentification."));
        }
        if (!accepter(d, saisi)) {
            d.setEchecs(d.getEchecs() + 1);
            boolean bloque = d.getEchecs() >= essaisMax;
            if (bloque) {
                d.setEchecs(0);
                d.setBloqueeJusqua(LocalDateTime.now().plusMinutes(blocageMinutes));
            }
            tracer(utilisateur, bloque ? "DOUBLE_AUTHENTIFICATION_BLOQUEE" : "DOUBLE_AUTHENTIFICATION_ECHOUEE", null);
            return Optional.of(EtapeConnexion.message(etape, bloque ? "Trop de codes faux. Réessayez dans " + blocageMinutes + " minutes." : CODE_FAUX));
        }
        d.setEchecs(0);
        d.setBloqueeJusqua(null);
        if (d.getConfirmeeLe() == null) {
            d.setConfirmeeLe(LocalDateTime.now());
            tracer(utilisateur, "DOUBLE_AUTHENTIFICATION_ACTIVEE", null);
        }
        return Optional.empty();
    }

    /** Un code de secours ne sert qu'une fois, et seulement après la première connexion avec le téléphone. */
    private boolean accepter(DoubleAuthentification d, String saisi) {
        if (saisi.matches(CODE_TEMPORAIRE)) {
            OptionalLong pas = CodeTemporaire.verifier(CodeTemporaire.dechiffrer(d.getCle(), cleApplication.valeur()), saisi, Instant.now().getEpochSecond(), d.getDernierPas());
            pas.ifPresent(d::setDernierPas);
            return pas.isPresent();
        }
        String empreinte = AccesPublic.empreinte(saisi);
        List<String> restants = d.empreintesSecours();
        if (d.getConfirmeeLe() == null || !restants.contains(empreinte)) {
            return false;
        }
        d.setCodesSecours(restants.stream().filter(e -> !e.equals(empreinte)).collect(Collectors.joining(",")));
        return true;
    }

    private EtapeConnexion relier(Utilisateur utilisateur, DoubleAuthentification existante) {
        byte[] cle = CodeTemporaire.tirerCle();
        List<String> codes = Stream.generate(AccesPublic::tirerCode).limit(CODES_SECOURS).toList();
        DoubleAuthentification d = existante != null ? existante : DoubleAuthentification.builder().utilisateurId(utilisateur.getId()).build();
        d.setEtablissementId(utilisateur.getEtablissementId());
        d.setCle(CodeTemporaire.chiffrer(cle, cleApplication.valeur()));
        d.setCodesSecours(codes.stream().map(AccesPublic::empreinte).collect(Collectors.joining(",")));
        doubleRepository.save(d);
        String universite = etablissementRepository.findById(utilisateur.getEtablissementId()).orElseThrow().getNom();
        String texte = CodeTemporaire.base32(cle);
        String adresse = "otpauth://totp/" + encoder(universite + ":" + utilisateur.getLogin()) + "?secret=" + texte + "&issuer=" + encoder(universite);
        return new EtapeConnexion(Etape.ENROLEMENT, "Votre université demande une double authentification.",
                Base64.getEncoder().encodeToString(QrCodeGenerator.genererPng(adresse, TAILLE_QR, 1)), texte, codes);
    }

    private static String encoder(String texte) {
        return URLEncoder.encode(texte, StandardCharsets.UTF_8).replace("+", "%20");
    }

    boolean soumis(Utilisateur utilisateur) {
        if (!universite(utilisateur)) {
            return false;
        }
        ReglageSecurite reglage = reglageRepository.findById(utilisateur.getEtablissementId()).orElse(null);
        return reglage != null && (reglage.listeRoles().contains(utilisateur.getRole())
                || reglage.isJurys() && doubleRepository.membresDeJury(utilisateur.getEtablissementId()).contains(utilisateur.getId()));
    }

    // --- Sessions ---

    @Override
    public void sessionOuverte(Utilisateur utilisateur) {
        if (!universite(utilisateur)) {
            return;
        }
        SessionOuverte s = sessionRepository.findById(utilisateur.getId()).orElseGet(() -> SessionOuverte.builder().utilisateurId(utilisateur.getId()).build());
        s.setEtablissementId(utilisateur.getEtablissementId());
        s.setSessionId(utilisateur.getSessionId());
        s.setOuverteLe(LocalDateTime.now());
        s.setAdresse(requete.adresse());
        s.setAppareil(requete.appareil());
        sessionRepository.save(s);
    }

    /** Une session ouverte avant que la direction n'active la double authentification ne dure pas au-delà de son jeton. */
    @Override
    @Transactional(readOnly = true)
    public void avantProlongation(Utilisateur utilisateur) {
        if (soumis(utilisateur) && doubleRepository.findById(utilisateur.getId()).map(DoubleAuthentification::getConfirmeeLe).isEmpty()) {
            throw new RegleGestionException("Reconnectez-vous pour activer la double authentification.");
        }
    }

    // --- Journal ---

    @Override
    @Transactional(readOnly = true)
    public String adresseAJournaliser(Utilisateur auteur) {
        UUID etablissement = TenantContext.get() != null || auteur == null ? TenantContext.get() : auteur.getEtablissementId();
        return universite(etablissement) ? requete.adresse() : null;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Boolean> autorise(String login, String methode, String chemin) {
        if (!universite(TenantContext.get())) {
            return Optional.empty();
        }
        if (!"GET".equals(methode) && FICHE_ECOLE.matcher(chemin).matches()) {
            return Optional.of(false);
        }
        return garantConnecte() && ADRESSES_GARANT.stream().noneMatch(chemin::startsWith) ? Optional.of(false) : droitsCompte.decider(login, methode, chemin);
    }

    private static boolean garantConnecte() {
        return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_" + Role.PARENT));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Page<Eleve>> etudiantsVisibles(StatutScolarite statut, String motCle, Pageable pageable) {
        return perimetreCompte.etudiants(statut, motCle, pageable);
    }

    /** Une fois par heure au plus pour la même page : le journal reste lisible. */
    @Override
    public void accesRefuse(String methode, String chemin) {
        Authentication connecte = SecurityContextHolder.getContext().getAuthentication();
        if (connecte == null || !universite(TenantContext.get())) {
            return;
        }
        String page = methode + " " + chemin;
        utilisateurRepository.findByLogin(connecte.getName()).filter(u -> !journalRepository
                        .existsByEtablissementIdAndUtilisateurIdAndActionAndNouvelleValeurAndDateActionAfter(u.getEtablissementId(), u.getId(), "ACCES_REFUSE", page, LocalDateTime.now().minusHours(1)))
                .ifPresent(u -> tracer(u, "ACCES_REFUSE", page));
    }

    /** Pendant la connexion, l'établissement de la requête n'est pas encore connu : c'est celui du compte. */
    private void tracer(Utilisateur utilisateur, String action, String valeur) {
        UUID precedent = TenantContext.get();
        TenantContext.set(utilisateur.getEtablissementId());
        try {
            journal.tracer(utilisateur, action, "Utilisateur", utilisateur.getId(), null, valeur);
        } finally {
            TenantContext.set(precedent);
        }
    }

    // --- Comptes ---

    @Override
    @Transactional(readOnly = true)
    public void verifierMotDePasse(Utilisateur utilisateur, String motDePasse) {
        if (motDePasse.length() < LONGUEUR_MOT_DE_PASSE && utilisateur.getRole() != Role.ELEVE && utilisateur.getRole() != Role.PARENT && universite(utilisateur)) {
            throw new RegleGestionException("Pour le personnel, le mot de passe doit contenir au moins " + LONGUEUR_MOT_DE_PASSE + " caractères.");
        }
    }

    /** Proposition PR-24 : personne ne se ferme la porte, et il reste toujours un administrateur. */
    @Override
    @Transactional(readOnly = true)
    public void avantPerteDAcces(Utilisateur utilisateur) {
        if (!universite(utilisateur)) {
            return;
        }
        Authentication connecte = SecurityContextHolder.getContext().getAuthentication();
        if (connecte != null && connecte.getName().equals(utilisateur.getLogin())) {
            throw new RegleGestionException("Vous ne pouvez pas fermer votre propre compte ni changer votre rôle : demandez-le à un autre administrateur.");
        }
        if (utilisateur.getRole() == Role.ADMINISTRATEUR && Boolean.TRUE.equals(utilisateur.getStatutActif())
                && utilisateurRepository.findByRoleAndEtablissementId(Role.ADMINISTRATEUR, utilisateur.getEtablissementId()).stream()
                .noneMatch(a -> Boolean.TRUE.equals(a.getStatutActif()) && !a.getId().equals(utilisateur.getId()))) {
            throw new RegleGestionException("C'est le dernier administrateur de l'université : nommez-en un autre d'abord.");
        }
    }

    private boolean universite(Utilisateur utilisateur) {
        return universite(utilisateur.getEtablissementId());
    }

    private boolean universite(UUID etablissement) {
        return etablissement != null && etablissementRepository.findById(etablissement).map(e -> e.getProfil().moduleActif(Module.LMD)).orElse(false);
    }
}
