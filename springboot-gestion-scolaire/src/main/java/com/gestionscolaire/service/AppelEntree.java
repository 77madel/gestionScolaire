package com.gestionscolaire.service;

import com.gestionscolaire.model.enums.TypeAbsence;

import java.util.UUID;

/** Une ligne d'appel (niveau modèle) - cf. ABS-01. */
public record AppelEntree(UUID eleveId, TypeAbsence type, String motif) {}
