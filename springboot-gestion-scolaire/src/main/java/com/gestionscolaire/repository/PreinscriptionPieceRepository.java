package com.gestionscolaire.repository;

import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.*;

public interface PreinscriptionPieceRepository extends JpaRepository<PreinscriptionPiece, UUID> {

    List<PreinscriptionPiece> findByPreinscriptionIdOrderByType(UUID preinscriptionId);

    Optional<PreinscriptionPiece> findByPreinscriptionIdAndType(UUID preinscriptionId, TypePieceJustificative type);
}
