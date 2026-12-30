package com.gestionscolaire.viescolaire;

import com.gestionscolaire.dto.VieScolaireDtos.*;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Signalement;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.SignalementRepository;
import com.gestionscolaire.security.Chiffrement;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.service.NotificationInterneService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Signalement confidentiel d'un harcèlement ou d'une violence (VIE-05). Seule la personne désignée le lit, même la direction ne le voit pas. Rien
 * ne garde le nom de l'auteur, ni la base, ni le journal, ni la notification, sauf s'il choisit de l'écrire.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class Signalements {

    private static final int PAR_JOUR = 3;

    private final SignalementRepository repository;
    private final ReglagesVieScolaire reglages;
    private final EtablissementRepository etablissementRepository;
    private final Chiffrement chiffrement;
    private final NotificationInterneService notifications;
    private final AuteurCourant auteur;

    /** Compté en mémoire seulement : l'écrire dirait qui a signalé. */
    private final Map<UUID, Envois> envois = new ConcurrentHashMap<>();

    private record Envois(LocalDate jour, int nombre) {
    }

    @Transactional(readOnly = true)
    public AccueilSignalementDto accueil() {
        Utilisateur personne = reglages.referent().orElse(null);
        UUID moi = auteur.id();
        return new AccueilSignalementDto(personne == null ? null : personne.getPrenom() + " " + personne.getNom(), etablissementRepository.findById(TenantContext.get()).map(Etablissement::getTelephone).orElse(null),
                personne != null && personne.getId().equals(moi) || !repository.findByDestinataireIdOrderByRecuLeDesc(moi).isEmpty());
    }

    public void envoyer(SignalementSaisiDto dto) {
        Utilisateur personne = reglages.referent().orElseThrow(() -> new RegleGestionException("L'école n'a pas encore désigné la personne qui reçoit les signalements. Parlez-en à un adulte de confiance."));
        Utilisateur moi = auteur.utilisateur();
        LocalDate jour = LocalDate.now();
        envois.values().removeIf(e -> e.jour().isBefore(jour));
        if (envois.merge(moi.getId(), new Envois(jour, 1), (a, b) -> new Envois(jour, a.nombre() + 1)).nombre() > PAR_JOUR) {
            throw new RegleGestionException("Vous avez déjà envoyé " + PAR_JOUR + " signalements aujourd'hui. En cas d'urgence, appelez l'école.");
        }
        repository.save(Signalement.builder().recuLe(jour).destinataireId(personne.getId()).contenu(chiffrement.chiffrer((dto.avecMonNom() ? "De " + moi.getPrenom() + " " + moi.getNom() + " :\n" : "") + dto.contenu().trim())).build());
        notifications.signaler(personne, "Un signalement confidentiel", "Vous seul pouvez le lire. Ouvrez « Signalements ».", "/signalements", null);
    }

    @Transactional(readOnly = true)
    public List<SignalementDto> recus() {
        return repository.findByDestinataireIdOrderByRecuLeDesc(auteur.id()).stream().map(s -> new SignalementDto(s.getId(), s.getRecuLe(), chiffrement.dechiffrer(s.getContenu()), chiffrement.dechiffrer(s.getSuivi()), s.getStatut())).toList();
    }

    public void suivre(UUID id, SuiviSignalementDto dto) {
        Signalement s = repository.findById(id).filter(x -> x.getDestinataireId().equals(auteur.id())).orElseThrow(() -> new ResourceNotFoundException("Signalement", id));
        s.setStatut(dto.statut());
        s.setSuivi(chiffrement.chiffrer(dto.suivi()));
    }
}
