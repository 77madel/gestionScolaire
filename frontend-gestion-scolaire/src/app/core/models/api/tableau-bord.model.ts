/** Effectif d'une classe - cf. StatistiqueController côté backend (STA-01). */
export interface EffectifClasseDto {
  classeId: string;
  classeNom: string;
  niveauLibelle: string;
  effectif: number;
  effectifMax: number | null;
}

/** Effectif agrégé d'un niveau (somme de ses classes). */
export interface EffectifNiveauDto {
  niveauId: string;
  niveauLibelle: string;
  effectif: number;
}

/** Tableau de bord de direction : indicateurs clés de l'année scolaire active - cf. STA-01. */
export interface TableauBordDto {
  effectifTotal: number;
  effectifsParClasse: EffectifClasseDto[];
  effectifsParNiveau: EffectifNiveauDto[];
  tauxAbsenteisme: number;
  tauxReussite: number;
  totalAbsencesNonJustifiees: number;
  totalDecisionsValidees: number;
}
