package com.gestionscolaire.acces;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/** Demande de code faite depuis la page de connexion, sans établissement : le même numéro peut ouvrir un compte dans deux écoles. */
@Entity
@Table(name = "code_connexion")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CodeConnexion {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    /** Huit derniers chiffres. */
    @Column(nullable = false, length = 8)
    private String telephone;

    /** null : aucun parent n'a ce numéro. La demande compte quand même dans la limite. */
    @Column(length = 64)
    private String empreinte;

    @Column(length = 45)
    private String adresse;

    @Column(name = "cree_le", nullable = false)
    private LocalDateTime creeLe;

    @Column(name = "expire_le", nullable = false)
    private LocalDateTime expireLe;

    @Column(nullable = false)
    private int essais;

    @Column(nullable = false)
    private boolean utilise;
}
