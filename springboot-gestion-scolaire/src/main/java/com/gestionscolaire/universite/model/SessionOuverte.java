package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/** Appareil de la dernière connexion d'un compte : un seul appareil est connecté à la fois. */
@Entity
@Table(name = "univ_session")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SessionOuverte extends EntiteEtablissement {

    @Id
    @Column(name = "utilisateur_id", nullable = false, updatable = false)
    private UUID utilisateurId;

    @Column(name = "session_id", nullable = false)
    private UUID sessionId;

    @Column(name = "ouverte_le", nullable = false)
    private LocalDateTime ouverteLe;

    @Column(length = 45)
    private String adresse;

    @Column(length = 100)
    private String appareil;
}
