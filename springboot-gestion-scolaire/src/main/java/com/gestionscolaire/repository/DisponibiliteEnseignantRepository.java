package com.gestionscolaire.repository;

import com.gestionscolaire.model.DisponibiliteEnseignant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DisponibiliteEnseignantRepository extends JpaRepository<DisponibiliteEnseignant, UUID> {

    List<DisponibiliteEnseignant> findByAnneeScolaireIdAndEtablissementId(UUID anneeScolaireId, UUID etablissementId);

    List<DisponibiliteEnseignant> findByEnseignantIdAndAnneeScolaireId(UUID enseignantId, UUID anneeScolaireId);
}
