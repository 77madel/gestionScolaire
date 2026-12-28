package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ReglageFinance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ReglageFinanceRepository extends JpaRepository<ReglageFinance, UUID> {
}
