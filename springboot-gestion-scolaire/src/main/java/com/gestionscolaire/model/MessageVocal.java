package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.*;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** Un message enregistré à la voix, dans une langue parlée par les familles (COM-05). */
@Entity
@Table(name = "message_vocal")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MessageVocal extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TypeMessageFamille type;

    @Column(nullable = false, length = 30)
    private String langue;

    @Column(nullable = false, length = 30)
    private String format;

    @Column(nullable = false)
    private byte[] contenu;
}
