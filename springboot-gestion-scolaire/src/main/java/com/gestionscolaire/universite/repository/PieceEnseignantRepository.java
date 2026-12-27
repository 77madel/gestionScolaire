package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.PieceEnseignant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PieceEnseignantRepository extends JpaRepository<PieceEnseignant, UUID> {

    List<PieceEnseignant> findByEtablissementIdOrderByDeposeeLeAsc(UUID etablissementId);

    List<PieceEnseignant> findByEnseignantIdOrderByDeposeeLeAsc(UUID enseignantId);
}
