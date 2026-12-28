package com.gestionscolaire.universite.web;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Échanges des cartes d'étudiant. */
public final class CarteEtudiantDtos {

    private CarteEtudiantDtos() {
    }

    public enum SuiviCarte {
        /** Aucune carte n'a encore été éditée. */
        A_IMPRIMER,
        /** Le dossier a changé depuis l'impression. */
        A_REIMPRIMER,
        /** La dernière carte est perdue ; une nouvelle est à éditer. */
        PERDUE,
        IMPRIMEE
    }

    /** Une inscription validée et sa carte ; code, version et date : ceux de la dernière carte, null s'il n'y en a pas. */
    public record CarteDto(UUID inscriptionId, UUID eleveId, String matricule, String nom, String prenom,
                           UUID formationId, String formationIntitule, int niveau, boolean photo, SuiviCarte suivi,
                           Integer version, String code, LocalDateTime editeeLe) {
    }

    /** adresse : début de l'adresse ouverte par le QR code, à compléter par le code de la carte. total : cartes qui répondent aux filtres, dont une page de 50 au plus est donnée. */
    public record CartesDto(String adresse, boolean photoExigee, Map<UUID, String> formations, int total, List<CarteDto> cartes) {
    }

    /** Un fichier trop gros ne s'ouvre pas partout : l'écran demande les cartes par lots. */
    public record EditionDto(@NotEmpty @Size(max = 100, message = "100 cartes au plus par fichier.") List<@NotNull UUID> inscriptions) {
    }

    public enum ControleCarte {
        VALABLE, PERDUE, REMPLACEE, ANNULEE, SORTI, SUSPENDU, EXPIREE
    }

    /** Ce que voit la personne qui scanne la carte : ce qui y est imprimé, et l'état réel. */
    public record ControleDto(ControleCarte etat, String universite, String matricule, String nom, String prenom,
                              String formation, int niveau, String annee, LocalDate finValidite) {
    }
}
