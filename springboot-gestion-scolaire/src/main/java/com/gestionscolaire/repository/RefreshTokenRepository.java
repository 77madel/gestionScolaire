package com.gestionscolaire.repository;

import com.gestionscolaire.model.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    Optional<RefreshToken> findByToken(String token);

    void deleteByUtilisateurId(UUID utilisateurId);

    /** Déconnecte tous les autres appareils d'un compte (cf. RefreshTokenService.revoquerTous). */
    @Modifying
    @Query("update RefreshToken r set r.revoque = true where r.utilisateur.id = :utilisateurId and r.revoque = false")
    int revoquerTousPourUtilisateur(@Param("utilisateurId") UUID utilisateurId);
}
