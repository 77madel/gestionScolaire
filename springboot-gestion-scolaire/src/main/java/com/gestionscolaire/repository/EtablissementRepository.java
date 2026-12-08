package com.gestionscolaire.repository;

import com.gestionscolaire.model.Etablissement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.UUID;

@Repository
public interface EtablissementRepository extends JpaRepository<Etablissement, UUID> {

    List<Etablissement> findByStatutActifTrue();

    long countByStatutActifTrue();
}
