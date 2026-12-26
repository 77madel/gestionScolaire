import { HttpErrorResponse } from '@angular/common/http';
import { Observable } from 'rxjs';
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
    error: async (e: Error) => Swal.fire({ icon: 'error', title: 'Téléchargement impossible', text: (await raison(e)) || texteErreur }),
  });
}

/** Un refus arrive dans un fichier, comme le document demandé : on y lit le message du serveur. */
async function raison(erreur: Error): Promise<string> {
  const reponse = erreur.cause as HttpErrorResponse | undefined;
  if (reponse?.status !== 409 || !(reponse.error instanceof Blob)) return '';
  try {
    return JSON.parse(await reponse.error.text()).message ?? '';
  } catch {
    return '';
  }
}
