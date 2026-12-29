import { HttpErrorResponse } from '@angular/common/http';
import { Observable } from 'rxjs';
import { estCoupure } from '../core/utils/coupure.util';
import Swal from 'sweetalert2';

/** Enregistre sur l'ordinateur le fichier renvoyé par le serveur. */
export function telecharger(fichier: Observable<Blob>, nom: string, ensuite: () => void = () => undefined,
  texteErreur = 'Le document n’a pas pu être produit.'): void {
  fichier.subscribe({
    next: (blob) => {
      const url = URL.createObjectURL(blob);
      const lien = document.createElement('a');
      lien.href = url;
      lien.download = nom;
      lien.click();
      URL.revokeObjectURL(url);
      ensuite();
    },
    error: (e: Error) => Swal.fire({ icon: 'error', title: 'Téléchargement impossible', text: raison(e) || texteErreur }),
  });
}

/** Le refus du serveur dit pourquoi ; une panne laisse la phrase prévue pour ce document. */
function raison(erreur: Error): string {
  const statut = (erreur.cause as HttpErrorResponse | undefined)?.status ?? 500;
  return statut < 500 || estCoupure(erreur) ? erreur.message : '';
}
