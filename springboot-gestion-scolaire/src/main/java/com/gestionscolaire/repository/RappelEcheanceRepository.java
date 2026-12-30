package com.gestionscolaire.repository;

import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.*;

public interface RappelEcheanceRepository extends JpaRepository<RappelEcheance, UUID> {

    boolean existsByInscriptionIdAndDateEcheanceAndEtape(UUID inscriptionId, LocalDate dateEcheance, EtapeRappel etape);
}
