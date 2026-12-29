import { Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { FORMULAIRE } from './formulaire';

@Component({
  imports: [FORMULAIRE],
  template: `
    <form (ngSubmit)="envois = envois + 1" [manque]="!fichier && 'Joignez le document.'">
      <div><input id="motif" name="motif" [(ngModel)]="motif" required></div>
      <div><input id="places" name="places" type="number" step="1" min="1" [(ngModel)]="places" required></div>
      <div><input id="jour" name="jour" type="date" min="2026-10-01" max="2027-07-31" [(ngModel)]="jour"></div>
      <button type="submit">Enregistrer</button>
    </form>`,
})
class EssaiComponent {
  envois = 0;
  motif = '';
  places: number | null = null;
  jour = '2020-01-01';
  fichier = false;
}

describe('Erreurs sous les champs', () => {
  let ecran: ComponentFixture<EssaiComponent>;
  const page = () => ecran.nativeElement as HTMLElement;
  const messages = () => Array.from(page().querySelectorAll('.invalid-feedback')).map((e) => e.textContent);
  const stable = async () => { ecran.detectChanges(); await ecran.whenStable(); ecran.detectChanges(); };
  const envoyer = async () => { page().querySelector('button')!.click(); await stable(); };
  const ecrire = async (id: string, valeur: string) => {
    const champ = page().querySelector<HTMLInputElement>('#' + id)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event('input', { bubbles: true }));
    await stable();
  };

  beforeEach(async () => {
    ecran = TestBed.createComponent(EssaiComponent);
    document.body.append(ecran.nativeElement);
    await stable();
  });

  it("explique chaque oubli, sans rien envoyer, et va au premier champ", async () => {
    expect(messages()).toEqual([]);
    await envoyer();
    expect(messages()).toEqual(['Ce champ est obligatoire.', 'Ce champ est obligatoire.', 'Joignez le document.']);
    expect(ecran.componentInstance.envois).toBe(0);
    expect(document.activeElement?.id).toBe('motif');
    expect(page().querySelector('#motif')!.getAttribute('aria-invalid')).toBe('true');
  });

  it('refuse des espaces, un nombre trop petit ou à virgule, une date hors de la période', async () => {
    await envoyer();
    await ecrire('motif', '   ');
    await ecrire('places', '0');
    await ecrire('jour', '2028-01-01');
    await envoyer();
    expect(messages().slice(0, 3)).toEqual(['Ce champ est obligatoire.', 'Le minimum est 1.', 'Pas après le 31/07/2027.']);
    await ecrire('places', '2.5');
    expect(messages()[1]).toBe('Écrivez un nombre entier.');
  });

  it("efface les messages dès que c'est corrigé, garde une ancienne date non touchée, puis envoie", async () => {
    await envoyer();
    ecran.componentInstance.fichier = true;
    ecran.changeDetectorRef.markForCheck();
    await ecrire('motif', 'Maladie');
    await ecrire('places', '3');
    expect(messages()).toEqual([]);
    await envoyer();
    expect(ecran.componentInstance.envois).toBe(1);
  });
});
