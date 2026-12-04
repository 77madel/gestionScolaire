package com.gestionscolaire.dto;

import java.util.UUID;

/** Annuaire minimal (id + nom), accessible à tout ADMINISTRATEUR - cf. EtablissementController.annuaire. */
public record EtablissementAnnuaireDto(UUID id, String nom) {}
