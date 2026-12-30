package com.gestionscolaire.repository;

import com.gestionscolaire.model.RendezVous;
import org.springframework.data.jpa.repository.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface RendezVousRepository extends JpaRepository<RendezVous, UUID> {

    @EntityGraph(attributePaths = {"tuteur", "eleve"})
    List<RendezVous> findByEtablissementIdAndDateHeureBetweenOrderByDateHeure(UUID etablissementId, LocalDateTime debut, LocalDateTime fin);

    @EntityGraph(attributePaths = {"tuteur", "eleve"})
    List<RendezVous> findByTuteurUtilisateurIdOrderByDateHeureDesc(UUID utilisateurId);
}
