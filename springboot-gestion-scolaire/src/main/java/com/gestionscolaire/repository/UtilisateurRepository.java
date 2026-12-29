package com.gestionscolaire.repository;

import com.gestionscolaire.dto.ComptageRoleDto;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UtilisateurRepository extends JpaRepository<Utilisateur, UUID> {

    Optional<Utilisateur> findByLogin(String login);

    Optional<Utilisateur> findByEmail(String email);

    Optional<Utilisateur> findFirstByEmailIgnoreCaseAndRoleAndEtablissementIdAndStatutActifTrue(
            String email, com.gestionscolaire.model.enums.Role role, UUID etablissementId);

    boolean existsByLogin(String login);

    List<Utilisateur> findByStatutActifTrueAndFinAccesBefore(java.time.LocalDate jour);

    List<Utilisateur> findByRole(Role role);

    Page<Utilisateur> findByRole(Role role, Pageable pageable);

    List<Utilisateur> findByRoleAndStatutActifTrue(Role role);

    List<Utilisateur> findByEtablissementId(UUID etablissementId);

    List<Utilisateur> findByEtablissementIdAndRoleIn(UUID etablissementId, java.util.Collection<Role> roles);

    Page<Utilisateur> findByEtablissementId(UUID etablissementId, Pageable pageable);

    /** Exclut explicitement le role plateforme SUPER_ADMIN des listes "tous roles confondus" d'un etablissement. */
    List<Utilisateur> findByEtablissementIdAndRoleNot(UUID etablissementId, Role role);

    Page<Utilisateur> findByEtablissementIdAndRoleNot(UUID etablissementId, Role role, Pageable pageable);

    List<Utilisateur> findByRoleAndEtablissementId(Role role, UUID etablissementId);

    Page<Utilisateur> findByRoleAndEtablissementId(Role role, UUID etablissementId, Pageable pageable);

    /** Nombre de comptes d'un établissement, hors SUPER_ADMIN - cf. EtablissementController (écran plateforme). */
    long countByEtablissementIdAndRoleNot(UUID etablissementId, Role role);

    /** Répartition par rôle tous établissements confondus - cf. StatistiquePlateformeServiceImpl. */
    @Query("SELECT new com.gestionscolaire.dto.ComptageRoleDto(u.role, COUNT(u)) FROM Utilisateur u "
            + "WHERE u.role <> com.gestionscolaire.model.enums.Role.SUPER_ADMIN GROUP BY u.role")
    List<ComptageRoleDto> compterParRolePourPlateforme();

    /** Requête native délibérée - cf. EleveRepository.findSupprimes pour l'explication complète. */
    @Query(value = "SELECT * FROM utilisateur WHERE supprime = true AND etablissement_id = :etablissementId", nativeQuery = true)
    List<Utilisateur> findSupprimes(@Param("etablissementId") UUID etablissementId);

    @Modifying
    @Query(value = "UPDATE utilisateur SET supprime = false, date_suppression = null WHERE id = :id AND etablissement_id = :etablissementId", nativeQuery = true)
    int restaurer(@Param("id") UUID id, @Param("etablissementId") UUID etablissementId);
}
