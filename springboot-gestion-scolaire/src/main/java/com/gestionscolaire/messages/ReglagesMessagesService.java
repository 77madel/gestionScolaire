package com.gestionscolaire.messages;

import com.gestionscolaire.dto.MessagesDtos.*;
import com.gestionscolaire.exception.*;
import com.gestionscolaire.gateway.*;
import com.gestionscolaire.messages.MessagesFamilles.Ecole;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.util.TexteSms;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/** Ce que l'école choisit : budget, textes, voix, numéro WhatsApp (COM-05 à COM-08, COM-11). */
@Service
@RequiredArgsConstructor
@Transactional
public class ReglagesMessagesService {

    private static final long SON_MAX = 2_000_000;
    private static final Map<String, String> EXEMPLES = Map.ofEntries(Map.entry("enfant", "Awa T."), Map.entry("classe", "7e A"), Map.entry("jour", "lundi 11/10 matin"), Map.entry("retard", "en retard de 10 min"),
            Map.entry("telephone", "20 22 00 00"), Map.entry("periode", "1er trimestre"), Map.entry("montant", "15 000"), Map.entry("attendue", "est attendue"), Map.entry("date", "05/11"),
            Map.entry("recu", "RECU-2026-0458"), Map.entry("pieces", "Awa Traoré : acte de naissance"), Map.entry("heure", "10h00"), Map.entry("objet", "résultats du trimestre"), Map.entry("texte", "…"));

    private final ReglageMessageEcoleRepository reglageRepository;
    private final ModeleMessageEcoleRepository modeleRepository;
    private final MessageVocalRepository vocalRepository;
    private final MessageFamilleRepository messageRepository;
    private final TuteurRepository tuteurRepository;
    private final InscriptionRepository inscriptionRepository;
    private final EtablissementRepository etablissementRepository;
    private final MessagesFamilles messages;
    private final SmsGateway sms;
    private final WhatsAppGateway whatsapp;
    private final EmailGateway email;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public EtatMessagesDto lire() {
        ReglageMessageEcole r = messages.reglage();
        long[] accords = Arrays.stream(tuteurRepository.accordsWhatsapp(TenantContext.get()).get(0)).mapToLong(n -> ((Number) n).longValue()).toArray();
        return new EtatMessagesDto(new ReglageMessagesDto(r.isEssai(), r.getWhatsappNumeroId(), r.getSmsSecoursMinutes(), r.getCoutWhatsapp(), r.getCoutSms(), r.getPlafond(), r.getAlertePct()),
                whatsapp.estConfiguree(), sms.estConfiguree(), email.estConfiguree(), messageRepository.depense(TenantContext.get(), LocalDate.now().withDayOfMonth(1).atStartOfDay()),
                accords[0], accords[1], accords[2], aDemander().size());
    }

    public EtatMessagesDto regler(ReglageMessagesDto dto) {
        ReglageMessageEcole r = messages.reglage();
        String numero = dto.whatsappNumeroId() == null || dto.whatsappNumeroId().isBlank() ? null : dto.whatsappNumeroId();
        if (numero != null && reglageRepository.findByWhatsappNumeroId(numero).filter(x -> !x.getEtablissementId().equals(TenantContext.get())).isPresent()) {
            throw new RegleGestionException("Ce numéro WhatsApp est déjà utilisé par une autre école.");
        }
        if (!Objects.equals(dto.plafond(), r.getPlafond()) || dto.alertePct() != r.getAlertePct()) {
            r.setAlerteLe(null);
        }
        r.setEssai(dto.essai());
        r.setWhatsappNumeroId(numero);
        r.setSmsSecoursMinutes(dto.smsSecoursMinutes());
        r.setCoutWhatsapp(dto.coutWhatsapp());
        r.setCoutSms(dto.coutSms());
        r.setPlafond(dto.plafond());
        r.setAlertePct(dto.alertePct());
        reglageRepository.save(r);
        auteur.tracer("REGLAGE_MESSAGES", "Etablissement", TenantContext.get(), null, (dto.essai() ? "Mode d'essai, " : "") + "limite " + (dto.plafond() == null ? "aucune" : dto.plafond() + " F CFA par mois")
                + ", WhatsApp " + (numero == null ? "non utilisé" : "numéro " + numero));
        return lire();
    }

    @Transactional(readOnly = true)
    public List<ModeleMessageDto> modeles() {
        Ecole ecole = messages.ecole();
        Map<TypeMessageFamille, List<String>> langues = vocalRepository.disponibles(TenantContext.get()).stream()
                .collect(Collectors.groupingBy(l -> (TypeMessageFamille) l[0], Collectors.mapping(l -> (String) l[1], Collectors.toList())));
        return Arrays.stream(TypeMessageFamille.values()).filter(t -> t != TypeMessageFamille.REPONSE && t != TypeMessageFamille.CODE).map(t -> {
            String texte = ecole.modele(t), exemple = ecole.nom() + " : " + TexteMessage.remplir(texte, EXEMPLES);
            return new ModeleMessageDto(t, t.getLibelle(), t.modifiable(), texte, t.getTexte(), t.getVariables(), ecole.whatsapp(t), TexteMessage.pourMeta(texte), exemple, TexteSms.segments(exemple),
                    langues.getOrDefault(t, List.of()));
        }).toList();
    }

    public void ecrire(TypeMessageFamille type, ModeleSaisiDto dto) {
        ModeleMessageEcole m = modeleRepository.findByEtablissementIdAndType(TenantContext.get(), type).orElseGet(() -> ModeleMessageEcole.builder().type(type).build());
        String texte = dto.texte() == null || dto.texte().isBlank() || dto.texte().trim().equals(type.getTexte()) ? null : dto.texte().trim();
        if (texte != null) {
            if (!type.modifiable()) {
                throw new RegleGestionException("Ce message s'écrit au moment de l'envoi.");
            }
            TexteMessage.verifier(type, texte);
        }
        String avant = m.getTexte();
        m.setTexte(texte);
        m.setWhatsappNom(dto.whatsappNom() == null || dto.whatsappNom().isBlank() ? null : dto.whatsappNom());
        modeleRepository.save(m);
        auteur.tracer("MODELE_MESSAGE", "ModeleMessageEcole", m.getId(), avant, type.getLibelle() + " : " + (texte == null ? "texte proposé" : texte));
    }

    public void enregistrerVoix(TypeMessageFamille type, String langue, MultipartFile fichier) {
        if (langue.isBlank() || langue.length() > 30) {
            throw new RegleGestionException("Choisissez la langue de ce message.");
        }
        if (fichier.isEmpty() || fichier.getSize() > SON_MAX) {
            throw new RegleGestionException("Le message vocal doit faire moins de 2 Mo, soit environ deux minutes.");
        }
        try {
            byte[] contenu = fichier.getBytes();
            MessageVocal v = vocalRepository.findByEtablissementIdAndTypeAndLangue(TenantContext.get(), type, langue.trim()).orElseGet(() -> MessageVocal.builder().type(type).langue(langue.trim()).build());
            v.setFormat(format(contenu));
            v.setContenu(contenu);
            vocalRepository.save(v);
            auteur.tracer("MESSAGE_VOCAL", "MessageVocal", v.getId(), null, type.getLibelle() + " en " + langue.trim());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Le nom du fichier ne prouve rien : on lit son début. */
    private static String format(byte[] c) {
        String debut = new String(c, 0, Math.min(c.length, 12), java.nio.charset.StandardCharsets.ISO_8859_1);
        if (debut.startsWith("ID3") || c.length > 1 && (c[0] & 0xFF) == 0xFF && (c[1] & 0xE6) == 0xE2) {
            return "audio/mpeg";
        }
        if (debut.startsWith("OggS")) {
            return "audio/ogg";
        }
        if (debut.length() == 12 && debut.startsWith("ftyp", 4)) {
            return "audio/mp4";
        }
        if (debut.length() == 12 && debut.startsWith("RIFF") && debut.startsWith("WAVE", 8)) {
            return "audio/wav";
        }
        throw new RegleGestionException("Ce fichier n'est pas un son lisible. Utilisez un fichier MP3, M4A, OGG ou WAV.");
    }

    public void retirerVoix(TypeMessageFamille type, String langue) {
        MessageVocal v = voix(type, langue);
        vocalRepository.delete(v);
        auteur.tracer("MESSAGE_VOCAL", "MessageVocal", v.getId(), type.getLibelle() + " en " + langue, "Retiré");
    }

    @Transactional(readOnly = true)
    public MessageVocal voix(TypeMessageFamille type, String langue) {
        return vocalRepository.findByEtablissementIdAndTypeAndLangue(TenantContext.get(), type, langue).orElseThrow(() -> new ResourceNotFoundException("Ce message n'existe pas dans cette langue."));
    }

    /** Familles inscrites cette année à qui l'école n'a encore rien demandé sur WhatsApp. */
    private List<Tuteur> aDemander() {
        AnneeScolaire annee = etablissementRepository.findById(TenantContext.get()).orElseThrow().getAnneeScolaireActive();
        List<UUID> classes = annee == null ? List.of() : inscriptionRepository.findAdmisDeLAnnee(annee.getId()).stream().map(i -> i.getClasse().getId()).distinct().toList();
        return classes.isEmpty() ? List.of() : tuteurRepository.desClasses(classes).stream()
                .filter(t -> t.getWhatsappDemandeLe() == null && t.getWhatsappAccordLe() == null && t.getWhatsappArretLe() == null && t.whatsapp() != null && !t.whatsapp().isBlank()).toList();
    }

    public int demanderLesAccords() {
        Ecole ecole = messages.ecole();
        if (!messages.whatsappPret(ecole.reglage()) || ecole.whatsapp(TypeMessageFamille.ACCORD) == null) {
            throw new RegleGestionException("Réglez d'abord WhatsApp : le numéro de l'école, et le modèle « " + TypeMessageFamille.ACCORD.getLibelle() + " » accepté par Meta.");
        }
        List<Tuteur> parents = aDemander();
        parents.forEach(t -> messages.demanderAccord(ecole, t));
        auteur.tracer("ACCORDS_WHATSAPP", "Etablissement", TenantContext.get(), null, parents.size() + " demande(s) envoyée(s)");
        return parents.size();
    }
}
