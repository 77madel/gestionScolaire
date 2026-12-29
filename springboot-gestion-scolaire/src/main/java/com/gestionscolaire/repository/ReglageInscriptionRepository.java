package com.gestionscolaire.repository;

import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.*;

public interface ReglageInscriptionRepository extends JpaRepository<ReglageInscription, UUID> {
}
