package com.gestionscolaire.repository;

import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import com.gestionscolaire.model.CarteEleve;
import com.gestionscolaire.model.enums.StatutCarte;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CarteEleveRepository extends JpaRepository<CarteEleve, UUID> {

    /**
     * Charge élève/année scolaire en même temps que la carte : évite les
     * LazyInitializationException quand le contrôleur accède à ces associations après la fin
     * de la transaction readOnly du service (open-in-view=false) - ex. téléchargement du PDF.
     */
    @Override
    @EntityGraph(attributePaths = {"eleve", "anneeScolaire"})
    Optional<CarteEleve> findById(UUID id);

    List<CarteEleve> findByEleveIdOrderByNumeroVersionDesc(UUID eleveId);

    @EntityGraph(attributePaths = {"eleve", "anneeScolaire"})
    Optional<CarteEleve> findByQrCodeValeurAndEtablissementId(String code, UUID etablissementId);

    /** Contrôle sans compte : rien d'autre que « valide » ou « non valide » ne sort de la base. */
    @Query("SELECT COUNT(c) > 0 FROM CarteEleve c WHERE c.qrCodeValeur = :code AND c.dateValidite >= CURRENT_DATE "
            + "AND c.statut = com.gestionscolaire.model.enums.StatutCarte.ACTIVE "
            + "AND c.eleve.statutScolarite <> com.gestionscolaire.model.enums.StatutScolarite.SORTI")
    boolean estValide(@Param("code") String code);

    Optional<CarteEleve> findByEleveIdAndAnneeScolaireIdAndStatut(UUID eleveId, UUID anneeScolaireId, StatutCarte statut);

    List<CarteEleve> findByAnneeScolaireIdAndStatut(UUID anneeScolaireId, StatutCarte statut);

    /** Sert à annuler automatiquement les cartes actives d'un élève lors de sa sortie - cf. SOR-03. */
    List<CarteEleve> findByEleveIdAndStatut(UUID eleveId, StatutCarte statut);
}
