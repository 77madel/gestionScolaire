package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.*;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** Les mots de l'école pour un type de message. */
@Entity
@Table(name = "modele_message_ecole")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ModeleMessageEcole extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TypeMessageFamille type;

    /** null : le texte proposé par l'application. */
    @Column(length = 160)
    private String texte;

    /** Nom du modèle accepté par WhatsApp ; null : ce message ne part pas par WhatsApp. */
    @Column(name = "whatsapp_nom", length = 100)
    private String whatsappNom;
}
