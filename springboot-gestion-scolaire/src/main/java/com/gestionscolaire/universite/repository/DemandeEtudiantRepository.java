package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.DemandeEtudiant;
import com.gestionscolaire.universite.model.StatutDemande;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DemandeEtudiantRepository extends JpaRepository<DemandeEtudiant, UUID> {

    List<DemandeEtudiant> findByEtablissementIdOrderByDeposeeLeDesc(UUID etablissementId);

    List<DemandeEtudiant> findByEleveIdOrderByDeposeeLeDesc(UUID eleveId);

    List<DemandeEtudiant> findByEtablissementIdAndStatutInAndRemonteeLeIsNull(UUID etablissementId, Collection<StatutDemande> statuts);

    boolean existsByTypeId(UUID typeId);

    /** Un retrait et une décision ne se croisent pas. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM DemandeEtudiant d WHERE d.id = :id")
    Optional<DemandeEtudiant> verrouiller(UUID id);

    @Query("SELECT MAX(d.numero) FROM DemandeEtudiant d WHERE d.etablissementId = :etablissementId AND d.numero LIKE CONCAT(:prefixe, '%')")
    Optional<String> dernierNumero(UUID etablissementId, String prefixe);
}
