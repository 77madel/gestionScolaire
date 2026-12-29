import { DatePipe } from '@angular/common';
import { Component, Input, OnChanges } from '@angular/core';
import { FeatherModule } from 'angular-feather';
import { AbsencesEcoleService, AnneeScolaireDto, FORMULAIRE, JOURS_NON_TRAVAILLES, JourNonTravailleDto, TypeJourNonTravaille, confirmer, executer } from '@core';

/** Jours fériés, congés et fermetures : ni cours, ni appel, ni message d'absence. */
@Component({
  selector: 'app-jours-sans-cours',
  imports: [DatePipe, FeatherModule, FORMULAIRE],
  template: `
    <div class="carte-arrondie">
      <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-2">
        <h6 class="mb-0">Jours fériés et congés</h6>
        <button type="button" class="btn-pill btn-pill--contour" [disabled]="occupe" (click)="fetes()">Ajouter les fêtes à date fixe du Mali</button>
      </div>
      <p class="text-muted small">Ces jours-là, l'application n'attend pas d'appel et n'envoie pas de message d'absence. La Korité, la Tabaski, le Maouloud et le lundi de Pâques changent de date chaque année : ajoutez-les vous-même.</p>
      <div class="row g-3">
        <div class="col-lg-7">
          @for (j of jours; track j.id) {
            <div class="py-2 border-bottom d-flex justify-content-between align-items-center gap-2">
              <div><strong>{{ j.libelle }}</strong><small class="d-block text-muted">{{ j.debut === j.fin ? '' : 'Du ' }}{{ j.debut | date: 'dd/MM/yyyy' }}{{ j.debut === j.fin ? '' : ' au ' + (j.fin | date: 'dd/MM/yyyy') }}, {{ types[j.type] }}</small></div>
              <div class="text-nowrap">
                <button type="button" class="btn-icone" title="Modifier" (click)="saisie = copie(j)"><i-feather name="edit-2" class="icon-16"></i-feather></button>
                <button type="button" class="btn-icone btn-icone--rouge" title="Supprimer" (click)="supprimer(j)"><i-feather name="trash-2" class="icon-16"></i-feather></button>
              </div>
            </div>
          } @empty { <p class="text-muted">Aucun jour enregistré.</p> }
        </div>
        <form class="col-lg-5" #f="formulaire" (ngSubmit)="enregistrer()">
          <label class="form-label" for="jl">Nom</label><input id="jl" class="form-control champ-arrondi mb-2" name="libelle" [(ngModel)]="saisie.libelle" required maxlength="100" placeholder="Ex. Congé du premier trimestre">
          <label class="form-label" for="jt">Type</label><select id="jt" class="form-select champ-arrondi mb-2" name="type" [(ngModel)]="saisie.type" required>@for (t of cles; track t) { <option [value]="t">{{ types[t] }}</option> }</select>
          <div class="row">
            <div class="col-6 mb-2"><label class="form-label" for="jd">Premier jour</label><input id="jd" type="date" class="form-control champ-arrondi" name="debut" [(ngModel)]="saisie.debut" (ngModelChange)="suivre()" required [min]="annee.dateDebut" [max]="annee.dateFin"></div>
            <div class="col-6 mb-2"><label class="form-label" for="jf">Dernier jour</label><input id="jf" type="date" class="form-control champ-arrondi" name="fin" [(ngModel)]="saisie.fin" required [min]="saisie.debut || annee.dateDebut" [max]="annee.dateFin"></div>
          </div>
          <button type="submit" class="btn-pill btn-pill--plein" [disabled]="occupe">{{ saisie.id ? 'Mettre à jour' : 'Ajouter' }}</button>
          @if (saisie.id) { <button type="button" class="btn-pill btn-pill--contour ms-2" (click)="saisie = vide()">Annuler</button> }
        </form>
      </div>
    </div>
  `,
  styleUrls: ['../../_ui-ecole.scss'],
})
export class JoursSansCoursComponent implements OnChanges {
  @Input({ required: true }) annee!: AnneeScolaireDto;
  readonly types = JOURS_NON_TRAVAILLES;
  readonly cles = Object.keys(JOURS_NON_TRAVAILLES) as TypeJourNonTravaille[];
  jours: JourNonTravailleDto[] = [];
  saisie = this.vide();
  occupe = false;

  constructor(private service: AbsencesEcoleService) {}

  ngOnChanges(): void {
    this.saisie = this.vide();
    executer(this.service.jours(this.annee.id), (j) => (this.jours = j));
  }

  vide(): JourNonTravailleDto {
    return { id: null, debut: '', fin: '', type: 'CONGE', libelle: '' };
  }

  copie(j: JourNonTravailleDto): JourNonTravailleDto {
    return { ...j };
  }

  suivre(): void {
    if (!this.saisie.fin || this.saisie.fin < this.saisie.debut) this.saisie.fin = this.saisie.debut;
  }

  enregistrer(): void {
    this.occupe = true;
    executer(this.service.enregistrerJour(this.annee.id, this.saisie), (j) => { this.recevoir(j); this.saisie = this.vide(); }, () => (this.occupe = false));
  }

  fetes(): void {
    this.occupe = true;
    executer(this.service.ajouterLesFetes(this.annee.id), (j) => this.recevoir(j), () => (this.occupe = false));
  }

  supprimer(j: JourNonTravailleDto): void {
    confirmer(`Supprimer « ${j.libelle} » ?`, 'Supprimer').subscribe(() => executer(this.service.supprimerJour(j.id!), () => (this.jours = this.jours.filter((x) => x.id !== j.id))));
  }

  private recevoir(jours: JourNonTravailleDto[]): void {
    this.jours = jours;
    this.occupe = false;
  }
}
