package com.gestionscolaire.service;

import com.gestionscolaire.dto.ParametresGenerationEdtDto;
import com.gestionscolaire.model.CreneauEdt;

import java.util.List;
import java.util.UUID;

public interface CreneauEdtService {

    /**
     * Crée un créneau après avoir vérifié l'absence de conflit enseignant/salle/classe
     * sur le même jour et la même plage horaire - cf. règle de gestion EDT-02.
     * Lève RegleGestionException en cas de conflit détecté.
     */
    CreneauEdt creer(CreneauEdt creneau);

    /**
     * Génère automatiquement l'emploi du temps hebdomadaire d'une classe à partir des matières
     * de son niveau/filière (volume horaire hebdomadaire) et des enseignants qui y sont affectés
     * - cf. EDT-01. Les créneaux déjà existants pour cette classe ne sont jamais écrasés ; les
     * matières sans enseignant affecté, ou pour lesquelles il ne reste pas assez de créneaux
     * libres, sont signalées en avertissement plutôt que de bloquer toute la génération.
     */
    ResultatGenerationEdt genererPourClasse(UUID classeId, UUID anneeScolaireId, ParametresGenerationEdtDto parametres);

    /** Même contrôle de conflit, en excluant le créneau modifié lui-même. */
    CreneauEdt modifier(UUID id, CreneauEdt creneau);

    CreneauEdt findById(UUID id);

    List<CreneauEdt> findEmploiDuTempsClasse(UUID classeId, UUID anneeScolaireId);

    List<CreneauEdt> findEmploiDuTempsEnseignant(UUID enseignantId, UUID anneeScolaireId);

    /** Créneaux du jour (aujourd'hui) d'un enseignant, pour lui permettre de faire l'appel - cf. ABS-01. */
    List<CreneauEdt> findCreneauxDuJourEnseignant(UUID enseignantId, UUID anneeScolaireId);

    /** Emploi du temps consulté par salle - cf. EDT-05. */
    List<CreneauEdt> findEmploiDuTempsSalle(UUID salleId, UUID anneeScolaireId);

    void deleteById(UUID id);
}
