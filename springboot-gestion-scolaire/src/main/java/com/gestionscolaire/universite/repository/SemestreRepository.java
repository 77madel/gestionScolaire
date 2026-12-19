package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Semestre;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SemestreRepository extends JpaRepository<Semestre, UUID> {
    List<Semestre> findByParcoursIdOrderByNumeroAsc(UUID parcoursId);

    List<Semestre> findByParcoursIdAndNiveauIdOrderByNumeroAsc(UUID parcoursId, UUID niveauId);

    boolean existsByParcoursIdAndNumero(UUID parcoursId, Integer numero);
}
