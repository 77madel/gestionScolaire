package com.gestionscolaire.repository;

import com.gestionscolaire.model.Niveau;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface NiveauRepository extends JpaRepository<Niveau, UUID> {

    List<Niveau> findByEtablissementId(UUID etablissementId);

    Optional<Niveau> findByLibelle(String libelle);

    /**
     * Niveau supérieur dans le MÊME établissement, pour proposer le passage (cf. INS-09).
     * La variante sans etablissementId a été retirée : elle pouvait renvoyer le niveau d'un autre
     * établissement de la plateforme.
     */
    Optional<Niveau> findFirstByOrdreGreaterThanAndEtablissementIdOrderByOrdreAsc(Integer ordre, UUID etablissementId);

    /** Existe-t-il un niveau plus avancé dans le même cycle et le même établissement ? (sinon : classe d'examen) */
    boolean existsByCycleAndOrdreGreaterThanAndEtablissementId(com.gestionscolaire.model.enums.Cycle cycle, Integer ordre,
                                                               UUID etablissementId);
}
