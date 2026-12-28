package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.AvisDemande;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface AvisDemandeRepository extends JpaRepository<AvisDemande, UUID> {

    List<AvisDemande> findByDemandeIdIn(Collection<UUID> demandeIds);
}
