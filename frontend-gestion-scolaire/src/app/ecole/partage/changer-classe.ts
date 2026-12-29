import { EMPTY, Observable, catchError, filter, from, map, switchMap, throwError } from 'rxjs';
import Swal from 'sweetalert2';
import { ChangementClasseDto, ClasseDto, VieClassesService, confirmer, demanderTexte } from '@core';

/** Demande la classe et le motif, puis change l'élève de classe. La direction peut accepter une classe pleine. */
export function changerDeClasse(service: VieClassesService, inscription: { id: string; classeId: string }, eleve: string, classes: ClasseDto[], direction: boolean): Observable<ChangementClasseDto[]> {
  const autres = classes.filter((c) => c.id !== inscription.classeId);
  if (!autres.length) {
    Swal.fire({ icon: 'info', title: "Il n'y a pas d'autre classe cette année" });
    return EMPTY;
  }
  const niveau = classes.find((c) => c.id === inscription.classeId)?.niveauId;
  // Les classes du même niveau d'abord : c'est presque toujours l'une d'elles.
  autres.sort((a, b) => Number(b.niveauId === niveau) - Number(a.niveauId === niveau) || a.nom.localeCompare(b.nom, 'fr', { numeric: true }));
  return from(Swal.fire<string>({
    title: `${eleve} passe dans quelle classe ?`, input: 'select', inputOptions: new Map(autres.map((c) => [c.id, c.nom])), inputPlaceholder: 'Choisir une classe',
    showCancelButton: true, confirmButtonText: 'Continuer', cancelButtonText: 'Annuler', inputValidator: (v) => (v ? null : 'Choisissez une classe.'),
  })).pipe(
    filter((r) => r.isConfirmed),
    map((r) => r.value as string),
    switchMap((classeId) => demanderTexte('Pourquoi ce changement ?', 'Changer de classe', 255, 'Motif').pipe(
      switchMap((motif) => {
        const envoyer = (depasser: boolean): Observable<ChangementClasseDto[]> => service.changerDeClasse(inscription.id, { classeId, motif, depasser });
        return envoyer(false).pipe(catchError((e: Error) => (direction && /pour \d+ places/.test(e.message) ? confirmer('Cette classe est pleine', 'Dépasser quand même', e.message).pipe(switchMap(() => envoyer(true))) : throwError(() => e))));
      })
    ))
  );
}
