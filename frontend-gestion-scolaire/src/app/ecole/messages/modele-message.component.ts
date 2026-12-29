import { Component, EventEmitter, Input, Output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { FORMULAIRE, LANGUES_FAMILLE, MessagesEcoleService, ModeleMessageDto, confirmer, executer } from '@core';
import Swal from 'sweetalert2';

/** Un type de message : les mots de l'école, son modèle WhatsApp et ses voix. */
@Component({
  selector: 'app-modele-message',
  imports: [FormsModule, FORMULAIRE],
  template: `
    <div class="py-3 border-bottom">
      <div class="d-flex flex-wrap justify-content-between align-items-start gap-2">
        <div class="flex-grow-1" style="flex-basis: 260px"><strong>{{ m.libelle }}</strong>
          <span class="d-block">{{ m.modifiable ? m.exemple : "Le texte s'écrit au moment de l'envoi." }}</span>
          <small class="text-muted">@if (m.modifiable) {{{ m.sms }} SMS}@if (m.vocaux.length) {{{ m.modifiable ? ', ' : '' }}voix : {{ m.vocaux.join(', ') }}}@if (m.whatsappNom) {, WhatsApp : {{ m.whatsappNom }}}</small></div>
        <button type="button" class="btn-pill btn-pill--contour" (click)="ouvrir()">{{ ouvert ? 'Fermer' : 'Modifier' }}</button>
      </div>
      @if (ouvert) {
        <form class="mt-3" (ngSubmit)="enregistrer()">
          @if (m.modifiable) {
            <label class="form-label" [for]="'t' + m.type">Texte ({{ texte.length }}/160)</label>
            <textarea [id]="'t' + m.type" class="form-control champ-arrondi" style="height: auto" rows="3" required maxlength="160" name="texte" [(ngModel)]="texte"></textarea>
            <div class="d-flex flex-wrap gap-1 mt-2">
              @for (v of m.variables; track v) { <button type="button" class="btn-pill btn-pill--contour py-1 px-2" (click)="texte = texte + ' {' + v + '}'">{{ '{' + v + '}' }}</button> }
              @if (texte !== m.propose) { <button type="button" class="btn-pill btn-pill--contour py-1 px-2" (click)="texte = m.propose">Remettre le texte proposé</button> }
            </div>
          }
          @if (whatsapp) {
            <div class="mt-3">
              <p class="small mb-2">Pour WhatsApp, faites accepter ce texte par Meta, en français, puis donnez ici le nom du modèle accepté :<br><code class="texte-meta">{{ m.texteMeta }}</code>
                @if (m.modifiable && texte !== m.texte) { <span class="d-block text-danger">Vous changez le texte : enregistrez, puis faites accepter le nouveau modèle avant de l'utiliser.</span> }</p>
              <input class="form-control champ-arrondi nom" pattern="[a-z0-9_]+" maxlength="100" name="nom" [(ngModel)]="nom" placeholder="absence_v1" aria-label="Nom du modèle WhatsApp">
            </div>
          }
          @if (m.modifiable || whatsapp) { <button type="submit" class="btn-pill btn-pill--plein mt-3" [disabled]="occupe">Enregistrer</button> }
        </form>
        @if (m.type !== 'ACCORD' && m.type !== 'ANNONCE') {
          <div class="mt-4">
            <p class="mb-2"><strong>Message vocal</strong><small class="d-block text-muted">Les parents l'écoutent dans leur espace, dans leur langue. Faites relire la traduction par quelqu'un qui parle bien cette langue.</small></p>
            @for (l of m.vocaux; track l) {
              <div class="d-flex flex-wrap align-items-center gap-2 mb-2"><span style="min-width: 90px">{{ l }}</span>
                <button type="button" class="btn-action btn-action--bleu" (click)="ecouter(l)">Écouter</button>
                <button type="button" class="btn-action btn-action--orange" (click)="retirer(l)">Retirer</button></div>
            }
            <div class="d-flex flex-wrap align-items-center gap-2">
              <select class="form-select champ-arrondi w-auto" [(ngModel)]="langue" aria-label="Langue du message vocal">@for (l of langues; track l) { <option [value]="l">{{ l }}</option> }</select>
              <input #son type="file" class="d-none" accept="audio/*" (change)="deposer(son)" aria-label="Fichier du message vocal">
              <button type="button" class="btn-pill btn-pill--contour" [disabled]="occupe" (click)="son.click()">Enregistrer ou choisir un son</button>
            </div>
          </div>
        }
      }
    </div>
  `,
  styles: ['.nom { max-width: 320px; } .texte-meta { overflow-wrap: anywhere; }'],
  styleUrls: ['../_ui-ecole.scss'],
})
export class ModeleMessageComponent {
  @Input({ required: true }) m!: ModeleMessageDto;
  @Input() whatsapp = false;
  @Output() enregistre = new EventEmitter<void>();
  readonly langues = LANGUES_FAMILLE;
  ouvert = false;
  texte = '';
  nom = '';
  langue = 'Bambara';
  occupe = false;

  constructor(private service: MessagesEcoleService) {}

  ouvrir(): void {
    this.ouvert = !this.ouvert;
    this.texte = this.m.texte;
    this.nom = this.m.whatsappNom ?? '';
  }

  enregistrer(): void {
    this.faire(this.service.ecrire(this.m.type, this.m.modifiable ? this.texte.trim() : '', this.nom.trim()));
  }

  deposer(champ: HTMLInputElement): void {
    const son = champ.files?.[0];
    champ.value = '';
    if (son) this.faire(this.service.enregistrerVoix(this.m.type, this.langue, son));
  }

  retirer(langue: string): void {
    confirmer(`Retirer le message en ${langue} ?`, 'Retirer').subscribe(() => this.faire(this.service.retirerVoix(this.m.type, langue)));
  }

  ecouter(langue: string): void {
    executer(this.service.voix(this.m.type, langue), (son) => jouer(son));
  }

  private faire(action: ReturnType<MessagesEcoleService['ecrire']>): void {
    this.occupe = true;
    executer(action, () => {
      this.occupe = false;
      this.enregistre.emit();
      Swal.fire({ icon: 'success', title: 'Enregistré', timer: 1200, showConfirmButton: false });
    }, () => (this.occupe = false));
  }
}

let enCours: HTMLAudioElement | null = null;

/** Un seul son à la fois. */
export function jouer(son: Blob): void {
  enCours?.pause();
  const adresse = URL.createObjectURL(son);
  enCours = new Audio(adresse);
  enCours.onended = () => URL.revokeObjectURL(adresse);
  enCours.play().catch(() => Swal.fire({ icon: 'warning', title: 'Ce téléphone ne peut pas lire ce son.' }));
}
