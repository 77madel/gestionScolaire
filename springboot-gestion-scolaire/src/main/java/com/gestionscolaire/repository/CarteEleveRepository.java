package com.gestionscolaire.repository;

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

    Optional<CarteEleve> findByEleveIdAndAnneeScolaireIdAndStatut(UUID eleveId, UUID anneeScolaireId, StatutCarte statut);

    List<CarteEleve> findByAnneeScolaireIdAndStatut(UUID anneeScolaireId, StatutCarte statut);

    /** Sert à annuler automatiquement les cartes actives d'un élève lors de sa sortie - cf. SOR-03. */
    List<CarteEleve> findByEleveIdAndStatut(UUID eleveId, StatutCarte statut);
}
