package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.TypeAbsence;
import com.gestionscolaire.model.enums.StatutJustification;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Ligne d'absence/retard affichée dans le journal d'absences et le fil du dashboard de l'espace élève/parent. */
public record AbsenceEleveDto(
        UUID id,
        LocalDate date,
        UUID matiereId,
        String matiereLibelle,
        String creneauLibelle,
        String enseignantNomComplet,
        TypeAbsence type,
        StatutJustification statutJustification,
        String motif,
        /** Date/heure de saisie de l'absence par l'enseignant/le secrétariat - cf. fil du dashboard. */
        LocalDateTime dateSaisie,
        /** Raccourci booléen de statutJustification (true si JUSTIFIE) - cf. fil du dashboard. */
        boolean justifiee
) {}
