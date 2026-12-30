package com.gestionscolaire.dto;

import java.time.LocalDate;
import java.util.UUID;

/** Ce que voit un membre du personnel qui scanne la carte d'un élève (CRT-04). */
public record ControleCarteDto(boolean valide, UUID eleveId, String nom, String prenom, boolean photo, String classe,
                               String anneeScolaire, LocalDate dateValidite) {
}
