package com.gestionscolaire.dto;

import java.util.List;
import java.util.UUID;

/** Parent déjà enregistré, proposé pour un autre enfant de la famille. */
public record ParentConnuDto(UUID id, String nom, String prenom, String telephone, String email, String adresse, String numeroWhatsapp,
                             com.gestionscolaire.model.enums.CanalFamille canalPrefere, String langue, List<String> enfants) {}
