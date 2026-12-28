import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { Observable, Subject, of, throwError } from 'rxjs';
import { AuthService, Role } from '@core';
import { NoteSaisie, NotesEnregistreesDto, decrireNote, lireNote } from './evaluations.model';
import { EvaluationsService } from './evaluations.service';
import { NotesLocalesService } from './notes-locales.service';

const EPREUVE = 'epreuve-de-test';

function note(valeur: number, version = 0): NoteSaisie {
  return { inscriptionId: 'i1', etat: 'NOTE', valeur, version };
}

describe('Notes université', () => {
  it('lit une note à la virgule ou au point, et refuse les valeurs impossibles', () => {
    expect(lireNote(' 12,5 ', 20)).toEqual({ valeur: 12.5, erreur: '' });
    expect(lireNote('12.5', 20).valeur).toBe(12.5);
    expect(lireNote('0', 20)).toEqual({ valeur: 0, erreur: '' });
    expect(lireNote('20,5', 20).erreur).toBe('Entre 0 et 20.');
    expect(lireNote('-1', 20).erreur).toBe('Entre 0 et 20.');
    expect(lireNote('douze', 20).erreur).toBe('Tapez un nombre.');
    expect(lireNote('12,345', 20).erreur).toContain('Deux chiffres');
  });

  it('une case vide n’est jamais un zéro', () => {
    expect(lireNote('', 20)).toEqual({ valeur: null, erreur: '' });
    expect(decrireNote(null, null)).toBe('vide');
    expect(decrireNote('NOTE', 0)).toBe('0');
  });

  describe('gardées sur l’appareil', () => {
    let envoi: (notes: NoteSaisie[]) => Observable<NotesEnregistreesDto>;
    let envois: NoteSaisie[][];
    let locales: NotesLocalesService;

    beforeEach(() => {
      // Le renvoi régulier ne doit pas se déclencher pendant un test.
      spyOn(window, 'setInterval').and.returnValue(0 as unknown as ReturnType<typeof setInterval>);
      envois = [];
      TestBed.configureTestingModule({
        providers: [
          { provide: AuthService, useValue: { sessionValue: { userId: 'prof-de-test', role: Role.ENSEIGNANT } } },
          { provide: EvaluationsService, useValue: { saisir: (_: string, notes: NoteSaisie[]) => (envois.push(notes), envoi(notes)) } },
        ],
      });
      locales = TestBed.inject(NotesLocalesService);
    });

    afterEach(() => locales.oublier(EPREUVE, 'i1'));

    it('une page déjà ouverte se relit sans connexion, avec les notes acceptées depuis', () => {
      const coupee = () => throwError(() => new Error('', { cause: new HttpErrorResponse({ status: 504 }) }));
      const lire = (lecture: Observable<unknown>) => {
        let lu: unknown;
        locales.avecCopie(`feuille.${EPREUVE}`, lecture).subscribe({ next: (v) => (lu = v), error: (e: Error) => (lu = e.message) });
        return lu;
      };
      localStorage.removeItem(`doniso.pages.prof-de-test.feuille.${EPREUVE}`);
      expect(lire(coupee())).toContain('Pas de connexion');
      lire(of({ lignes: [note(8)] }));
      envoi = () => of({ lignes: [{ ...note(12, 1) }], refus: [] } as unknown as NotesEnregistreesDto);
      locales.garder(EPREUVE, 'Analyse', note(12));
      locales.envoyer();
      expect(lire(coupee())).toEqual({ lignes: [{ ...note(12, 1) }] });
      localStorage.removeItem(`doniso.pages.prof-de-test.feuille.${EPREUVE}`);
    });

    it('une coupure ne perd pas la note, qui part au retour de la connexion', () => {
      envoi = () => throwError(() => new Error('Connexion impossible', { cause: new HttpErrorResponse({ status: 0 }) }));
      locales.garder(EPREUVE, 'Analyse', note(12));
      locales.envoyer();
      expect(locales.coupure).toBeTrue();
      expect(locales.notes(EPREUVE).map((n) => [n.valeur, n.refus])).toEqual([[12, null]]);

      envoi = () => of({ lignes: [], refus: [] });
      locales.envoyer();
      expect(locales.coupure).toBeFalse();
      expect(locales.notes(EPREUVE)).toEqual([]);
    });

    it('un refus reste affiché avec sa raison et n’est pas renvoyé tout seul', () => {
      envoi = () => of({ lignes: [], refus: [{ inscriptionId: 'i1', message: 'Note modifiée entre-temps.' }] });
      locales.garder(EPREUVE, 'Analyse', note(12));
      locales.envoyer();
      locales.envoyer();
      expect(locales.notes(EPREUVE)[0].refus).toBe('Note modifiée entre-temps.');
      expect(envois.length).toBe(1);
    });

    it('une note retapée pendant l’envoi part à son tour', () => {
      const reponses = [new Subject<NotesEnregistreesDto>(), new Subject<NotesEnregistreesDto>()];
      envoi = () => reponses[envois.length - 1];
      locales.garder(EPREUVE, 'Analyse', note(12));
      locales.envoyer();
      locales.garder(EPREUVE, 'Analyse', note(15));
      locales.envoyer();
      reponses[0].next({ lignes: [{ inscriptionId: 'i1', version: 1 } as NotesEnregistreesDto['lignes'][number]], refus: [] });
      reponses[0].complete();
      expect(envois[1].map((n) => [n.valeur, n.version])).toEqual([[15, 1]]);
      reponses[1].next({ lignes: [], refus: [] });
      reponses[1].complete();
      expect(locales.notes(EPREUVE)).toEqual([]);
    });
  });
});
