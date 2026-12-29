package com.gestionscolaire.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.gateway.EmailGateway;
import com.gestionscolaire.gateway.SmsGateway;
import com.gestionscolaire.model.EleveTuteur;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.ReglageInscription;
import com.gestionscolaire.model.Tuteur;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.repository.EleveTuteurRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.security.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Rappelle aux familles les pièces qui manquent, au rythme choisi par l'école ; un seul message pour toute la fratrie (INS-11). */
@Service
@RequiredArgsConstructor
@Transactional
public class RelancePiecesService {

    private static final List<StatutDossier> EN_COURS = List.of(StatutDossier.EN_ATTENTE, StatutDossier.INCOMPLET, StatutDossier.A_CORRIGER, StatutDossier.PROVISOIRE);

    private final InscriptionRepository inscriptionRepository;
    private final EleveTuteurRepository lienRepository;
    private final PiecesDossier pieces;
    private final ReglageInscriptionService reglageService;
    private final InscriptionService inscriptionService;
    private final AdressePublique adresse;
    private final EmailGateway emailGateway;
    private final SmsGateway smsGateway;
    private final AuteurCourant auteur;

    private record Manque(Inscription inscription, String texte) {
    }

    /** Chaque jour : les dossiers dont le jour de rappel est venu. */
    public void relancerAutomatiquement() {
        ReglageInscription reglage = reglageService.courant();
        if (!reglage.isRelancesActives()) {
            return;
        }
        LocalDate jour = LocalDate.now();
        List<Inscription> dues = inscriptionRepository.parStatut(TenantContext.get(), EN_COURS, null, Pageable.unpaged()).stream()
                .filter(i -> i.getNombreRelances() < reglage.getRelancesMax())
                .filter(i -> i.getDerniereRelanceLe() == null ? !i.getDateInscription().plusDays(reglage.getPremiereRelanceJours()).isAfter(jour)
                        : !i.getDerniereRelanceLe().plusDays(reglage.getIntervalleJours()).isAfter(jour)).toList();
        relancer(dues);
    }

    /** À la demande du secrétariat ou de la direction. */
    public void relancer(UUID inscriptionId) {
        Inscription inscription = inscriptionService.findById(inscriptionId);
        if (LocalDate.now().equals(inscription.getDerniereRelanceLe())) {
            throw new RegleGestionException("Cette famille a déjà reçu un rappel aujourd'hui.");
        }
        if (pieces.etat(inscription).manquantes().isEmpty()) {
            throw new RegleGestionException("Toutes les pièces demandées sont reçues.");
        }
        if (relancer(List.of(inscription)) == 0) {
            throw new RegleGestionException("Le rappel n'est pas parti : la famille n'a ni e-mail ni téléphone utilisable, ou l'envoi des messages n'est pas réglé.");
        }
    }

    /** Renvoie le nombre de familles jointes. */
    private int relancer(List<Inscription> inscriptions) {
        Map<UUID, PiecesDossier.Etat> etats = pieces.etats(inscriptions);
        Map<UUID, Tuteur> familles = new LinkedHashMap<>();
        Map<UUID, List<Manque>> manques = new LinkedHashMap<>();
        for (Inscription i : inscriptions) {
            var manquantes = etats.get(i.getId()).manquantes();
            List<EleveTuteur> responsables = manquantes.isEmpty() ? List.of() : lienRepository.findByEleveIdOrderByTuteurPrincipalDescId(i.getEleve().getId());
            if (!responsables.isEmpty()) {
                Tuteur t = responsables.get(0).getTuteur();
                familles.put(t.getId(), t);
                manques.computeIfAbsent(t.getId(), x -> new ArrayList<>()).add(new Manque(i, i.getEleve().getPrenom() + " " + i.getEleve().getNom() + " : " + PiecesDossier.libelle(manquantes)));
            }
        }
        int jointes = 0;
        for (Tuteur t : familles.values()) {
            List<Manque> siens = manques.get(t.getId());
            String ecole = adresse.nom();
            boolean envoye = envoyer(t, ecole, "Bonjour, il manque une pièce au dossier d'inscription. " + String.join(" ; ", siens.stream().map(Manque::texte).toList())
                    + ". Merci de l'apporter au secrétariat. " + ecole);
            siens.forEach(m -> {
                // Un envoi raté se retente à la prochaine échéance, sans compter comme un rappel reçu.
                m.inscription().setDerniereRelanceLe(LocalDate.now());
                if (envoye) {
                    m.inscription().setNombreRelances(m.inscription().getNombreRelances() + 1);
                    auteur.tracer("RAPPEL_PIECES", "Inscription", m.inscription().getId(), null, m.texte());
                }
            });
            jointes += envoye ? 1 : 0;
        }
        return jointes;
    }

    private boolean envoyer(Tuteur t, String ecole, String texte) {
        boolean parMail = t.getEmail() != null && !t.getEmail().isBlank() && emailGateway.envoyer(t.getEmail(), "Pièces à fournir - " + ecole, texte);
        boolean parSms = smsGateway.estConfiguree() && t.getTelephone() != null && smsGateway.envoyer(t.getTelephone(), texte);
        return parMail || parSms;
    }
}
