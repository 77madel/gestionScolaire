package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.MotifSortie;
import com.gestionscolaire.model.enums.TypeDocumentScolaire;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Documents délivrés par une école, leurs modèles, et les dossiers des anciens élèves. */
public final class DocumentsDtos {

    private DocumentsDtos() {
    }

    /** Un élève pour les certificats et le relevé, une classe pour la liste. */
    public record DemandeDocumentDto(@NotNull TypeDocumentScolaire type, UUID eleveId, UUID classeId, @NotNull UUID anneeScolaireId) {
    }

    public record DocumentDto(UUID id, TypeDocumentScolaire type, String libelle, String numero, String objet, UUID eleveId, LocalDateTime emisLe, String emisPar, int impressions,
                              LocalDateTime annuleLe, String annulePar, String annuleMotif) {
    }

    public record AnnulationDocumentDto(@NotBlank @Size(max = 255) String motif) {
    }

    /** Ce que voit celui qui scanne le QR code. Le nom de famille est réduit à son initiale. */
    public record DocumentPublicDto(String etablissement, String document, String numero, String concerne, LocalDate delivreLe, LocalDate annuleLe) {
    }

    public record AncienEleveDto(UUID eleveId, String matricule, String nom, String prenom, LocalDate dateNaissance, MotifSortie motif, LocalDate dateSortie, String derniereClasse, String derniereAnnee, int documents) {
    }

    // --- Réglages ---

    /** personnalise : l'école a réécrit le texte de départ. */
    public record ModeleDto(TypeDocumentScolaire type, String libelle, String titre, String texte, boolean personnalise, List<VariableDto> variables) {
    }

    public record VariableDto(String nom, String sens) {
    }

    public record ModeleSaisieDto(@NotBlank @Size(max = 100) String titre, @NotBlank @Size(max = 3000) String texte) {
    }

    public record ReglageDocumentDto(@Size(max = 600) String enTete, @Size(max = 100) String ville, @Size(max = 150) String signataire, @Size(max = 100) String fonctionSignataire, boolean visibleFamilles) {
    }

    public record ReglagesDocumentsDto(ReglageDocumentDto reglage, boolean signature, boolean cachet, List<ModeleDto> modeles) {
    }
}
