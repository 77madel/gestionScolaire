package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.AbsenceJustifiee;
import com.gestionscolaire.universite.model.NoteRetenue;
import com.gestionscolaire.universite.model.RattrapageRemplace;
import com.gestionscolaire.universite.model.ReglageEvaluation;
import com.gestionscolaire.universite.model.ReglesEvaluation;
import com.gestionscolaire.universite.repository.ReglageEvaluationRepository;
import com.gestionscolaire.universite.web.EvaluationDtos.ReglesEvaluationDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

/** Règles d'évaluation de l'université, et contrôle des règles saisies, pour elle comme pour une maquette. */
@Component
@RequiredArgsConstructor
class ReglesNotes {

    private final ReglageEvaluationRepository reglageRepository;

    /** Tant que la direction n'a rien réglé, les règles proposées par le cahier des charges. */
    ReglageEvaluation reglage() {
        UUID etablissementId = TenantContext.get();
        return reglageRepository.findById(etablissementId).orElseGet(() -> ReglageEvaluation.builder().etablissementId(etablissementId).build());
    }

    static ReglesEvaluation verifiees(ReglesEvaluationDto dto) {
        if (dto.poidsControleContinu() + dto.poidsExamen() != 100) {
            throw new RegleGestionException("La somme des poids du contrôle continu et de l'examen doit valoir 100 %.");
        }
        if (dto.noteEliminatoire() != null && dto.noteEliminatoire().compareTo(dto.seuilValidation()) > 0) {
            throw new RegleGestionException("La note éliminatoire ne peut pas dépasser le seuil de validation.");
        }
        BigDecimal minimum = dto.compensationEntreUe() ? dto.moyenneUeMinimum() : null;
        if (minimum != null && minimum.compareTo(dto.seuilValidation()) >= 0) {
            throw new RegleGestionException("La moyenne minimale d'une UE compensée doit être plus petite que le seuil de validation.");
        }
        return ReglesEvaluation.builder().creditsParSemestre(dto.creditsParSemestre())
                .poidsControleContinu(dto.poidsControleContinu()).poidsExamen(dto.poidsExamen())
                .seuilValidation(dto.seuilValidation()).noteEliminatoire(dto.noteEliminatoire())
                .compensationDansUe(dto.compensationDansUe()).compensationEntreUe(dto.compensationEntreUe()).moyenneUeMinimum(minimum)
                .absenceJustifiee(dto.absenceJustifiee()).ecConserves(dto.ecConserves())
                .rattrapageRemplace(dto.rattrapageRemplace()).noteRetenue(dto.noteRetenue()).arrondi(dto.arrondi()).creditsDetteMax(dto.creditsDetteMax())
                .prerequisBloquants(dto.prerequisBloquants()).build();
    }

    static ReglesEvaluationDto toDto(ReglesEvaluation r) {
        return new ReglesEvaluationDto(r.getCreditsParSemestre(), r.getPoidsControleContinu(), r.getPoidsExamen(), r.getSeuilValidation(),
                r.getNoteEliminatoire(), r.isCompensationDansUe(), r.isCompensationEntreUe(), r.getMoyenneUeMinimum(), r.getAbsenceJustifiee(),
                r.isEcConserves(), r.getRattrapageRemplace(), r.getNoteRetenue(), r.getArrondi(),
                r.getCreditsDetteMax(), r.isPrerequisBloquants());
    }

    static String decrire(ReglesEvaluation r) {
        return "CC " + r.getPoidsControleContinu() + " %, examen " + r.getPoidsExamen() + " %, seuil " + r.getSeuilValidation()
                + ", note éliminatoire " + (r.getNoteEliminatoire() == null ? "aucune" : r.getNoteEliminatoire())
                + ", compensation dans l'UE " + ouiNon(r.isCompensationDansUe()) + ", entre UE " + ouiNon(r.isCompensationEntreUe())
                + (r.getMoyenneUeMinimum() == null ? "" : " à partir de " + r.getMoyenneUeMinimum())
                + ", contrôle manqué avec justificatif " + (r.getAbsenceJustifiee() == AbsenceJustifiee.NEUTRALISEE ? "non compté" : "à remplacer")
                + ", rattrapage : " + (r.isEcConserves() ? "EC réussis gardés" : "tous les EC de l'UE") + ", remplace "
                + (r.getRattrapageRemplace() == RattrapageRemplace.EXAMEN ? "l'examen" : "la moyenne de l'EC") + ", "
                + (r.getNoteRetenue() == NoteRetenue.MEILLEURE ? "meilleure" : "dernière") + " note, arrondi "
                + r.getArrondi().name().toLowerCase() + ", " + r.getCreditsParSemestre() + " crédits par semestre, dette de " + r.getCreditsDetteMax() + " crédits au plus"
                + ", prérequis manquant " + (r.isPrerequisBloquants() ? "bloquant" : "signalé");
    }

    private static String ouiNon(boolean valeur) {
        return valeur ? "oui" : "non";
    }
}
