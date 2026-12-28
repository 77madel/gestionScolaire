package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** Téléphone relié à un compte : son application donne un code différent toutes les 30 secondes. */
@Entity
@Table(name = "univ_double_authentification")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DoubleAuthentification extends EntiteEtablissement {

    @Id
    @Column(name = "utilisateur_id", nullable = false, updatable = false)
    private UUID utilisateurId;

    /** Chiffrée. */
    @Column(nullable = false, length = 200)
    private String cle;

    @Column(name = "confirmee_le")
    private LocalDateTime confirmeeLe;

    @Column(name = "dernier_pas", nullable = false)
    private long dernierPas;

    /** Empreintes séparées par des virgules ; un code utilisé en est retiré. */
    @Column(name = "codes_secours", nullable = false, columnDefinition = "TEXT")
    private String codesSecours;

    @Column(nullable = false)
    private int echecs;

    @Column(name = "bloquee_jusqua")
    private LocalDateTime bloqueeJusqua;

    public List<String> empreintesSecours() {
        return Arrays.stream(codesSecours.split(",")).filter(e -> !e.isEmpty()).toList();
    }
}
