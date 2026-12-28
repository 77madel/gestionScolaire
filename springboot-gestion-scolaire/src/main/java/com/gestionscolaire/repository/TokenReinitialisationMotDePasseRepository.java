package com.gestionscolaire.repository;

import com.gestionscolaire.model.TokenReinitialisationMotDePasse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface TokenReinitialisationMotDePasseRepository extends JpaRepository<TokenReinitialisationMotDePasse, UUID> {

    Optional<TokenReinitialisationMotDePasse> findByToken(String token);

    long countByUtilisateurIdAndDateCreationAfter(UUID utilisateurId, java.time.LocalDateTime depuis);
}
