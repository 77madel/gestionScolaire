export interface JournalAuditDto {
  id: string;
  utilisateurId: string | null;
  action: string;
  entiteConcernee: string;
  idEntite: string;
  ancienneValeur: string | null;
  nouvelleValeur: string | null;
  dateAction: string;
}
