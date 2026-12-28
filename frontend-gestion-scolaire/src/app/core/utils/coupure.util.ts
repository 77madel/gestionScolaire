import { HttpErrorResponse } from '@angular/common/http';

/** Le serveur n'a pas pu être joint : l'envoi peut être recommencé tel quel. */
export function estCoupure(erreur: unknown): boolean {
  const cause = erreur instanceof Error ? erreur.cause : erreur;
  return cause instanceof HttpErrorResponse && [0, 502, 503, 504].includes(cause.status);
}
