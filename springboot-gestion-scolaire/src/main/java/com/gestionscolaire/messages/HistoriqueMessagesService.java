package com.gestionscolaire.messages;

import com.gestionscolaire.acces.*;
import com.gestionscolaire.dto.MessagesDtos.*;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/** Ce que l'école a écrit, vu par le personnel et par le parent ; numéros à vérifier (COM-04, COM-09). */
@Service
@RequiredArgsConstructor
@Transactional
public class HistoriqueMessagesService {

    private static final Set<TypeMessageFamille> ARGENT = EnumSet.of(TypeMessageFamille.PAIEMENT, TypeMessageFamille.ECHEANCE, TypeMessageFamille.BULLETIN_RETENU, TypeMessageFamille.REPONSE);

    private final MessageFamilleRepository repository;
    private final MessageVocalRepository vocalRepository;
    private final TuteurRepository tuteurRepository;
    private final EleveTuteurRepository lienRepository;
    private final MessagesFamilles messages;
    private final DroitsEcole droits;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public Page<MessageFamilleDto> lister(TypeMessageFamille type, CanalMessageFamille canal, StatutMessageFamille statut, UUID annonceId, String q, Pageable page) {
        // Les montants d'une famille ne se lisent qu'avec le droit de voir ses paiements.
        boolean argent = droits.de(auteur.utilisateur()).contains(DroitEcole.PAIEMENTS_ENCAISSER);
        List<TypeMessageFamille> types = Arrays.stream(TypeMessageFamille.values()).filter(t -> (type == null || t == type) && (argent || !ARGENT.contains(t))).toList();
        return types.isEmpty() ? Page.empty(page) : repository.historique(TenantContext.get(), types, canal, statut, annonceId, q.trim(), page).map(m -> new MessageFamilleDto(m.getId(), m.getCreeLe(), m.getType(), m.getObjet(),
                m.getTuteur() != null ? m.getTuteur().getPrenom() + " " + m.getTuteur().getNom() : m.getUtilisateur().getPrenom() + " " + m.getUtilisateur().getNom(), nom(m.getEleve()), m.getCanal(), m.getAdresse(),
                contenu(m), m.getStatut(), m.getEnvoyeLe(), m.getDelivreLe(), m.getErreur(), m.getCout(), m.getOrigineId() != null));
    }

    /** Le lien d'un bulletin et son code n'appartiennent qu'au parent. En mode essai rien ne part : l'école les lit ici. */
    private static String contenu(MessageFamille m) {
        return m.getStatut() == StatutMessageFamille.ESSAI ? m.getContenu() : m.getType() == TypeMessageFamille.CODE ? "Code à usage unique" : m.getType() == TypeMessageFamille.BULLETIN ? m.getContenu().replaceAll("https?://\\S+", "(lien personnel)") : m.getContenu();
    }

    private static String nom(Eleve e) {
        return e == null ? null : e.getPrenom() + " " + e.getNom();
    }

    @Transactional(readOnly = true)
    public List<NumeroAVerifierDto> numerosAVerifier() {
        List<Tuteur> parents = tuteurRepository.injoignables(TenantContext.get());
        Map<UUID, List<EnfantDto>> enfants = new HashMap<>();
        lienRepository.findByTuteurIdIn(parents.stream().map(Tuteur::getId).toList())
                .forEach(l -> enfants.computeIfAbsent(l.getTuteur().getId(), x -> new ArrayList<>()).add(new EnfantDto(l.getEleve().getId(), nom(l.getEleve()))));
        return parents.stream().map(t -> new NumeroAVerifierDto(t.getId(), t.getPrenom() + " " + t.getNom(), t.getTelephone(), t.getInjoignableMotif(), t.getInjoignableLe(), enfants.getOrDefault(t.getId(), List.of()))).toList();
    }

    /** Vérifié avec la famille : on lui écrit de nouveau. */
    public void numeroBon(UUID tuteurId) {
        Tuteur t = tuteurRepository.findById(tuteurId).orElseThrow(() -> new ResourceNotFoundException("Parent", tuteurId));
        t.setInjoignableLe(null);
        t.setInjoignableMotif(null);
        auteur.tracer("NUMERO_VERIFIE", "Tuteur", tuteurId, null, t.getPrenom() + " " + t.getNom());
    }

    @Transactional(readOnly = true)
    public MesMessagesDto lesMiens(int page) {
        Utilisateur moi = auteur.utilisateur();
        Page<MessageFamille> recus = repository.duParent(moi.getId(), PageRequest.of(page, 20, Sort.by(Sort.Direction.DESC, "creeLe")));
        List<Tuteur> fiches = fiches(moi);
        String langue = fiches.stream().map(Tuteur::getLangue).findFirst().orElse("Français");
        List<TypeMessageFamille> vocaux = vocalRepository.disponibles(TenantContext.get()).stream().filter(l -> langue.equals(l[1])).map(l -> (TypeMessageFamille) l[0]).toList();
        return new MesMessagesDto(recus.map(m -> new MessageRecuDto(m.getId(), m.getCreeLe(), m.getType(), m.getObjet(), m.getContenu(), nom(m.getEleve()), vocaux.contains(m.getType()))).getContent(), recus.hasNext(), langue, vocaux,
                messages.reglage().getWhatsappNumeroId() != null && !fiches.isEmpty(), fiches.stream().anyMatch(Tuteur::accepteWhatsapp), fiches.stream().map(Tuteur::whatsapp).findFirst().orElse(null));
    }

    private List<Tuteur> fiches(Utilisateur moi) {
        return lienRepository.findByTuteurUtilisateurId(moi.getId()).stream().map(EleveTuteur::getTuteur).distinct().toList();
    }

    @Transactional(readOnly = true)
    public MessageVocal voix(TypeMessageFamille type) {
        String langue = fiches(auteur.utilisateur()).stream().map(Tuteur::getLangue).findFirst().orElse("Français");
        return vocalRepository.findByEtablissementIdAndTypeAndLangue(TenantContext.get(), type, langue).orElseThrow(() -> new ResourceNotFoundException("Ce message n'existe pas dans votre langue."));
    }

    /** Arrêter vaut tout de suite. Accepter demande la réponse « OUI » depuis WhatsApp, qui prouve le numéro. */
    public void whatsapp(boolean accepte) {
        for (Tuteur t : fiches(auteur.utilisateur())) {
            if (!accepte) {
                t.setWhatsappArretLe(LocalDateTime.now());
                continue;
            }
            t.setWhatsappArretLe(null);
            var ecole = messages.ecole();
            boolean dejaDemande = t.getWhatsappDemandeLe() != null && t.getWhatsappDemandeLe().isAfter(LocalDateTime.now().minusDays(1));
            if (t.getWhatsappAccordLe() == null && !dejaDemande && messages.whatsappPret(ecole.reglage()) && ecole.whatsapp(TypeMessageFamille.ACCORD) != null) {
                messages.demanderAccord(ecole, t);
            }
        }
    }
}
