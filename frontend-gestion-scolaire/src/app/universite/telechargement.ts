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
    error: () => Swal.fire({ icon: 'error', title: 'Téléchargement impossible', text: texteErreur }),
  });
}
