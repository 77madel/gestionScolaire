package com.gestionscolaire.dto;

/**
 * Champs scalaires du site vitrine public (slogan, horaires, réseaux sociaux, textes d'accueil,
 * couleurs) - modifiables par ADMINISTRATEUR et SECRETARIAT, contrairement au reste de la
 * configuration de l'établissement (cf. EtablissementController.mettreAJourVitrine). Les photos
 * passent par VitrineController (POST /api/vitrine/images/{emplacement}).
 */
public record VitrineConfigDto(
        String slogan,
        String horaires,
        String facebook,
        String linkedin,
        String x,
        String instagram,
        String whatsapp,
        Boolean active,
        String heroTitre,
        String heroAccroche,
        String aPropos,
        String couleurPrimaire,
        String couleurAccent
) {}
