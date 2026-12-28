package com.gestionscolaire.universite.service;

import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.NotificationInterne;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.repository.NotificationInterneRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.CanalMessage;
import com.gestionscolaire.universite.model.Candidature;
import com.gestionscolaire.universite.model.MessageEnvoye;
import com.gestionscolaire.universite.model.ModeleMessage;
import com.gestionscolaire.universite.model.StatutMessage;
import com.gestionscolaire.universite.model.TypeMessage;
import com.gestionscolaire.universite.repository.MessageEnvoyeRepository;
import com.gestionscolaire.universite.repository.ModeleMessageRepository;
import com.gestionscolaire.universite.service.Contacts.Personne;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Écrit à une personne : dans l'application si elle a un compte, et par les canaux que l'université a choisis pour ce type
 * de message (EF-POR-04). Courriels et SMS attendent en base et partent après la transaction : un serveur lent ne bloque
 * personne, et rien ne part si l'opération échoue (cf. EnvoiMessages).
 */
@Component
@RequiredArgsConstructor
class Messagerie {

    private static final int OBJET_MAX = 300;
    private static final int CONTENU_MAX = 6000;

    private final ModeleMessageRepository modeleRepository;
    private final MessageEnvoyeRepository messageRepository;
    private final NotificationInterneRepository notificationRepository;
    private final Contacts contacts;
    private final AccesPublic accesPublic;

    /** Ce que lit la personne dans l'application ; titre et message remplissent aussi le modèle du courriel et du SMS. */
    record Avis(TypeMessage type, TypeNotificationInterne interne, String titre, String message, String lien) {
    }

    /** objet : null pour un SMS. */
    record Texte(String objet, String contenu) {
    }

    ModeleMessage modele(TypeMessage type) {
        UUID etablissement = TenantContext.get();
        return modeleRepository.findByEtablissementIdAndType(etablissement, type).orElseGet(() -> parDefaut(type));
    }

    static ModeleMessage parDefaut(TypeMessage type) {
        return ModeleMessage.builder().type(type).parEmail(type.isEmailParDefaut()).objet(type.getObjet()).texte(type.getTexte()).texteSms(type.getTexteSms()).build();
    }

    /** Vrai si la personne est jointe d'une façon ou d'une autre. */
    boolean etudiant(Eleve eleve, Avis avis) {
        return etudiant(eleve, avis, Map.of());
    }

    /** mots : ceux que ce type de message a en plus. */
    boolean etudiant(Eleve eleve, Avis avis, Map<String, String> mots) {
        return etudiants(List.of(eleve), avis, mots) > 0;
    }

    /** Nombre de personnes jointes. */
    int etudiants(Collection<Eleve> eleves, Avis avis) {
        return etudiants(eleves, avis, Map.of());
    }

    private int etudiants(Collection<Eleve> eleves, Avis avis, Map<String, String> mots) {
        if (eleves.isEmpty()) {
            return 0;
        }
        ModeleMessage modele = modele(avis.type());
        return ecrire(contacts.etudiants(eleves), avis, mots, modele, modele.isParEmail(), modele.isParSms(), null);
    }

    /** secret : code d'accès, écrit MessageEnvoye.CODE dans le message ; null s'il n'y en a pas. Rend vrai si un message part. */
    boolean candidat(Candidature candidature, UUID formationId, String message, String secret) {
        ModeleMessage modele = modele(TypeMessage.CANDIDATURE);
        Avis avis = new Avis(TypeMessage.CANDIDATURE, null, "Votre candidature " + candidature.getNumero(), message, null);
        List<MessageEnvoye> messages = messages(contacts.candidat(candidature, formationId), avis, Map.of("numero", candidature.getNumero()), modele, modele.isParEmail(), modele.isParSms(), null,
                accesPublic.nomUniversite());
        messages.stream().filter(m -> m.getContenu().contains(MessageEnvoye.CODE) && m.getAdresse() != null).forEach(m -> m.setSecret(secret));
        messageRepository.saveAll(messages);
        return messages.stream().anyMatch(m -> m.getAdresse() != null);
    }

    int ecrire(Collection<Personne> personnes, Avis avis, Map<String, String> mots, ModeleMessage modele, boolean parEmail, boolean parSms, UUID annonceId) {
        String universite = accesPublic.nomUniversite();
        LocalDateTime maintenant = LocalDateTime.now();
        List<NotificationInterne> avisInternes = new ArrayList<>();
        List<MessageEnvoye> aEnvoyer = new ArrayList<>();
        int joints = 0;
        for (Personne p : personnes) {
            if (p.compte() != null) {
                avisInternes.add(NotificationInterne.builder().destinataire(p.compte()).type(avis.interne()).titre(avis.titre()).message(avis.message()).lienCible(avis.lien()).referenceId(annonceId)
                        .dateCreation(maintenant).build());
            }
            List<MessageEnvoye> messages = messages(p, avis, mots, modele, parEmail, parSms, annonceId, universite);
            aEnvoyer.addAll(messages);
            if (p.compte() != null || messages.stream().anyMatch(m -> m.getAdresse() != null)) {
                joints++;
            }
        }
        notificationRepository.saveAll(avisInternes);
        messageRepository.saveAll(aEnvoyer);
        return joints;
    }

    private List<MessageEnvoye> messages(Personne p, Avis avis, Map<String, String> mots, ModeleMessage modele, boolean parEmail, boolean parSms, UUID annonceId, String universite) {
        Map<String, String> valeurs = valeurs(p, avis, mots, universite);
        List<MessageEnvoye> messages = new ArrayList<>();
        if (parEmail) {
            messages.add(message(p, avis.type(), CanalMessage.EMAIL, p.email(), email(modele, valeurs), annonceId));
        }
        if (parSms) {
            messages.add(message(p, avis.type(), CanalMessage.SMS, p.telephone(), new Texte(null, sms(modele, valeurs)), annonceId));
        }
        return messages;
    }

    private static MessageEnvoye message(Personne p, TypeMessage type, CanalMessage canal, String adresse, Texte texte, UUID annonceId) {
        LocalDateTime maintenant = LocalDateTime.now();
        return MessageEnvoye.builder().type(type).canal(canal).destinataire(p.nomComplet()).eleveId(p.eleveId()).candidatureId(p.candidatureId()).enseignantId(p.enseignantId())
                .formationId(p.formationId()).annonceId(annonceId).adresse(adresse).objet(texte.objet()).contenu(texte.contenu())
                .segments(canal == CanalMessage.SMS ? TexteSms.segments(texte.contenu()) : 0).statut(adresse == null ? StatutMessage.SANS_ADRESSE : StatutMessage.EN_ATTENTE)
                .creeLe(maintenant).prochainLe(adresse == null ? null : maintenant).build();
    }

    static Map<String, String> valeurs(Personne p, Avis avis, Map<String, String> mots, String universite) {
        Map<String, String> valeurs = new HashMap<>(Map.of("prenom", p.prenom(), "nom", p.nom(), "matricule", p.matricule() == null ? "" : p.matricule(), "titre", avis.titre(),
                "message", avis.message(), "universite", universite));
        valeurs.putAll(mots);
        return valeurs;
    }

    static Texte email(ModeleMessage modele, Map<String, String> valeurs) {
        // Un objet tient sur une ligne.
        return new Texte(couper(MotsMessage.remplir(modele.getObjet(), valeurs).replaceAll("\\s+", " "), OBJET_MAX), couper(MotsMessage.remplir(modele.getTexte(), valeurs), CONTENU_MAX));
    }

    static String sms(ModeleMessage modele, Map<String, String> valeurs) {
        return TexteSms.couper(TexteSms.adapter(MotsMessage.remplir(modele.getTexteSms(), valeurs)));
    }

    static String couper(String texte, int longueur) {
        return texte.length() <= longueur ? texte : texte.substring(0, longueur - 1) + "…";
    }
}
