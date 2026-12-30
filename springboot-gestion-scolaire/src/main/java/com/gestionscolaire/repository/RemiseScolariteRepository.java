package com.gestionscolaire.repository;

import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.*;

public interface RemiseScolariteRepository extends JpaRepository<RemiseScolarite, UUID> {

    @Override
    @EntityGraph(attributePaths = {"inscription.eleve", "inscription.anneeScolaire", "inscription.classe", "demandePar", "decidePar"})
    Optional<RemiseScolarite> findById(UUID id);

    @EntityGraph(attributePaths = {"demandePar", "decidePar"})
    List<RemiseScolarite> findByInscriptionIdInOrderByDemandeLe(Collection<UUID> inscriptionIds);

    @EntityGraph(attributePaths = {"inscription.eleve", "inscription.classe", "demandePar", "decidePar"})
    List<RemiseScolarite> findByInscriptionAnneeScolaireIdAndEtablissementIdOrderByDemandeLeDesc(UUID anneeScolaireId, UUID etablissementId);

    @EntityGraph(attributePaths = {"inscription.eleve", "inscription.classe", "demandePar"})
    List<RemiseScolarite> findByEtablissementIdAndStatutOrderByDemandeLe(UUID etablissementId, StatutRemiseScolarite statut);
}
