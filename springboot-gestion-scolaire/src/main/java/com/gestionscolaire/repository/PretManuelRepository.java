package com.gestionscolaire.repository;

import com.gestionscolaire.model.PretManuel;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface PretManuelRepository extends JpaRepository<PretManuel, UUID> {

    @EntityGraph(attributePaths = "eleve")
    List<PretManuel> findByEtablissementIdAndDateRetourIsNullOrderByTitreAscNumeroExemplaireAsc(UUID etablissementId);

    @EntityGraph(attributePaths = "eleve")
    List<PretManuel> findByEleveIdInOrderByDatePretDesc(Collection<UUID> eleves);

    boolean existsByEtablissementIdAndTitreIgnoreCaseAndNumeroExemplaireIgnoreCaseAndDateRetourIsNull(UUID etablissementId, String titre, String numero);
}
