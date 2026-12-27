package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.model.CanalMessage;
import com.gestionscolaire.universite.model.CibleAnnonce;
import com.gestionscolaire.universite.model.StatutMessage;
import com.gestionscolaire.universite.model.TypeMessage;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Messages envoyés, modèles et annonces (EF-POR-04 à 08). */
public final class MessageDtos {

    private MessageDtos() {
    }

    // --- Messages envoyés ---

    public record MessageDto(UUID id, TypeMessage type, CanalMessage canal, String destinataire, String adresse, String objet, String contenu, int segments, StatutMessage statut, String erreur,
                             int tentatives, LocalDateTime creeLe, LocalDateTime envoyeLe) {
    }

    public record MessagesDto(List<MessageDto> lignes, long total, int pages) {
    }

    /** SMS du mois ; plafond : null sans limite. */
    public record ResumeMessagesDto(long smsEnvoyes, long smsEnAttente, Integer smsPlafond, boolean emailConfigure, boolean smsConfigure) {
    }

    public record RenvoiDto(@NotEmpty @Size(max = 500) List<@NotNull UUID> ids) {
    }

    /** impossibles : toujours sans adresse, ou avec un code d'accès qui n'est plus gardé. */
    public record RenvoiResultatDto(int renvoyes, int impossibles) {
    }

    // --- Modèles ---

    /** modifie : diffère du texte de départ. */
    public record ModeleDto(TypeMessage type, String libelle, boolean parEmail, boolean parSms, String objet, String texte, String texteSms, List<String> mots, boolean modifie) {
    }

    public record ModeleSaisieDto(boolean parEmail, boolean parSms, @NotBlank @Size(max = 150) String objet, @NotBlank @Size(max = 2000) String texte, @NotBlank @Size(max = 320) String texteSms) {
    }

    /** Le message tel que le recevrait un étudiant d'exemple. */
    public record ApercuDto(String objet, String texte, String texteSms, int segments) {
    }

    /** Null : sans limite. */
    public record ReglageMessageDto(@Min(0) @Max(10_000_000) Integer smsPlafond, @Min(1) @Max(100) int smsAlerte) {
    }

    // --- Annonces ---

    public record AnnonceSaisieDto(@NotNull UUID anneeId, @NotBlank @Size(max = 100) String titre, @NotBlank @Size(max = 1500) String texte, @NotNull CibleAnnonce cible, UUID uniteId,
                                   UUID formationId, @Min(1) @Max(8) Integer niveau, UUID groupeId, boolean etudiants, boolean enseignants, boolean parEmail, boolean parSms) {
    }

    /** nonJoints : ni compte, ni adresse dans les canaux choisis. smsRestants : null sans limite. */
    public record ApercuAnnonceDto(String cible, int etudiants, int enseignants, int emails, int sms, int nonJoints, Long smsRestants, ApercuDto message) {
    }

    public record AnnonceUniversiteDto(UUID id, String titre, String texte, String cible, boolean etudiants, boolean enseignants, boolean parEmail, boolean parSms, int destinataires, long envoyes,
                                       long enAttente, long nonRemis, String auteur, LocalDateTime publieeLe, LocalDateTime retireeLe, boolean modifiable) {
    }
}
