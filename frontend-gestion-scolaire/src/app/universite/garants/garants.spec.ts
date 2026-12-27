import { TestBed } from '@angular/core/testing';
import { Subject, of } from 'rxjs';
import { providersDeTest } from '../../../testing/providers-de-test';
import { MonCompteDto } from '../finances/finances.model';
import { EspaceGarantComponent } from './espace-garant.component';
import { EtudiantSuiviDto, decrireAccord } from './garants.model';
import { GarantsService } from './garants.service';

const etudiant = (id: string, prenom: string, paiements: boolean, absences: boolean): EtudiantSuiviDto => ({
  id, prenom, nom: 'Diallo', matricule: id, formation: 'Licence', niveau: 1, annee: '2026-2027', visible: { resultats: false, paiements, absences },
});

describe('Garants', () => {
  it('décrit ce qui est accordé', () => {
    expect(decrireAccord({ resultats: true, paiements: false, absences: true })).toBe('Résultats, Absences');
    expect(decrireAccord({ resultats: false, paiements: false, absences: false })).toBe('Rien');
  });

  it('ne montre que les parties autorisées, et ignore une réponse arrivée trop tard', () => {
    const lent = new Subject<MonCompteDto[]>();
    const paiements = jasmine.createSpy().and.returnValue(lent);
    const resultats = jasmine.createSpy();
    TestBed.configureTestingModule({
      imports: [EspaceGarantComponent],
      providers: [...providersDeTest, { provide: GarantsService, useValue: { suivis: () => of([etudiant('a', 'Awa', true, false), etudiant('b', 'Issa', false, false)]), paiements, resultats } }],
    });
    const fixture = TestBed.createComponent(EspaceGarantComponent);
    fixture.detectChanges();
    const page: HTMLElement = fixture.nativeElement;
    expect(paiements).toHaveBeenCalledOnceWith('a');
    expect(page.textContent).toContain('Paiements');
    expect(page.textContent).not.toContain('Résultats');

    const composant = fixture.componentInstance;
    composant.suivre(composant.etudiants![1]);
    lent.next([]);
    fixture.detectChanges();
    expect(composant.comptes).toBeNull();
    expect(resultats).not.toHaveBeenCalled();
    expect(page.textContent).toContain('Issa ne vous a pas encore autorisé');
  });
});
