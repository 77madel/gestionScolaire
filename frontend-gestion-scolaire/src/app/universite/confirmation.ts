import { Observable, filter, from, map } from 'rxjs';
import Swal from 'sweetalert2';

/** Demande une confirmation ; n'émet que si l'utilisateur accepte. */
export function confirmer(title: string, confirmButtonText: string, text = ''): Observable<void> {
  return from(
    Swal.fire({ icon: 'question', title, text, showCancelButton: true, confirmButtonText, cancelButtonText: 'Annuler' })
  ).pipe(
    filter((reponse) => reponse.isConfirmed),
    map(() => undefined)
  );
}

/** Demande un texte obligatoire ; n'émet que s'il est saisi. */
export function demanderTexte(title: string, confirmButtonText: string, longueurMax: number, inputPlaceholder = ''): Observable<string> {
  return from(
    Swal.fire({
      title,
      input: 'text',
      inputPlaceholder,
      inputAttributes: { maxlength: String(longueurMax) },
      showCancelButton: true,
      confirmButtonText,
      cancelButtonText: 'Annuler',
      inputValidator: (valeur) => (valeur.trim() ? null : 'Ce champ est obligatoire.'),
    })
  ).pipe(
    filter((reponse) => reponse.isConfirmed),
    map((reponse) => (reponse.value as string).trim())
  );
}

/** Exécute une action sur le serveur ; un refus s'affiche sans perdre l'écran en cours. */
export function executer<T>(action: Observable<T>, ensuite: (resultat: T) => void, refuse: () => void = () => undefined): void {
  action.subscribe({
    next: ensuite,
    error: (e: Error) => {
      refuse();
      Swal.fire({ icon: 'warning', title: 'Action impossible', text: e.message });
    },
  });
}
