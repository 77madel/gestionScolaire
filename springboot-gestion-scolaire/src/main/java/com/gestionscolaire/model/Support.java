package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.TypeSupport;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Matériel pédagogique d'un Chapitre (PDF, vidéo, lien, document, exercice). Pour un LIEN,
 * urlOuFichier contient directement l'URL externe ; pour les autres types, le chemin relatif
 * renvoyé par StorageService.sauvegarder().
 */
@Entity
@Table(name = "support")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Support extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false, length = 255)
    private String titre;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TypeSupport type;

    @Column(name = "url_ou_fichier", nullable = false, length = 500)
    private String urlOuFichier;

    @Column(name = "nom_fichier_original", length = 255)
    private String nomFichierOriginal;

    @Column(nullable = false)
    private Integer ordre;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "chapitre_id", nullable = false)
    private Chapitre chapitre;

    @Column(name = "date_ajout", nullable = false)
    @Builder.Default
    private LocalDateTime dateAjout = LocalDateTime.now();
}
