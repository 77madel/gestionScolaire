package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Demande ou réclamation d'un étudiant (EF-REC-01 à 06). */
@Entity
@Table(name = "univ_demande")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DemandeEtudiant extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false, updatable = false, length = 30)
    private String numero;

    @Column(name = "type_id", nullable = false, updatable = false)
    private UUID typeId;

    @Column(name = "eleve_id", nullable = false, updatable = false)
    private UUID eleveId;

    @Column(nullable = false, updatable = false, length = 2000)
    private String message;

    /** Note contestée, formation voulue ou établissement d'accueil. */
    @Column(updatable = false, length = 500)
    private String cible;

    @Column(name = "pv_id", updatable = false)
    private UUID pvId;

    @Column(name = "ec_id", updatable = false)
    private UUID ecId;

    @Column(name = "formation_id", updatable = false)
    private UUID formationId;

    @Column(updatable = false, length = 255)
    private String fichier;

    @Column(name = "nom_fichier", updatable = false, length = 255)
    private String nomFichier;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatutDemande statut;

    @Column(name = "deposee_le", nullable = false, updatable = false)
    private LocalDateTime deposeeLe;

    /** Date annoncée à l'étudiant. */
    @Column(nullable = false, updatable = false)
    private LocalDate echeance;

    @Column(nullable = false, updatable = false, length = 60)
    private String circuit;

    /** Rang, dans le circuit, du service qui a la demande. */
    @Column(nullable = false)
    private int etape;

    @Column(name = "etape_depuis", nullable = false)
    private LocalDateTime etapeDepuis;

    /** Le service n'a pas répondu à temps : son responsable peut répondre aussi. */
    @Column(name = "remontee_le")
    private LocalDateTime remonteeLe;

    @Column(length = 1000)
    private String reponse;

    @Column(name = "reponse_fichier", length = 255)
    private String reponseFichier;

    @Column(name = "reponse_nom", length = 255)
    private String reponseNom;

    @Column(name = "close_le")
    private LocalDateTime closeLe;

    @Column(name = "close_par_id")
    private UUID closeParId;

    public List<ServiceDemande> services() {
        return ServiceDemande.lire(circuit);
    }

    public ServiceDemande service() {
        return services().get(etape);
    }

    /** Le dernier service du circuit décide ; les autres donnent un avis. */
    public boolean estADecider() {
        return etape == services().size() - 1;
    }
}
