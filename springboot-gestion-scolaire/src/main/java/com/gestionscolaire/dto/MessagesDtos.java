package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.*;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/** Messages de l'école aux familles, annonces et rendez-vous. */
public final class MessagesDtos {

    private MessagesDtos() {
    }

    public record MessageFamilleDto(UUID id, LocalDateTime creeLe, TypeMessageFamille type, String objet, String destinataire, String eleve, CanalMessageFamille canal, String adresse, String contenu,
                                    StatutMessageFamille statut, LocalDateTime envoyeLe, LocalDateTime delivreLe, String erreur, BigDecimal cout, boolean remplace) {
    }

    /** Ce que lit le parent. vocal : le même message peut être écouté dans sa langue. */
    public record MessageRecuDto(UUID id, LocalDateTime le, TypeMessageFamille type, String objet, String contenu, String eleve, boolean vocal) {
    }

    public record MesMessagesDto(List<MessageRecuDto> messages, boolean suite, String langue, List<TypeMessageFamille> vocaux, boolean whatsappPropose, boolean whatsappAccord, String numeroWhatsapp) {
    }

    public record AccordWhatsappDto(@NotNull Boolean accepte) {
    }

    public record ReglageMessagesDto(@NotNull Boolean essai, @Pattern(regexp = "\\d{5,40}", message = "L'identifiant du numéro WhatsApp ne contient que des chiffres.") String whatsappNumeroId,
                                     @NotNull @Min(5) @Max(1440) Integer smsSecoursMinutes, @NotNull @DecimalMin("0") @DecimalMax("1000") BigDecimal coutWhatsapp,
                                     @NotNull @DecimalMin("0") @DecimalMax("1000") BigDecimal coutSms, @Min(100) @Max(100000000) Integer plafond, @NotNull @Min(10) @Max(100) Integer alertePct) {
    }

    /** serveur… : la clé de ce service est posée sur le serveur. */
    public record EtatMessagesDto(ReglageMessagesDto reglage, boolean serveurWhatsapp, boolean serveurSms, boolean serveurEmail, BigDecimal depense,
                                  long accords, long accordsAttendus, long arrets, long sansReponse) {
    }

    public record ModeleMessageDto(TypeMessageFamille type, String libelle, boolean modifiable, String texte, String propose, List<String> variables, String whatsappNom, String texteMeta,
                                   String exemple, int sms, List<String> vocaux) {
    }

    public record ModeleSaisiDto(@Size(max = 160) String texte, @Pattern(regexp = "[a-z0-9_]{1,100}", message = "Le nom du modèle WhatsApp n'a que des minuscules, des chiffres et des « _ ».") String whatsappNom) {
    }

    public record NumeroAVerifierDto(UUID tuteurId, String nom, String telephone, String motif, LocalDateTime depuis, List<EnfantDto> enfants) {
    }

    public record EnfantDto(UUID id, String nom) {
    }

    /** cibleId : la classe ou le niveau, selon la portée. */
    public record AnnonceSaisieDto(@NotNull PorteeAnnonce portee, UUID cibleId, Cycle cycle, @NotBlank @Size(max = 100) String titre, @NotBlank @Size(max = 480) String message, boolean confirme) {
    }

    public record EstimationDto(int destinataires, int dansApplication, Map<CanalMessageFamille, Integer> canaux, int sansMoyen, BigDecimal cout, BigDecimal resteBudget, boolean aConfirmer) {
    }

    public record AnnonceEcoleDto(UUID id, LocalDateTime le, String titre, String message, PorteeAnnonce portee, String cible, String expediteur, int destinataires, BigDecimal cout,
                                  Map<StatutMessageFamille, Long> suivi) {
    }

    /** Pour un élève, ou pour les parents de toute une classe. */
    public record RendezVousSaisiDto(UUID eleveId, UUID classeId, @NotNull TypeRendezVous type, @NotNull LocalDateTime dateHeure, @NotBlank @Size(max = 200) String objet, boolean confirme) {
    }

    /** dateHeure : une autre date proposée au parent. */
    public record SuiteRendezVousDto(StatutRendezVous statut, LocalDateTime dateHeure, @Size(max = 200) String reponse) {
    }

    public record DemandeRendezVousDto(@NotNull UUID eleveId, @NotNull LocalDateTime dateHeure, @NotBlank @Size(max = 200) String objet) {
    }

    public record ReponseRendezVousDto(@NotNull Boolean accepte, @Size(max = 200) String reponse) {
    }

    public record RendezVousDto(UUID id, UUID eleveId, String eleve, String parent, String telephone, TypeRendezVous type, LocalDateTime dateHeure, String objet, boolean demandeParParent,
                                StatutRendezVous statut, String reponse, LocalDateTime reponduLe) {
    }
}
