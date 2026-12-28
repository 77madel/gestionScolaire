package com.gestionscolaire.universite.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Supports de cours, cahier de textes et devoirs (EF-CRS). */
public final class CoursDtos {

    private CoursDtos() {
    }

    /** seances : celles qui ont commencé ; remplies : celles qui sont au cahier de textes. aRemettre : devoirs que l'étudiant peut encore remettre. */
    public record CoursDto(UUID anneeId, String annee, UUID ecId, String code, String intitule, String formation, int semestre, List<String> groupes,
                           List<String> enseignants, int supports, int seances, int remplies, int devoirs, int aRemettre) {
    }

    public record GroupeCoursDto(UUID id, String nom) {
    }

    public record SeanceCoursDto(UUID id, LocalDateTime debut, LocalDateTime fin, String groupes, boolean commencee, boolean remplie) {
    }

    /** cible : à qui le document est destiné. poids : en octets. */
    public record SupportDto(UUID id, String titre, String description, String lien, String nomFichier, Integer poids, LocalDateTime publieLe, boolean publie,
                             UUID groupeId, UUID seanceId, String cible, String auteur, boolean modifiable) {
    }

    public record CahierDto(UUID id, LocalDate jour, String contenu, String travail, LocalDate travailPour, UUID groupeId, UUID seanceId, String cible,
                            String auteur, boolean modifiable) {
    }

    /** depots et attendus : pour l'enseignant. mien et refus : pour l'étudiant ; refus dit pourquoi il ne peut plus remettre son travail. */
    public record DevoirDto(UUID id, String titre, String consigne, String nomFichier, Integer poids, LocalDateTime publieLe, boolean publie, LocalDateTime limite,
                            boolean retardAccepte, UUID groupeId, String cible, String auteur, boolean modifiable, int depots, int attendus, DepotDto mien, String refus) {
    }

    public record DepotDto(UUID id, String numero, String etudiant, String matricule, String nomFichier, int poids, String empreinte, String commentaire,
                           LocalDateTime deposeLe, boolean enRetard, String retour, LocalDateTime retourLe) {
    }

    public record AbsentDto(String etudiant, String matricule) {
    }

    /** manquants : ceux qui n'ont rien remis. */
    public record DevoirDetailDto(CoursDto cours, DevoirDto devoir, List<DepotDto> depots, List<AbsentDto> manquants) {
    }

    /** redacteur : la personne connectée peut ajouter au cours. groupes et seances : les siens, à qui adresser un document. */
    public record EspaceCoursDto(CoursDto cours, boolean cloture, boolean redacteur, List<GroupeCoursDto> groupes, List<SeanceCoursDto> seances,
                                 List<SupportDto> supports, List<CahierDto> cahier, List<DevoirDto> devoirs, ReglageCoursDto reglage) {
    }

    /** Sans date de publication, le document est visible tout de suite. */
    public record SupportSaisieDto(@NotBlank @Size(max = 150) String titre, @Size(max = 1000) String description,
                                   @Size(max = 500) @Pattern(regexp = "(https?://\\S+)?", message = "Le lien commence par http:// ou https://.") String lien,
                                   UUID groupeId, UUID seanceId, @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime publieLe, MultipartFile fichier) {
    }

    /** Avec une séance, le jour est le sien. */
    public record CahierSaisieDto(UUID seanceId, UUID groupeId, LocalDate jour, @NotBlank @Size(max = 3000) String contenu, @Size(max = 2000) String travail,
                                  LocalDate travailPour) {
    }

    public record DevoirSaisieDto(@NotBlank @Size(max = 150) String titre, @Size(max = 3000) String consigne, UUID groupeId,
                                  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime publieLe,
                                  @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime limite, Boolean retardAccepte, MultipartFile fichier) {
    }

    public record RetourDepotDto(@NotBlank @Size(max = 2000) String retour) {
    }

    /** En Mo. */
    public record ReglageCoursDto(@NotNull @Min(1) @Max(20) Integer supportMo, @NotNull @Min(1) @Max(20) Integer depotMo) {
    }
}
