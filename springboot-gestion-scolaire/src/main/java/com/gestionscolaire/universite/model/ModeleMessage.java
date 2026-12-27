package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** Canaux et textes d'un type de message, choisis par l'université. */
@Entity
@Table(name = "univ_modele_message")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ModeleMessage extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private TypeMessage type;

    @Column(name = "par_email", nullable = false)
    private boolean parEmail;

    @Column(name = "par_sms", nullable = false)
    private boolean parSms;

    @Column(nullable = false, length = 150)
    private String objet;

    @Column(nullable = false, length = 2000)
    private String texte;

    @Column(name = "texte_sms", nullable = false, length = 320)
    private String texteSms;
}
