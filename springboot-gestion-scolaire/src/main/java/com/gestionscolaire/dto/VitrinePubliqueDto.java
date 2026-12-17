package com.gestionscolaire.dto;

import java.util.List;
import java.util.UUID;

/**
 * Vue agrégée en lecture publique (sans authentification) du site vitrine d'un établissement -
 * cf. VitrinePubliqueController. N'expose que du contenu marketing, jamais de données métier.
 */
public record VitrinePubliqueDto(
        UUID etablissementId,
        String nom,
        String logo,
        String adresse,
        String telephone,
        String email,
        String slogan,
        String horaires,
        String facebook,
        String linkedin,
        String x,
        String instagram,
        String whatsapp,
        List<CampusDto> campus,
        List<ChiffreCleVitrineDto> chiffresCles,
        List<MembreEquipeVitrineDto> equipe,
        List<TemoignageVitrineDto> temoignages,
        List<PartenaireVitrineDto> partenaires,
        List<String> niveaux,
        List<String> filieres,
        String heroTitre,
        String heroAccroche,
        String aPropos,
        String couleurPrimaire,
        String couleurAccent,
        /** Chemins des photos (null = pas de photo) : servent de clé de cache, l'image elle-même
         * est lue via GET /api/public/vitrine/{id}/images/{emplacement}. */
        String imageHero,
        String imageAPropos1,
        String imageAPropos2,
        String imageCta,
        List<FormationVitrineDto> formations,
        List<AtoutVitrineDto> atouts,
        /** Diaporama du bandeau d'accueil, lu via GET /api/public/vitrine/photos-accueil/{id}. */
        List<PhotoAccueilVitrineDto> photosAccueil
) {}
