package com.gestionscolaire.repository;

import com.gestionscolaire.model.ChangementClasse;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ChangementClasseRepository extends JpaRepository<ChangementClasse, UUID> {

    @EntityGraph(attributePaths = {"ancienneClasse", "nouvelleClasse", "decidePar"})
    List<ChangementClasse> findByInscriptionEleveIdOrderByEnregistreLeDesc(UUID eleveId);
}
