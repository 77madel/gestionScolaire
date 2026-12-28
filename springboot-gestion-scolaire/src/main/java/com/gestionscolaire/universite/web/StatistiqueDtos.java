package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.model.AxeEtat;
import com.gestionscolaire.universite.model.FormatStatistique;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** Tableaux de bord échangés avec l'application : les mêmes tableaux s'affichent, s'impriment et s'exportent. */
public final class StatistiqueDtos {

    private StatistiqueDtos() {
    }

    /** precedent : même chiffre l'année précédente, absent si on ne peut pas comparer. definition : ce que mesure le chiffre. */
    public record ChiffreDto(String titre, FormatStatistique format, Number valeur, Number precedent, String definition) {
    }

    public record ColonneDto(String titre, FormatStatistique format) {
    }

    /** valeurs : une par colonne, null quand elle n'existe pas. lien : écran du détail. */
    public record LigneDto(List<Object> valeurs, String lien) {
    }

    /** graphique : rang de la colonne à montrer aussi en barres. chaleur : chaque taux se colore selon sa valeur. */
    public record TableauDto(String titre, String note, List<ColonneDto> colonnes, List<LigneDto> lignes, List<Object> total, Integer graphique, boolean chaleur) {
    }

    public record StatistiqueDto(String titre, String entete, String annee, String anneePrecedente, List<ChiffreDto> chiffres, List<TableauDto> tableaux) {
    }

    /** jours : de 1 (lundi) à 7 (dimanche). creneau : en minutes. */
    public record ReglageStatistiqueDto(@NotNull LocalTime ouverture, @NotNull LocalTime fermeture, @Min(30) @Max(480) int creneau,
                                        @NotEmpty List<@NotNull @Min(1) @Max(7) Integer> jours) {
    }

    public record AxeDto(AxeEtat code, String libelle, boolean enColonnes) {
    }

    public record ModeleEtatDto(UUID id, @NotBlank @Size(max = 150) String titre, @Size(max = 500) String entete, @NotNull AxeEtat lignes, AxeEtat sousLignes,
                                @NotNull AxeEtat colonnes, UUID unite) {
    }
}
