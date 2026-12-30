package com.gestionscolaire.documents;

import java.util.List;

/** Ce qui est imprimé, figé au jour de la délivrance. colonnes et lignes vides : pas de tableau. */
public record ContenuDocument(String ecole, String adresse, List<String> enTete, String titre, List<String> paragraphes, List<String> colonnes, List<List<String>> lignes, String lieuEtDate,
                              String signataire, String fonction) {
}
