export interface JournalAuditDto {
  id: string;
  utilisateurId: string | null;
  utilisateurNom: string | null;
  utilisateurPrenom: string | null;
  action: string;
  entiteConcernee: string;
  idEntite: string;
  ancienneValeur: string | null;
  nouvelleValeur: string | null;
  dateAction: string;
  etablissementId: string;
}

/** Filtres de GET /api/journal-audit/plateforme (vue SUPER_ADMIN, tous établissements). */
export interface JournalAuditFiltresPlateforme {
  etablissementId?: string;
  utilisateurId?: string;
  action?: string;
  entiteConcernee?: string;
  depuis?: string;
  jusqua?: string;
}
