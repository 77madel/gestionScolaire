package com.gestionscolaire.pdf;

/**
 * Positionnement (en points PDF, origine en bas à gauche de la page) de chaque
 * donnée du bulletin sur la maquette PDF chargée par l'établissement. Un champ
 * laissé à null n'est simplement pas écrit sur la page. Sérialisé/désérialisé
 * en JSON et stocké dans Etablissement.bulletinMaquettePositions.
 */
public record MaquetteBulletinConfig(
        PositionChamp eleveNomPrenom,
        PositionChamp eleveMatricule,
        PositionChamp classe,
        PositionChamp periode,
        PositionTableau tableMatieres,
        PositionChamp moyenneGenerale,
        PositionChamp rang,
        PositionChamp tauxAssiduite,
        PositionChamp noteConduite,
        PositionChamp decisionConseil,
        PositionChamp appreciationGenerale
) {
    public record PositionChamp(float x, float y, float taille) {}

    /** Tableau des matières : une ligne par matière, colonnes alignées sur les X donnés. */
    public record PositionTableau(float x, float yDepart, float hauteurLigne,
                                   float colMoyenneX, float colCoefficientX, float colAppreciationX) {}
}
