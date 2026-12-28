package com.gestionscolaire.service;

import com.gestionscolaire.backup.BackupService;
import com.gestionscolaire.backup.ExecutionSauvegarde;
import com.gestionscolaire.gateway.EmailGateway;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.FileStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Prévient par e-mail quand le disque est presque plein, ou quand une sauvegarde a échoué ou manque (ENF-DIS-06).
 * Une panne complète ne peut pas s'annoncer elle-même : c'est le workflow « surveillance » de GitHub qui la voit.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SurveillanceService {

    /** La sauvegarde est quotidienne : au-delà, une nuit a été manquée. */
    private static final Duration RETARD_SAUVEGARDE = Duration.ofHours(36);
    private static final DateTimeFormatter MOMENT = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");

    private enum Probleme { DISQUE, SAUVEGARDE }

    private final BackupService backupService;
    private final UtilisateurRepository utilisateurRepository;
    private final EmailGateway emailGateway;

    /** Adresses séparées par des virgules ; vide : les super administrateurs. */
    @Value("${app.surveillance.emails:}")
    private String emails;

    @Value("${app.surveillance.disque-libre-min-pourcent:10}")
    private int disqueLibreMin;

    @Value("${app.storage.dir}")
    private String storageDir;

    private final LocalDateTime demarrage = LocalDateTime.now();
    /** Jour de la dernière alerte de chaque problème : une seule par jour. */
    private final Map<Probleme, LocalDate> alertes = new EnumMap<>(Probleme.class);

    public synchronized void verifier() {
        traiter(Probleme.DISQUE, "Espace disque presque plein", disque());
        traiter(Probleme.SAUVEGARDE, "Sauvegarde à vérifier", sauvegarde());
    }

    /** detail : null quand tout va bien. */
    private void traiter(Probleme probleme, String titre, String detail) {
        if (detail == null) {
            alertes.remove(probleme);
            return;
        }
        if (LocalDate.now().equals(alertes.get(probleme))) {
            return;
        }
        log.error("Surveillance : {}. {}", titre, detail);
        long prevenus = destinataires().stream().filter(d -> emailGateway.envoyer(d, "DoniSo : " + titre, detail)).count();
        // Sans e-mail parti, le prochain passage réessaie.
        if (prevenus > 0) {
            alertes.put(probleme, LocalDate.now());
        }
    }

    private String disque() {
        try {
            Path dossier = Paths.get(storageDir).toAbsolutePath();
            while (!Files.exists(dossier)) {
                dossier = dossier.getParent();
            }
            FileStore disque = Files.getFileStore(dossier);
            long total = disque.getTotalSpace();
            long libre = disque.getUsableSpace();
            return total <= 0 || libre * 100 >= total * disqueLibreMin ? null
                    : "Il reste " + libre / (1024 * 1024) + " Mo sur le disque du serveur, soit " + libre * 100 / total + " %. Libérez de la place avant que les fichiers et les sauvegardes ne soient refusés.";
        } catch (IOException e) {
            log.warn("Surveillance : l'espace disque n'a pas pu être lu", e);
            return null;
        }
    }

    private String sauvegarde() {
        LocalDateTime limite = LocalDateTime.now().minus(RETARD_SAUVEGARDE);
        ExecutionSauvegarde derniere = backupService.derniere(ExecutionSauvegarde.Type.SAUVEGARDE).orElse(null);
        if (derniere != null && !derniere.reussie()) {
            return "La sauvegarde du " + derniere.debut().format(MOMENT) + " a échoué : " + derniere.message();
        }
        // Un serveur qui vient de démarrer n'a pas encore connu l'heure de la sauvegarde.
        if (demarrage.isAfter(limite) || derniere != null && derniere.debut().isAfter(limite)) {
            return null;
        }
        return derniere == null ? "Aucune sauvegarde n'a été faite." : "La dernière sauvegarde date du " + derniere.debut().format(MOMENT) + ".";
    }

    private List<String> destinataires() {
        List<String> choisis = Arrays.stream(emails.split(",")).map(String::trim).filter(e -> !e.isEmpty()).toList();
        return !choisis.isEmpty() ? choisis : utilisateurRepository.findByRoleAndStatutActifTrue(Role.SUPER_ADMIN).stream().map(Utilisateur::getEmail)
                .filter(Objects::nonNull).filter(e -> !e.isBlank()).distinct().toList();
    }
}
