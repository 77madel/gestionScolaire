package com.gestionscolaire.dto;

import java.time.LocalDateTime;

/**
 * Représente un couple de sauvegarde (base de données + fichiers de storage/) partageant le même
 * horodatage - cf. "Sauvegarde & reprise". Les sauvegardes créées avant l'introduction de
 * l'archive de fichiers n'ont que la base (fichiersDisponibles=false), ce qui reste valide.
 */
public record SauvegardeDto(
        String horodatage,
        LocalDateTime dateCreation,
        boolean baseDisponible,
        long tailleBaseOctets,
        String nomFichierBase,
        boolean fichiersDisponibles,
        Long tailleFichiersOctets,
        String nomFichierArchive
) {}
