package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.gateway.EmailGateway;
import com.gestionscolaire.gateway.SmsGateway;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.CanalMessage;
import com.gestionscolaire.universite.model.MessageEnvoye;
import com.gestionscolaire.universite.model.ModeleMessage;
import com.gestionscolaire.universite.model.ReglageMessage;
import com.gestionscolaire.universite.model.StatutMessage;
import com.gestionscolaire.universite.model.TypeMessage;
import com.gestionscolaire.universite.repository.CandidatureRepository;
import com.gestionscolaire.universite.repository.MessageEnvoyeRepository;
import com.gestionscolaire.universite.repository.ModeleMessageRepository;
import com.gestionscolaire.universite.repository.ReglageMessageRepository;
import com.gestionscolaire.universite.service.Contacts.Personne;
import com.gestionscolaire.universite.web.MessageDtos.ApercuDto;
import com.gestionscolaire.universite.web.MessageDtos.MessageDto;
import com.gestionscolaire.universite.web.MessageDtos.MessagesDto;
import com.gestionscolaire.universite.web.MessageDtos.ModeleDto;
import com.gestionscolaire.universite.web.MessageDtos.ModeleSaisieDto;
import com.gestionscolaire.universite.web.MessageDtos.ReglageMessageDto;
import com.gestionscolaire.universite.web.MessageDtos.RenvoiResultatDto;
import com.gestionscolaire.universite.web.MessageDtos.ResumeMessagesDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Messages envoyés, à renvoyer s'ils n'ont pas été remis, et leurs modèles (EF-POR-05, EF-POR-06, EF-POR-08). */
@Service
@RequiredArgsConstructor
@Transactional
public class MessageService {

    private static final int PAGE = 50;
    private static final Set<StatutMessage> NON_REMIS = Set.of(StatutMessage.ECHEC, StatutMessage.PLAFOND, StatutMessage.SANS_ADRESSE);

    private final MessageEnvoyeRepository messageRepository;
    private final ModeleMessageRepository modeleRepository;
    private final ReglageMessageRepository reglageRepository;
    private final EleveRepository eleveRepository;
    private final EnseignantRepository enseignantRepository;
    private final CandidatureRepository candidatureRepository;
    private final Messagerie messagerie;
    private final Contacts contacts;
    private final AccesPublic accesPublic;
    private final EmailGateway emailGateway;
    private final SmsGateway smsGateway;
    private final ContexteUniversite contexte;

    // --- Messages envoyés ---

    @Transactional(readOnly = true)
    public MessagesDto lister(StatutMessage statut, CanalMessage canal, TypeMessage type, UUID annonceId, String recherche, int page) {
        Perimetre perimetre = contexte.perimetre();
        Page<MessageEnvoye> trouves = messageRepository.chercher(TenantContext.get(), perimetre.limite(), perimetre.limite() ? perimetre.formations() : List.of(), statut, canal, type, annonceId,
                recherche == null ? "" : recherche.trim().toLowerCase(Locale.ROOT), PageRequest.of(Math.max(0, page), PAGE, Sort.by(Sort.Order.desc("creeLe"), Sort.Order.asc("id"))));
        return new MessagesDto(trouves.map(m -> new MessageDto(m.getId(), m.getType(), m.getCanal(), m.getDestinataire(), m.getAdresse(), m.getObjet(), m.getContenu(), m.getSegments(), m.getStatut(),
                m.getErreur(), m.getTentatives(), m.getCreeLe(), m.getEnvoyeLe())).getContent(), trouves.getTotalElements(), trouves.getTotalPages());
    }

    @Transactional(readOnly = true)
    public ResumeMessagesDto resume() {
        UUID etablissement = TenantContext.get();
        return new ResumeMessagesDto(smsDuMois(), messageRepository.smsEnAttente(etablissement), reglage().getSmsPlafond(), emailGateway.estConfiguree(), smsGateway.estConfiguree());
    }

    /** Les messages non remis repartent, à l'adresse connue aujourd'hui. */
    public RenvoiResultatDto renvoyer(List<UUID> ids) {
        Perimetre perimetre = contexte.perimetre();
        int renvoyes = 0;
        int impossibles = 0;
        for (MessageEnvoye m : messageRepository.verrouiller(TenantContext.get(), Set.copyOf(ids))) {
            if (!NON_REMIS.contains(m.getStatut()) || !perimetre.contient(m.getFormationId())) {
                continue;
            }
            String adresse = adresse(m);
            boolean codePerdu = m.getContenu().contains(MessageEnvoye.CODE) && m.getSecret() == null;
            if (adresse == null || codePerdu) {
                impossibles++;
                continue;
            }
            m.setAdresse(adresse);
            m.setStatut(StatutMessage.EN_ATTENTE);
            m.setErreur(null);
            m.setTentatives(0);
            m.setProchainLe(LocalDateTime.now());
            messageRepository.save(m);
            renvoyes++;
        }
        if (renvoyes > 0) {
            contexte.tracer("RENVOI_MESSAGES", "Message", TenantContext.get(), null, renvoyes + " message(s) renvoyé(s)");
        }
        return new RenvoiResultatDto(renvoyes, impossibles);
    }

    private String adresse(MessageEnvoye m) {
        // L'étudiant d'un avis au garant n'en est pas le destinataire.
        if (m.getType() == TypeMessage.GARANT) {
            return m.getAdresse();
        }
        Personne p = m.getEleveId() != null ? eleveRepository.findById(m.getEleveId()).map(e -> contacts.etudiants(List.of(e)).get(0)).orElse(null)
                : m.getEnseignantId() != null ? enseignantRepository.findById(m.getEnseignantId()).map(contacts::enseignant).orElse(null)
                : m.getCandidatureId() != null ? candidatureRepository.findById(m.getCandidatureId()).map(c -> contacts.candidat(c, null)).orElse(null) : null;
        String connue = p == null ? null : m.getCanal() == CanalMessage.EMAIL ? p.email() : p.telephone();
        return connue == null ? m.getAdresse() : connue;
    }

    // --- Limite de SMS ---

    long smsDuMois() {
        return messageRepository.smsEnvoyes(TenantContext.get(), LocalDate.now().withDayOfMonth(1).atStartOfDay());
    }

    /** SMS encore possibles ce mois-ci, sans ceux qui attendent ; null sans limite. */
    Long smsRestants() {
        Integer plafond = reglage().getSmsPlafond();
        return plafond == null ? null : Math.max(0, plafond - smsDuMois() - messageRepository.smsEnAttente(TenantContext.get()));
    }

    private ReglageMessage reglage() {
        UUID etablissement = TenantContext.get();
        return reglageRepository.findById(etablissement).orElseGet(() -> ReglageMessage.builder().etablissementId(etablissement).build());
    }

    @Transactional(readOnly = true)
    public ReglageMessageDto lireReglage() {
        ReglageMessage r = reglage();
        return new ReglageMessageDto(r.getSmsPlafond(), r.getSmsAlerte());
    }

    public ReglageMessageDto regler(ReglageMessageDto dto) {
        contexte.verrouiller("SMS");
        ReglageMessage r = reglage();
        String avant = decrire(r);
        if (!Objects.equals(r.getSmsPlafond(), dto.smsPlafond()) || r.getSmsAlerte() != dto.smsAlerte()) {
            r.setAlerteLe(null);
        }
        r.setSmsPlafond(dto.smsPlafond());
        r.setSmsAlerte(dto.smsAlerte());
        reglageRepository.saveAndFlush(r);
        contexte.tracer("REGLAGE_SMS", "Etablissement", r.getEtablissementId(), avant, decrire(r));
        return lireReglage();
    }

    private static String decrire(ReglageMessage r) {
        return r.getSmsPlafond() == null ? "SMS sans limite" : r.getSmsPlafond() + " SMS par mois, alerte à " + r.getSmsAlerte() + " %";
    }

    // --- Modèles ---

    @Transactional(readOnly = true)
    public List<ModeleDto> modeles() {
        return Arrays.stream(TypeMessage.values()).map(this::presenter).toList();
    }

    public ModeleDto enregistrer(TypeMessage type, ModeleSaisieDto dto) {
        verifier(type, dto);
        contexte.verrouiller("MODELES");
        ModeleMessage m = messagerie.modele(type);
        String avant = decrire(m);
        m.setParEmail(dto.parEmail());
        m.setParSms(dto.parSms());
        m.setObjet(dto.objet().trim());
        m.setTexte(dto.texte().trim());
        m.setTexteSms(dto.texteSms().trim());
        modeleRepository.saveAndFlush(m);
        contexte.tracer("MODELE_MESSAGE", "ModeleMessage", m.getId(), avant, decrire(m));
        return presenter(type);
    }

    /** Remet les canaux et les textes de départ. */
    public ModeleDto retablir(TypeMessage type) {
        modeleRepository.findByEtablissementIdAndType(TenantContext.get(), type).ifPresent(m -> {
            modeleRepository.delete(m);
            modeleRepository.flush();
            contexte.tracer("MODELE_MESSAGE", "ModeleMessage", m.getId(), decrire(m), type.getLibelle() + " : textes de départ");
        });
        return presenter(type);
    }

    @Transactional(readOnly = true)
    public ApercuDto apercu(TypeMessage type, ModeleSaisieDto dto) {
        verifier(type, dto);
        ModeleMessage m = ModeleMessage.builder().type(type).objet(dto.objet()).texte(dto.texte()).texteSms(dto.texteSms()).build();
        Map<String, String> exemple = Map.ofEntries(Map.entry("prenom", "Awa"), Map.entry("nom", "Diallo"), Map.entry("matricule", "ETU-2026-00042"), Map.entry("etudiant", "Moussa Diallo"), Map.entry("numero", "CAND-2026-00042"),
                Map.entry("formation", "Licence en informatique"), Map.entry("annee", "2026-2027"), Map.entry("retard", "50 000"), Map.entry("reste", "125 000"), Map.entry("echeance", "31/01/2027"),
                Map.entry("titre", titreExemple(type)), Map.entry("message", messageExemple(type)), Map.entry("universite", accesPublic.nomUniversite()));
        return rendre(m, exemple);
    }

    static ApercuDto rendre(ModeleMessage m, Map<String, String> valeurs) {
        Messagerie.Texte email = Messagerie.email(m, valeurs);
        String sms = Messagerie.sms(m, valeurs);
        return new ApercuDto(email.objet(), email.contenu(), sms, TexteSms.segments(sms));
    }

    private static void verifier(TypeMessage type, ModeleSaisieDto dto) {
        for (String texte : List.of(dto.objet(), dto.texte(), dto.texteSms())) {
            MotsMessage.verifier(texte, type.getMots());
        }
        if (type.getMots().contains("message") && !(dto.texte().contains("{message}") && dto.texteSms().contains("{message}"))) {
            throw new RegleGestionException("Gardez {message} dans le courriel et dans le SMS : c'est l'information elle-même.");
        }
    }

    private ModeleDto presenter(TypeMessage type) {
        ModeleMessage m = messagerie.modele(type);
        return new ModeleDto(type, type.getLibelle(), m.isParEmail(), m.isParSms(), m.getObjet(), m.getTexte(), m.getTexteSms(), type.getMots(), m.getId() != null);
    }

    private static String decrire(ModeleMessage m) {
        return m.getType().getLibelle() + " ; courriel " + (m.isParEmail() ? "oui" : "non") + ", SMS " + (m.isParSms() ? "oui" : "non") + " ; " + m.getObjet() + " ; " + m.getTexte() + " ; " + m.getTexteSms();
    }

    private static String titreExemple(TypeMessage type) {
        return switch (type) {
            case CANDIDATURE -> "Votre candidature CAND-2026-00042";
            case REINSCRIPTION -> "Votre réinscription 2026-2027";
            case EMPLOI_DU_TEMPS -> "Séance déplacée";
            case ABSENCE -> "Justificatif accepté";
            case COURS -> "Nouveau devoir";
            case EXAMEN -> "Convocation à un examen";
            case RESULTATS -> "Résultats publiés";
            case DEMANDE -> "Demande acceptée";
            case STAGE -> "Soutenance fixée";
            case BIBLIOTHEQUE -> "Livre à rendre bientôt";
            case DOSSIER -> "Pièce à renouveler";
            case GARANT -> "Résultats publiés";
            case ANNONCE, RELANCE -> "Réunion de rentrée";
        };
    }

    private static String messageExemple(TypeMessage type) {
        return switch (type) {
            case CANDIDATURE -> "Formation demandée : Licence en informatique. Vous êtes admis(e). Présentez-vous au service de la scolarité pour votre inscription.";
            case REINSCRIPTION -> "Votre réinscription en « Licence en informatique », année 2, est enregistrée.";
            case EMPLOI_DU_TEMPS -> "Algorithmique, le 12/01/2027 de 08:00 à 10:00, passe en salle B12.";
            case ABSENCE -> "Votre justificatif pour le 12/01/2027 est accepté.";
            case COURS -> "« Tris et recherches » en Algorithmique : à remettre avant le 20/01/2027 à 18:00.";
            case EXAMEN -> "Algorithmique, le 02/02/2027 de 08:00 à 10:00, Amphi A, place 12.";
            case RESULTATS -> "Licence en informatique, semestre 1 : tes résultats sont disponibles.";
            case DEMANDE -> "Attestation d'inscription. Votre document est prêt.";
            case STAGE -> "Votre soutenance est fixée au 15/06/2027 à 09:00, Amphi A.";
            case BIBLIOTHEQUE -> "« Introduction à l'algorithmique » est à rendre le 15/01/2027.";
            case DOSSIER -> "Ta pièce « Carte d'identité » n'est valable que jusqu'au 15/01/2027. Apporte la nouvelle à la scolarité.";
            case GARANT -> "Les résultats de Moussa Diallo sont publiés : Licence en informatique, semestre 1.";
            case ANNONCE, RELANCE -> "La réunion de rentrée a lieu lundi 5 octobre à 9 h, dans l'amphi A.";
        };
    }
}
