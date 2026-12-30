package com.gestionscolaire.repository;

import com.gestionscolaire.model.ReglageMessageEcole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ReglageMessageEcoleRepository extends JpaRepository<ReglageMessageEcole, UUID> {

    /** Par l'identifiant du numéro chez WhatsApp. */
    Optional<ReglageMessageEcole> findByWhatsappNumeroId(String numeroId);
}
