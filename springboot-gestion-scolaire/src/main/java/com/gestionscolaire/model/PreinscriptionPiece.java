package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;

import com.gestionscolaire.model.enums.TypePieceJustificative;
import java.util.UUID;

@Entity
@Table(name = "preinscription_piece")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PreinscriptionPiece extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "preinscription_id")
    private UUID preinscriptionId;
    @Enumerated(EnumType.STRING)
    private TypePieceJustificative type;
    @Column(name = "nom_fichier")
    private String nomFichier;
    @Column(name = "chemin_fichier")
    private String cheminFichier;
}
