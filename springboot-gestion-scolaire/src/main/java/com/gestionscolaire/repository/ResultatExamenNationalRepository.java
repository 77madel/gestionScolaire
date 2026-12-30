package com.gestionscolaire.repository;

import com.gestionscolaire.model.ResultatExamenNational;
import com.gestionscolaire.model.enums.ExamenNational;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ResultatExamenNationalRepository extends JpaRepository<ResultatExamenNational, UUID> {

    Optional<ResultatExamenNational> findByEleveIdAndAnneeScolaireIdAndExamen(UUID eleveId, UUID anneeScolaireId, ExamenNational examen);

    List<ResultatExamenNational> findByAnneeScolaireIdAndExamenAndEtablissementId(UUID anneeScolaireId, ExamenNational examen,
                                                                                  UUID etablissementId);

    List<ResultatExamenNational> findByEtablissementId(UUID etablissementId);
}
