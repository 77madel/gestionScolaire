import { providersDeTest } from '../../../testing/providers-de-test';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpClientTestingModule } from '@angular/common/http/testing';
import { ActivatedRoute } from '@angular/router';

import { ResetComponent } from './reset.component';

describe('ResetComponent', () => {
  let component: ResetComponent;
  let fixture: ComponentFixture<ResetComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ResetComponent, HttpClientTestingModule],
      providers: [
        ...providersDeTest,
        { provide: ActivatedRoute, useValue: { snapshot: { queryParams: {} } } },
      ],
    })
    .compileComponents();
  });

  beforeEach(() => {
    fixture = TestBed.createComponent(ResetComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});

/** Étape 7 : le lien d'activation ouvre la même page avec un texte d'activation. */
describe('@etape-7 ResetComponent - lien d\'activation', () => {
  it('affiche « Activer mon compte » quand le lien porte activation=1', async () => {
    await TestBed.configureTestingModule({
      imports: [ResetComponent],
      providers: [
        ...providersDeTest,
        { provide: ActivatedRoute, useValue: { snapshot: { queryParams: { token: 'jeton', activation: '1' } } } },
      ],
    }).compileComponents();
    const fixture = TestBed.createComponent(ResetComponent);
    fixture.detectChanges();
    const texte = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(fixture.componentInstance.activation).toBeTrue();
    expect(texte).toContain('Activer mon compte');
    expect(texte).toContain('Choisissez le mot de passe de votre compte');
  });
});
