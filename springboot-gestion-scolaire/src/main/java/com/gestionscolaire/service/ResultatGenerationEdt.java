package com.gestionscolaire.service;

import com.gestionscolaire.model.CreneauEdt;

import java.util.List;

/** Résultat (niveau modèle) d'une génération automatique d'emploi du temps - cf. EDT-01. */
public record ResultatGenerationEdt(List<CreneauEdt> creneauxCrees, List<String> avertissements) {}
