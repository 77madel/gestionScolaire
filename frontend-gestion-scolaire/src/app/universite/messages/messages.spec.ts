import { HttpTestingController } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { providersDeTest } from '../../../testing/providers-de-test';
import { DroitsService } from '../droits/droits.service';
import { AnneeDto } from '../scolarite.model';
import { ScolariteService } from '../scolarite.service';
import { UniversiteService } from '../universite.service';
import { AnnoncesComponent } from './annonces.component';
import { ApercuAnnonceDto, MessageDto, renvoyable } from './messages.model';
import { MessagesService } from './messages.service';

const APERCU: ApercuAnnonceDto = { cible: 'Licence', etudiants: 12, enseignants: 0, emails: 0, sms: 12, nonJoints: 2, smsRestants: 40, message: null };

describe('Messages', () => {
  it('ne renvoie que ce qui n’a pas été remis', () => {
    const avec = (statut: MessageDto['statut']) => renvoyable({ statut } as MessageDto);
    expect((['ECHEC', 'PLAFOND', 'SANS_ADRESSE'] as const).every(avec)).toBeTrue();
    expect((['EN_ATTENTE', 'ENVOYE', 'ANNULE'] as const).some(avec)).toBeFalse();
  });

  it('n’envoie que les filtres remplis', () => {
    TestBed.configureTestingModule({ providers: providersDeTest });
    TestBed.inject(MessagesService).messages({ statut: 'ECHEC', canal: '', type: '', annonce: '', recherche: '' }, 2).subscribe();
    const requete = TestBed.inject(HttpTestingController).expectOne((r) => r.url.endsWith('/universite/messages'));
    expect(requete.request.params.keys().sort()).toEqual(['page', 'statut']);
  });

  it('une annonce se vérifie avant de se publier, et de nouveau si elle change', () => {
    TestBed.configureTestingModule({
      imports: [AnnoncesComponent],
      providers: [
        ...providersDeTest,
        { provide: MessagesService, useValue: { annonces: () => of([]), apercuAnnonce: () => of(APERCU) } },
        { provide: UniversiteService, useValue: { unites: () => of([]), formations: () => of([{ id: 'f1', intitule: 'Licence', nombreSemestres: 6 }]) } },
        { provide: ScolariteService, useValue: { annees: () => of([]), groupes: () => of([]) } },
        { provide: DroitsService, useValue: { perimetre: signal(['Droit']), peut: () => false } },
      ],
    });
    const fixture = TestBed.createComponent(AnnoncesComponent);
    fixture.detectChanges();
    const composant = fixture.componentInstance;
    composant.charger({ id: 'a1', etat: 'OUVERTE' } as AnneeDto);
    composant.nouvelle();
    expect(composant.complete).toBeFalse();
    composant.choisirFormation('f1');
    expect(composant.niveaux).toEqual([1, 2, 3]);
    expect(composant.complete).toBeTrue();
    composant.verifier();
    fixture.detectChanges();
    const page: HTMLElement = fixture.nativeElement;
    expect(page.textContent).toContain("Publier l'annonce");
    expect(page.textContent).toContain('2 personne(s) ne recevront rien');
    expect(page.textContent).not.toContain("Toute l'université");
    page.querySelector('textarea')!.dispatchEvent(new Event('input', { bubbles: true }));
    fixture.detectChanges();
    expect(page.textContent).not.toContain("Publier l'annonce");
  });
});
