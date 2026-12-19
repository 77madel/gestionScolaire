package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.NoteLmd;
import com.gestionscolaire.universite.model.SessionExamen;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NoteLmdRepository extends JpaRepository<NoteLmd, UUID> {
    Optional<NoteLmd> findByEcueIdAndEleveIdAndAnneeScolaireIdAndSession(UUID ecueId, UUID eleveId, UUID anneeScolaireId,
                                                                          SessionExamen session);

    List<NoteLmd> findByEcueIdInAndAnneeScolaireId(Collection<UUID> ecueIds, UUID anneeScolaireId);

    /** Toutes années confondues : sert à la capitalisation des UE acquises les années précédentes. */
    List<NoteLmd> findByEcueIdInAndEleveId(Collection<UUID> ecueIds, UUID eleveId);

    List<NoteLmd> findByEcueIdIn(Collection<UUID> ecueIds);
}
