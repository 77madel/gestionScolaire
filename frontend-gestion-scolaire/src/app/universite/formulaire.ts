import { Directive, ElementRef, Input, OnChanges, OnDestroy, OnInit, inject } from '@angular/core';
import { FormsModule, NgForm, NgModel, ValidationErrors } from '@angular/forms';
import { Subscription } from 'rxjs';

type Saisie = HTMLInputElement | HTMLSelectElement | HTMLTextAreaElement;

const date = (iso: string) => iso.slice(0, 10).split('-').reverse().join('/');

/** Ce qui empêche d'accepter le champ, en une phrase ; vide s'il est bon. */
export function erreurDuChamp(champ: Saisie, erreurs: ValidationErrors | null, valeur: unknown, modifie: boolean): string {
  if (champ.disabled) return '';
  const obligatoire = champ instanceof HTMLSelectElement ? 'Choisissez dans la liste.' : champ.type === 'checkbox' ? 'Cochez cette case.' : 'Ce champ est obligatoire.';
  if (champ.validity.badInput) return champ.type === 'number' ? 'Écrivez un nombre.' : 'Cette date ou cette heure est incomplète.';
  if (erreurs?.['required'] || (champ.required && typeof valeur === 'string' && !valeur.trim())) return obligatoire;
  if (erreurs?.['minlength']) return `Écrivez au moins ${erreurs['minlength'].requiredLength} caractères.`;
  if (erreurs?.['maxlength']) return `Écrivez ${erreurs['maxlength'].requiredLength} caractères au plus.`;
  if (erreurs?.['min']) return `Le minimum est ${Number(erreurs['min'].min).toLocaleString('fr-FR')}.`;
  if (erreurs?.['max']) return `Le maximum est ${Number(erreurs['max'].max).toLocaleString('fr-FR')}.`;
  if (erreurs?.['email']) return "Cette adresse e-mail n'est pas valable.";
  const modele = 'placeholder' in champ ? champ.placeholder.replace(/^Ex\. /, '') : '';
  if (erreurs?.['pattern']) return typeof valeur === 'string' && !valeur.trim() ? obligatoire : champ.title || (modele ? `Suivez ce modèle : ${modele}` : "Ce format n'est pas valable.");
  if (erreurs) return "Cette valeur n'est pas valable.";
  // Angular ne contrôle ni les bornes des dates ni les nombres entiers. Une ancienne valeur que personne n'a touchée reste acceptée.
  if (!modifie || !(champ instanceof HTMLInputElement)) return '';
  const lisible = champ.type === 'date' ? date : (texte: string) => texte;
  if (champ.type !== 'number' && champ.validity.rangeUnderflow) return `Pas avant ${champ.type === 'date' ? 'le ' : ''}${lisible(champ.min)}.`;
  if (champ.type !== 'number' && champ.validity.rangeOverflow) return `Pas après ${champ.type === 'date' ? 'le ' : ''}${lisible(champ.max)}.`;
  if (champ.type === 'number' && champ.getAttribute('step') === '1' && valeur !== null && valeur !== '' && !Number.isInteger(Number(valeur))) return 'Écrivez un nombre entier.';
  return '';
}

/**
 * Un envoi incomplet ne part pas : chaque champ dit ce qui ne va pas, et le premier est sélectionné.
 * manque : ce qui manque en dehors des champs (un fichier, un jour coché...), écrit au bas du formulaire.
 */
@Directive({ selector: 'form', exportAs: 'formulaire' })
export class FormulaireDirective implements OnInit, OnChanges, OnDestroy {
  @Input() manque: string | false | null | undefined = '';

  private readonly formulaire = inject<ElementRef<HTMLFormElement>>(ElementRef).nativeElement;
  private readonly ngForm = inject(NgForm, { self: true, optional: true });
  private readonly champs = new Set<ChampDirective>();
  private message: HTMLElement | null = null;
  private refuse = false;

  // En capture : avant ngSubmit, qui n'est donc jamais appelé pour un formulaire incomplet.
  private readonly surEnvoi = (e: Event) => {
    if (this.verifier()) return;
    e.preventDefault();
    e.stopImmediatePropagation();
  };

  ngOnInit(): void {
    this.formulaire.addEventListener('submit', this.surEnvoi, { capture: true });
  }

  ngOnChanges(): void {
    if (this.refuse) this.ecrire(this.manque || '');
  }

  ngOnDestroy(): void {
    this.formulaire.removeEventListener('submit', this.surEnvoi, { capture: true });
  }

  inscrire(champ: ChampDirective): () => void {
    this.champs.add(champ);
    return () => this.champs.delete(champ);
  }

  /** Vrai si tout est bon ; sinon, montre ce qui manque. */
  verifier(): boolean {
    const faux = [...this.champs].filter((c) => c.montrer()).sort((a, b) => (a.place(b) ? -1 : 1));
    const manque = this.manque || (!faux.length && this.ngForm?.invalid ? 'Un champ est incomplet ou faux.' : '');
    this.refuse = faux.length > 0 || !!manque;
    this.ecrire(manque);
    if (faux.length) faux[0].viser();
    else if (manque) this.message?.scrollIntoView({ block: 'nearest' });
    else this.champs.forEach((c) => c.oublier());
    return !this.refuse;
  }

  private ecrire(texte: string): void {
    if (!texte) {
      this.message?.remove();
      this.message = null;
      return;
    }
    if (!this.message) {
      this.message = document.createElement('div');
      this.message.className = 'invalid-feedback d-block w-100';
      this.message.setAttribute('role', 'alert');
      this.formulaire.append(this.message);
    }
    this.message.textContent = texte;
  }
}

let numero = 0;

/** Écrit l'erreur sous le champ : après l'avoir modifié puis quitté, ou quand l'envoi est refusé. */
@Directive({
  selector: 'input[ngModel]:not([type=radio]):not([type=file]), select[ngModel], textarea[ngModel]',
  host: { '(input)': 'modifier()', '(change)': 'modifier()', '(blur)': 'quitter()' },
})
export class ChampDirective implements OnInit, OnDestroy {
  private readonly champ = inject<ElementRef<Saisie>>(ElementRef).nativeElement;
  private readonly modele = inject(NgModel, { self: true });
  private readonly formulaire = inject(FormulaireDirective, { optional: true });
  private desinscrire: (() => void) | undefined;
  private suivi: Subscription | undefined;
  private attente: ReturnType<typeof setTimeout> | undefined;
  private message: HTMLElement | null = null;
  private nom = '';
  private modifie = false;
  private visible = false;

  ngOnInit(): void {
    this.desinscrire = this.formulaire?.inscrire(this);
    this.suivi = this.modele.control.events.subscribe(() => this.visible && this.ecrire());
  }

  ngOnDestroy(): void {
    clearTimeout(this.attente);
    this.desinscrire?.();
    this.suivi?.unsubscribe();
    this.message?.remove();
  }

  modifier(): void {
    this.modifie = true;
    if (this.visible) this.ecrire();
  }

  /** Un court délai : le message déplace la page, et un clic en cours sur un bouton serait perdu. */
  quitter(): void {
    if (this.modifie && !this.visible) this.attente = setTimeout(() => this.montrer(), 250);
  }

  /** Vrai si le champ est faux. */
  montrer(): boolean {
    this.visible = true;
    return this.ecrire();
  }

  /** Après un envoi accepté, le formulaire peut servir de nouveau : un champ vidé n'est pas une erreur. */
  oublier(): void {
    clearTimeout(this.attente);
    this.modifie = this.visible = false;
  }

  viser(): void {
    this.champ.scrollIntoView({ block: 'center' });
    this.champ.focus({ preventScroll: true });
  }

  place(autre: ChampDirective): boolean {
    return !!(this.champ.compareDocumentPosition(autre.champ) & Node.DOCUMENT_POSITION_FOLLOWING);
  }

  private ecrire(): boolean {
    const erreur = erreurDuChamp(this.champ, this.modele.control.errors, this.modele.control.value, this.modifie);
    if (erreur && !this.message) {
      this.message = document.createElement('div');
      this.message.className = 'invalid-feedback d-block';
      const place = this.emplacement();
      // Plusieurs champs sur la ligne : chaque message nomme le sien, dans l'ordre des champs.
      const partage = place.contains(this.champ) && place.querySelectorAll('input:not([type=checkbox]):not([type=radio]), select, textarea').length > 1;
      this.nom = partage ? (this.champ.getAttribute('aria-label') ?? this.champ.labels?.[0]?.textContent ?? '').replace(/\*/g, '').trim() : '';
      let suivant: Element = place;
      while (partage && suivant.nextElementSibling?.classList.contains('invalid-feedback')) suivant = suivant.nextElementSibling;
      // Formulaire sur une seule ligne : le message prend la ligne du dessous.
      if (place.parentElement?.tagName === 'FORM') {
        this.message.classList.add('w-100');
        this.message.style.order = '1';
      }
      this.message.id = `erreur-champ-${++numero}`;
      suivant.after(this.message);
      this.champ.classList.add('is-invalid');
      this.champ.setAttribute('aria-invalid', 'true');
      this.champ.setAttribute('aria-describedby', this.message.id);
    } else if (!erreur && this.message) {
      this.message.remove();
      this.message = null;
      this.champ.classList.remove('is-invalid');
      this.champ.removeAttribute('aria-invalid');
      this.champ.removeAttribute('aria-describedby');
    }
    if (this.message) this.message.textContent = this.nom ? `${this.nom} : ${erreur[0].toLowerCase()}${erreur.slice(1)}` : erreur;
    return !!erreur;
  }

  /** Dans une ligne de plusieurs éléments, le message va dessous, pas entre deux champs. */
  private emplacement(): Element {
    const enveloppe = this.champ.closest('label, .input-group') ?? this.champ;
    const parent = enveloppe.parentElement;
    const enLigne = parent && parent.tagName !== 'FORM' && getComputedStyle(parent).display.includes('flex') && getComputedStyle(parent).flexDirection.startsWith('row');
    return enLigne ? parent : enveloppe;
  }
}

/** À importer à la place de FormsModule dans les écrans de l'université. */
export const FORMULAIRE = [FormsModule, FormulaireDirective, ChampDirective];
