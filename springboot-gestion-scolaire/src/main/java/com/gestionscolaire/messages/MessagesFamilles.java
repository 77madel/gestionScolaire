package com.gestionscolaire.messages;

import com.gestionscolaire.gateway.*;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.NotificationInterneService;
import com.gestionscolaire.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.*;

/**
 * Écrit aux familles : dans l'application si le parent a un compte, et par un seul autre chemin, le moins cher qui marche pour lui (COM-01).
 * Le message est mis en attente ; EnvoiMessagesFamilles le fait partir.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class MessagesFamilles {

    private final MessageFamilleRepository repository;
    private final ModeleMessageEcoleRepository modeleRepository;
    private final ReglageMessageEcoleRepository reglageRepository;
    private final EtablissementRepository etablissementRepository;
    private final NotificationInterneService notifications;
    private final SmsGateway sms;
    private final WhatsAppGateway whatsapp;
    private final EmailGateway email;

    /** objet : titre dans l'application et sujet de l'e-mail. valeurs : les mots du modèle. */
    public record Message(Tuteur tuteur, Eleve eleve, TypeMessageFamille type, String objet, Map<String, String> valeurs, String lien, UUID annonceId, UUID bulletinId) {
        public Message(Tuteur tuteur, Eleve eleve, TypeMessageFamille type, String objet, Map<String, String> valeurs, String lien, UUID annonceId) {
            this(tuteur, eleve, type, objet, valeurs, lien, annonceId, null);
        }
    }

    /** Ce qui vaut pour tous les messages d'une école, lu une fois pour un envoi groupé. */
    record Ecole(String nom, String telephone, ReglageMessageEcole reglage, Map<TypeMessageFamille, ModeleMessageEcole> modeles) {
        String modele(TypeMessageFamille type) {
            ModeleMessageEcole m = modeles.get(type);
            return m == null || m.getTexte() == null ? type.getTexte() : m.getTexte();
        }

        String whatsapp(TypeMessageFamille type) {
            ModeleMessageEcole m = modeles.get(type);
            return m == null ? null : m.getWhatsappNom();
        }
    }

    /** canal null : aucun moyen payant ou e-mail. */
    record Chemin(CanalMessageFamille canal, String adresse, BigDecimal cout) {
    }

    @Transactional(readOnly = true)
    Ecole ecole() {
        Etablissement e = etablissementRepository.findById(TenantContext.get()).orElseThrow();
        return new Ecole(e.getNom(), e.getTelephone(), reglage(), modeleRepository.findByEtablissementId(e.getId()).stream().collect(Collectors.toMap(ModeleMessageEcole::getType, Function.identity())));
    }

    @Transactional(readOnly = true)
    public ReglageMessageEcole reglage() {
        return reglageRepository.findById(TenantContext.get()).orElseGet(() -> ReglageMessageEcole.builder().etablissementId(TenantContext.get()).build());
    }

    /** Le message tel que la famille le lira. */
    @Transactional(readOnly = true)
    public String texte(TypeMessageFamille type, Map<String, String> valeurs) {
        Ecole ecole = ecole();
        return texte(ecole, type, valeurs);
    }

    static String texte(Ecole ecole, TypeMessageFamille type, Map<String, String> valeurs) {
        return ecole.nom() + " : " + TexteMessage.remplir(ecole.modele(type), avecTelephone(ecole, valeurs));
    }

    private static Map<String, String> avecTelephone(Ecole ecole, Map<String, String> valeurs) {
        Map<String, String> completes = new HashMap<>(valeurs);
        completes.putIfAbsent("telephone", ecole.telephone());
        return completes;
    }

    /** Vrai si la famille a au moins un moyen de le recevoir. */
    public boolean envoyer(Message m) {
        return envoyer(ecole(), m);
    }

    /** Ce que coûterait l'envoi de ces messages. */
    @Transactional(readOnly = true)
    public BigDecimal cout(List<Message> messages) {
        Ecole ecole = ecole();
        return messages.stream().map(m -> chemin(ecole, m.tuteur(), m.type(), texte(ecole, m.type(), m.valeurs()), m.valeurs()).cout()).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    boolean envoyer(Ecole ecole, Message m) {
        Tuteur t = m.tuteur();
        Map<String, String> valeurs = avecTelephone(ecole, m.valeurs());
        String contenu = texte(ecole, m.type(), valeurs);
        boolean compte = t.getUtilisateur() != null && Boolean.TRUE.equals(t.getUtilisateur().getStatutActif());
        if (compte) {
            // Dans l'application, le parent est déjà connecté : le lien personnel ne sert à rien.
            Map<String, String> ici = new HashMap<>(valeurs);
            ici.computeIfPresent("lien", (cle, lien) -> "dans votre espace parent.");
            String interne = texte(ecole, m.type(), ici), corps = interne.substring(ecole.nom().length() + 3);
            notifications.signaler(t.getUtilisateur(), m.objet(), Character.toUpperCase(corps.charAt(0)) + corps.substring(1), m.lien(), null);
            enregistrer(m, interne, new Chemin(CanalMessageFamille.APPLICATION, null, BigDecimal.ZERO), null, StatutMessageFamille.DELIVRE);
        }
        Chemin chemin = chemin(ecole, t, m.type(), contenu, valeurs);
        if (chemin.canal() == null) {
            return compte;
        }
        String variables = chemin.canal() != CanalMessageFamille.WHATSAPP ? null : Stream.concat(Stream.of(ecole.nom()),
                TexteMessage.variables(ecole.modele(m.type())).stream().map(v -> valeurs.get(v).replaceAll("\\s+", " "))).collect(Collectors.joining("\n"));
        enregistrer(m, contenu, chemin, variables, ecole.reglage().isEssai() ? StatutMessageFamille.ESSAI : StatutMessageFamille.EN_ATTENTE);
        return true;
    }

    /** Au numéro que l'école connaît, jamais à un autre ; à défaut de SMS, à l'adresse e-mail connue. Rend l'adresse utilisée, ou null. */
    public String envoyerCode(Tuteur t, Eleve eleve, String code) {
        Ecole ecole = ecole();
        String contenu = texte(ecole, TypeMessageFamille.CODE, Map.of("code", code));
        Chemin chemin = smsPossible(ecole.reglage(), t) ? new Chemin(CanalMessageFamille.SMS, t.getTelephone(), coutSms(ecole.reglage(), contenu))
                : t.getEmail() != null && !t.getEmail().isBlank() && email.estConfiguree() ? new Chemin(CanalMessageFamille.EMAIL, t.getEmail(), BigDecimal.ZERO) : null;
        if (chemin == null) {
            return null;
        }
        enregistrer(new Message(t, eleve, TypeMessageFamille.CODE, "Code pour ouvrir le bulletin", Map.of(), null, null), contenu, chemin, null, ecole.reglage().isEssai() ? StatutMessageFamille.ESSAI : StatutMessageFamille.EN_ATTENTE);
        return chemin.adresse();
    }

    private void enregistrer(Message m, String contenu, Chemin chemin, String variables, StatutMessageFamille statut) {
        repository.save(MessageFamille.builder().tuteur(m.tuteur()).eleve(m.eleve()).annonceId(m.annonceId()).bulletinId(m.bulletinId()).type(m.type()).objet(m.objet()).contenu(contenu).variables(variables)
                .canal(chemin.canal()).adresse(chemin.adresse()).statut(statut).creeLe(LocalDateTime.now()).prevuLe(LocalDateTime.now())
                .delivreLe(statut == StatutMessageFamille.DELIVRE ? LocalDateTime.now() : null).build());
    }

    Chemin chemin(Ecole ecole, Tuteur t, TypeMessageFamille type, String contenu, Map<String, String> valeurs) {
        ReglageMessageEcole r = ecole.reglage();
        boolean mail = t.getEmail() != null && !t.getEmail().isBlank() && email.estConfiguree();
        if (t.getCanalPrefere() == CanalFamille.EMAIL && mail) {
            return new Chemin(CanalMessageFamille.EMAIL, t.getEmail(), BigDecimal.ZERO);
        }
        if (t.accepteWhatsapp() && whatsappPret(r) && ecole.whatsapp(type) != null && TexteMessage.complet(ecole.modele(type), avecTelephone(ecole, valeurs))) {
            return new Chemin(CanalMessageFamille.WHATSAPP, t.whatsapp(), r.getCoutWhatsapp());
        }
        if (smsPossible(r, t)) {
            return new Chemin(CanalMessageFamille.SMS, t.getTelephone(), coutSms(r, contenu));
        }
        return mail ? new Chemin(CanalMessageFamille.EMAIL, t.getEmail(), BigDecimal.ZERO) : new Chemin(null, null, BigDecimal.ZERO);
    }

    boolean whatsappPret(ReglageMessageEcole r) {
        return r.getWhatsappNumeroId() != null && (r.isEssai() || whatsapp.estConfiguree());
    }

    boolean smsPossible(ReglageMessageEcole r, Tuteur t) {
        return (r.isEssai() || sms.estConfiguree()) && t.getTelephone() != null && !t.getTelephone().isBlank() && t.getInjoignableLe() == null;
    }

    static BigDecimal coutSms(ReglageMessageEcole r, String contenu) {
        return r.getCoutSms().multiply(BigDecimal.valueOf(TexteSms.segments(contenu)));
    }

    /** Membre du personnel : dans l'application, et par e-mail s'il en a un. Rien de payant. */
    void auPersonnel(Ecole ecole, Utilisateur u, String objet, String texte, String lien, UUID annonceId) {
        notifications.signaler(u, objet, texte, lien, null);
        MessageFamille m = MessageFamille.builder().utilisateur(u).annonceId(annonceId).type(TypeMessageFamille.ANNONCE).objet(objet).contenu(ecole.nom() + " : " + texte).canal(CanalMessageFamille.APPLICATION)
                .statut(StatutMessageFamille.DELIVRE).creeLe(LocalDateTime.now()).prevuLe(LocalDateTime.now()).delivreLe(LocalDateTime.now()).build();
        repository.save(m);
        if (u.getEmail() != null && !u.getEmail().isBlank() && email.estConfiguree()) {
            repository.save(MessageFamille.builder().utilisateur(u).annonceId(annonceId).type(m.getType()).objet(objet).contenu(m.getContenu()).canal(CanalMessageFamille.EMAIL).adresse(u.getEmail())
                    .statut(ecole.reglage().isEssai() ? StatutMessageFamille.ESSAI : StatutMessageFamille.EN_ATTENTE).creeLe(LocalDateTime.now()).prevuLe(LocalDateTime.now()).build());
        }
    }

    /** Demande au parent de répondre « OUI » : cela vérifie son numéro et date son accord (COM-11). */
    void demanderAccord(Ecole ecole, Tuteur t) {
        String contenu = texte(ecole, TypeMessageFamille.ACCORD, Map.of());
        enregistrer(new Message(t, null, TypeMessageFamille.ACCORD, "Accord pour WhatsApp", Map.of(), null, null), contenu, new Chemin(CanalMessageFamille.WHATSAPP, t.whatsapp(), BigDecimal.ZERO), ecole.nom(),
                ecole.reglage().isEssai() ? StatutMessageFamille.ESSAI : StatutMessageFamille.EN_ATTENTE);
        t.setWhatsappDemandeLe(LocalDateTime.now());
    }

    /** Texte libre, en réponse à un message que ce numéro vient d'envoyer. */
    void repondre(Ecole ecole, Tuteur t, String texte) {
        repondre(ecole, t, texte, null);
    }

    /** bulletinId : le bulletin joint à la réponse, ou null. */
    void repondre(Ecole ecole, Tuteur t, String texte, UUID bulletinId) {
        enregistrer(new Message(t, null, TypeMessageFamille.REPONSE, "Réponse automatique", Map.of(), null, null, bulletinId), ecole.nom() + " : " + texte,
                new Chemin(CanalMessageFamille.WHATSAPP, t.whatsapp(), BigDecimal.ZERO), null, ecole.reglage().isEssai() ? StatutMessageFamille.ESSAI : StatutMessageFamille.EN_ATTENTE);
    }
}
