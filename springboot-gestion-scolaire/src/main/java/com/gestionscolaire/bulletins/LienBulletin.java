package com.gestionscolaire.bulletins;

import com.gestionscolaire.dto.BulletinsDtos.BulletinOuvertDto;
import com.gestionscolaire.dto.BulletinsDtos.LienBulletinDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.messages.MessagesFamilles;
import com.gestionscolaire.model.Bulletin;
import com.gestionscolaire.model.DiffusionBulletin;
import com.gestionscolaire.model.Tuteur;
import com.gestionscolaire.repository.DiffusionBulletinRepository;
import com.gestionscolaire.security.Empreinte;
import com.gestionscolaire.service.AdressePublique;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.UUID;

/**
 * Le lien personnel reçu par SMS ou par e-mail : il n'ouvre rien sans le code envoyé au numéro que l'école connaît (NOT-19).
 * Seules les empreintes du lien et du code sont gardées.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class LienBulletin {

    private static final int ESSAIS = 5, CODES = 5, MINUTES_CODE = 15, MINUTES_ACCES = 30;
    private static final SecureRandom HASARD = new SecureRandom();

    private final DiffusionBulletinRepository repository;
    private final MessagesFamilles messages;
    private final ImpressionBulletins impression;
    private final AdressePublique adresse;

    static String jeton() {
        byte[] octets = new byte[18];
        HASARD.nextBytes(octets);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(octets);
    }

    static String empreinte(String texte) {
        return Empreinte.de(texte);
    }

    @Transactional(readOnly = true)
    public UUID ecole(String jeton) {
        return repository.ecoleDuLien(empreinte(jeton)).orElseThrow(LienBulletin::perime);
    }

    public LienBulletinDto lire(String jeton) {
        DiffusionBulletin d = trouver(jeton);
        return new LienBulletinDto(adresse.nom(), masque(d.getTuteur()), codeEnCours(d));
    }

    public LienBulletinDto envoyerCode(String jeton) {
        DiffusionBulletin d = trouver(jeton);
        LocalDateTime maintenant = LocalDateTime.now();
        if (d.getCodeEnvoyeLe() != null && d.getCodeEnvoyeLe().isAfter(maintenant.minusMinutes(1)) && d.getCodesEnvoyes() > 0) {
            throw new RegleGestionException("Un code vient de partir. Attendez une minute avant d'en demander un autre.");
        }
        if (d.getCodesEnvoyes() >= CODES) {
            throw new RegleGestionException("Trop de codes ont été demandés pour ce lien. Appelez l'école pour en recevoir un nouveau.");
        }
        String code = String.format("%06d", HASARD.nextInt(1_000_000));
        String parti = messages.envoyerCode(d.getTuteur(), d.getBulletin().getEleve(), code);
        if (parti == null) {
            throw new RegleGestionException("L'école ne peut pas vous envoyer de code pour le moment. Appelez-la.");
        }
        d.setCodeHash(empreinte(jeton + code));
        d.setCodeExpireLe(maintenant.plusMinutes(MINUTES_CODE));
        d.setCodeEnvoyeLe(maintenant);
        d.setCodesEnvoyes(d.getCodesEnvoyes() + 1);
        d.setCodeEssais(0);
        return new LienBulletinDto(adresse.nom(), masque(d.getTuteur()), true);
    }

    /** Un mauvais code est compté même si la page est rechargée. */
    @Transactional(noRollbackFor = RegleGestionException.class)
    public BulletinOuvertDto ouvrir(String jeton, String code) {
        DiffusionBulletin d = trouver(jeton);
        if (!codeEnCours(d) || d.getCodeEssais() >= ESSAIS) {
            throw new RegleGestionException("Ce code ne marche plus. Demandez-en un nouveau.");
        }
        if (!egal(d.getCodeHash(), empreinte(jeton + code))) {
            d.setCodeEssais(d.getCodeEssais() + 1);
            throw new RegleGestionException(d.getCodeEssais() >= ESSAIS ? "Trop d'essais. Demandez un nouveau code." : "Ce n'est pas le bon code.");
        }
        // Le code ne sert qu'une fois : il laisse la place à un accès de quelques minutes, pour lire et confirmer.
        String acces = jeton();
        d.setCodeHash(empreinte(jeton + acces));
        d.setCodeExpireLe(LocalDateTime.now().plusMinutes(MINUTES_ACCES));
        d.setCodesEnvoyes(0);
        d.setOuvertLe(d.getOuvertLe() == null ? LocalDateTime.now() : d.getOuvertLe());
        Bulletin b = d.getBulletin();
        return new BulletinOuvertDto(acces, b.getEleve().getPrenom() + " " + b.getEleve().getNom(), b.getPeriode().getLibelle(), b.getPublieLe().toLocalDate(), d.getConfirmeLe() != null);
    }

    public byte[] pdf(String jeton, String acces) {
        return impression.copie(ouvert(jeton, acces).getBulletin());
    }

    public void confirmer(String jeton, String acces) {
        RemiseBulletins.confirmer(ouvert(jeton, acces));
    }

    private DiffusionBulletin ouvert(String jeton, String acces) {
        DiffusionBulletin d = trouver(jeton);
        if (acces == null || acces.length() < 20 || !codeEnCours(d) || !egal(d.getCodeHash(), empreinte(jeton + acces))) {
            throw new RegleGestionException("Le temps est dépassé. Demandez un nouveau code.");
        }
        return d;
    }

    private static boolean codeEnCours(DiffusionBulletin d) {
        return d.getCodeHash() != null && d.getCodeExpireLe().isAfter(LocalDateTime.now());
    }

    private static boolean egal(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    private DiffusionBulletin trouver(String jeton) {
        return repository.findByJetonHash(empreinte(jeton)).filter(d -> d.getExpireLe().isAfter(LocalDateTime.now()) && d.getBulletin().estRemis()).orElseThrow(LienBulletin::perime);
    }

    private static ResourceNotFoundException perime() {
        return new ResourceNotFoundException("Ce lien ne marche plus. Demandez à l'école de vous le renvoyer.");
    }

    private static String masque(Tuteur t) {
        String numero = t.getTelephone() == null ? "" : t.getTelephone().replaceAll("\\s", "");
        return numero.length() < 4 ? "votre numéro" : "•• •• •• " + numero.substring(numero.length() - 2);
    }
}
