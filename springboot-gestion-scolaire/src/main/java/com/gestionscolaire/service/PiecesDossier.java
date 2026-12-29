package com.gestionscolaire.service;

import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.Niveau;
import com.gestionscolaire.model.PieceJustificative;
import com.gestionscolaire.model.enums.CasPiece;
import com.gestionscolaire.model.enums.OrigineInscription;
import com.gestionscolaire.model.enums.StatutPiece;
import com.gestionscolaire.model.enums.TypeInscription;
import com.gestionscolaire.model.enums.TypePieceJustificative;
import com.gestionscolaire.regles.ReglesCycleResolver;
import com.gestionscolaire.repository.NiveauRepository;
import com.gestionscolaire.repository.PieceJustificativeRepository;
import com.gestionscolaire.security.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Pièces demandées à un élève et pas encore reçues. Une pièce d'une année passée compte toujours ; une pièce refusée, jamais. */
@Component
@RequiredArgsConstructor
class PiecesDossier {

    private final PieceJustificativeRepository pieceRepository;
    private final NiveauRepository niveauRepository;
    private final ReglageInscriptionService reglageService;
    private final ReglesCycleResolver regles;

    record Etat(List<TypePieceJustificative> manquantes, int aControler) {
    }

    /** État des pièces de chaque inscription. */
    Map<UUID, Etat> etats(Collection<Inscription> inscriptions) {
        if (inscriptions.isEmpty()) {
            return Map.of();
        }
        Map<TypePieceJustificative, CasPiece> demandees = reglageService.courant().piecesDemandees();
        List<Niveau> niveaux = niveauRepository.findByEtablissementId(TenantContext.get());
        Map<UUID, List<PieceJustificative>> parEleve = pieceRepository.findByInscriptionEleveIdIn(inscriptions.stream().map(i -> i.getEleve().getId()).collect(Collectors.toSet()))
                .stream().collect(Collectors.groupingBy(p -> p.getInscription().getEleve().getId()));
        Map<UUID, Etat> etats = new HashMap<>();
        for (Inscription i : inscriptions) {
            List<PieceJustificative> pieces = parEleve.getOrDefault(i.getEleve().getId(), List.of());
            Set<TypePieceJustificative> recues = EnumSet.noneOf(TypePieceJustificative.class);
            pieces.stream().filter(p -> p.getStatut() != StatutPiece.REFUSEE).forEach(p -> recues.add(p.getType()));
            if (recues.contains(TypePieceJustificative.JUGEMENT_SUPPLETIF)) {
                recues.add(TypePieceJustificative.EXTRAIT_NAISSANCE);
            }
            etats.put(i.getId(), new Etat(demandees.entrySet().stream().filter(d -> !recues.contains(d.getKey()) && concerne(d.getValue(), i, niveaux)).map(Map.Entry::getKey).toList(),
                    (int) pieces.stream().filter(p -> p.getStatut() == StatutPiece.RECUE && p.getInscription().getId().equals(i.getId())).count()));
        }
        return etats;
    }

    Etat etat(Inscription inscription) {
        return etats(List.of(inscription)).get(inscription.getId());
    }

    private boolean concerne(CasPiece cas, Inscription i, List<Niveau> niveaux) {
        return switch (cas) {
            case TOUS -> true;
            case NOUVEAUX -> i.getType() == TypeInscription.NOUVELLE;
            case TRANSFERES -> i.getOrigine() == OrigineInscription.TRANSFERT;
            case ENTREE_LYCEE -> i.getType() != TypeInscription.REDOUBLEMENT && entreeApresDef(i, niveaux);
        };
    }

    /** Première classe d'un cycle où l'on entre avec le DEF. */
    private boolean entreeApresDef(Inscription i, List<Niveau> niveaux) {
        UUID niveauId = i.getClasse().getNiveau().getId();
        return niveaux.stream().filter(n -> n.getId().equals(niveauId)).findFirst().filter(n -> regles.pour(n).entreeApresDef())
                .map(n -> niveaux.stream().noneMatch(a -> a.getCycle() == n.getCycle() && a.getOrdre() < n.getOrdre())).orElse(false);
    }

    /** « extrait de naissance, attestation du DEF » */
    static String libelle(Collection<TypePieceJustificative> types) {
        return types.stream().map(TypePieceJustificative::libelle).collect(Collectors.joining(", "));
    }
}
