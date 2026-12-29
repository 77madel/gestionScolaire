package com.gestionscolaire.acces;

import com.gestionscolaire.acces.CodeConnexionDtos.ChoixCompteDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.gateway.SmsGateway;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.util.Telephone;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Un parent se connecte avec son numéro et un code reçu par SMS : pas de mot de passe à retenir. */
@Service
@RequiredArgsConstructor
@Slf4j
public class CodeConnexionService {

    private static final int VALIDITE_MINUTES = 10;
    private static final int DEMANDES_PAR_NUMERO = 3;
    private static final int PERIODE_MINUTES = 15;
    /** Une école entière peut sortir par la même adresse. */
    private static final int DEMANDES_PAR_ADRESSE = 60;
    private static final int ESSAIS = 5;
    private static final SecureRandom HASARD = new SecureRandom();
    private static final String CODE_REFUSE = "Ce code n'est pas bon ou n'est plus valable. Vérifiez-le, ou demandez-en un nouveau.";

    /** utilisateur null : plusieurs comptes, le parent choisit. */
    public record Resultat(Utilisateur utilisateur, List<ChoixCompteDto> choix) {
    }

    private final CodeConnexionRepository repository;
    private final UtilisateurRepository utilisateurRepository;
    private final EtablissementRepository etablissementRepository;
    private final PasswordEncoder passwordEncoder;
    private final SmsGateway smsGateway;
    private final RequeteEnCours requete;

    public boolean actif() {
        return smsGateway.estConfiguree();
    }

    /** Même réponse, et à la même vitesse, que le numéro soit connu ou non. */
    @Transactional
    public void demander(String saisi) {
        if (!smsGateway.estConfiguree()) {
            throw new RegleGestionException("La connexion par SMS n'est pas encore activée. Utilisez votre identifiant, ou voyez avec l'école.");
        }
        String telephone = fin(saisi);
        LocalDateTime maintenant = LocalDateTime.now();
        LocalDateTime debut = maintenant.minusMinutes(PERIODE_MINUTES);
        if (repository.countByTelephoneAndCreeLeAfter(telephone, debut) >= DEMANDES_PAR_NUMERO || repository.countByAdresseAndCreeLeAfter(requete.adresse(), debut) >= DEMANDES_PAR_ADRESSE) {
            throw new RegleGestionException("Trop de codes demandés. Réessayez dans " + PERIODE_MINUTES + " minutes.");
        }
        String code = String.format("%06d", HASARD.nextInt(1_000_000));
        String empreinte = passwordEncoder.encode(code);
        List<Utilisateur> comptes = comptes(telephone);
        repository.save(CodeConnexion.builder().telephone(telephone).empreinte(comptes.isEmpty() ? null : empreinte).adresse(requete.adresse()).creeLe(maintenant)
                .expireLe(maintenant.plusMinutes(VALIDITE_MINUTES)).build());
        if (!comptes.isEmpty()) {
            CompletableFuture.runAsync(() -> envoyer(saisi, code));
        }
    }

    private void envoyer(String telephone, String code) {
        if (!smsGateway.envoyer(Telephone.international(telephone), "DoniSo : votre code de connexion est " + code + ", valable " + VALIDITE_MINUTES + " minutes. Ne le donnez a personne.")) {
            log.error("Échec de l'envoi d'un code de connexion par SMS.");
        }
    }

    /** Un essai faux reste compté malgré l'erreur renvoyée. */
    @Transactional(noRollbackFor = RegleGestionException.class)
    public Resultat verifier(String saisi, String code, UUID compte) {
        String telephone = fin(saisi);
        CodeConnexion demande = repository.findFirstByTelephoneOrderByCreeLeDesc(telephone).orElse(null);
        if (demande == null || demande.isUtilise() || demande.getEssais() >= ESSAIS || demande.getExpireLe().isBefore(LocalDateTime.now())) {
            throw new RegleGestionException(CODE_REFUSE);
        }
        if (demande.getEmpreinte() == null || !passwordEncoder.matches(code, demande.getEmpreinte())) {
            demande.setEssais(demande.getEssais() + 1);
            throw new RegleGestionException(CODE_REFUSE);
        }
        List<Utilisateur> comptes = comptes(telephone);
        if (compte == null && comptes.size() > 1) {
            return new Resultat(null, comptes.stream().map(u -> new ChoixCompteDto(u.getId(), u.getPrenom() + " " + u.getNom(),
                    etablissementRepository.findById(u.getEtablissementId()).map(Etablissement::getNom).orElse(""))).toList());
        }
        Utilisateur utilisateur = comptes.stream().filter(u -> compte == null || u.getId().equals(compte)).findFirst().orElseThrow(() -> new RegleGestionException(CODE_REFUSE));
        demande.setUtilise(true);
        // Le téléphone vient de le reconnaître : le mot de passe tiré au hasard à la création n'a plus à être changé.
        utilisateur.setMotDePasseAChanger(false);
        return new Resultat(utilisateur, List.of());
    }

    private List<Utilisateur> comptes(String telephone) {
        return repository.comptes(telephone).stream().map(id -> utilisateurRepository.findById(id).orElseThrow())
                .filter(u -> u.accesOuvert() && etablissementRepository.findById(u.getEtablissementId()).map(Etablissement::isStatutActif).orElse(false)).toList();
    }

    private static String fin(String saisi) {
        String telephone = Telephone.fin(saisi);
        if (telephone == null) {
            throw new RegleGestionException("Ce numéro n'est pas valide : il faut au moins " + Telephone.CHIFFRES + " chiffres.");
        }
        return telephone;
    }

    @Transactional
    public void effacerAnciens() {
        repository.effacerAvant(LocalDateTime.now().minusDays(1));
    }
}
