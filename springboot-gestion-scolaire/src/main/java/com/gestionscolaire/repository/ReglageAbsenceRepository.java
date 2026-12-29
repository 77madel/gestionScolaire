package com.gestionscolaire.repository;

import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import org.springframework.data.jpa.repository.*;

import java.time.*;
import java.util.*;

public interface ReglageAbsenceRepository extends JpaRepository<ReglageAbsence, UUID> {
}
