import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { switchMap } from 'rxjs';
import { AnneeScolaireService, ClasseDto, ClasseService, FORMULAIRE, PretManuelDto, VieScolaireService, aujourdhui, confirmer, executer } from '@core';
import { OngletsVieScolaireComponent } from './onglets-vie-scolaire.component';

interface LignePret {
  eleveId: string;
  nom: string;
  numero: string;
}

/** Prêter un manuel à une classe, puis noter les retours. */
@Component({
  selector: 'app-manuels',
  imports: [DatePipe, FORMULAIRE, OngletsVieScolaireComponent],
  template: `
    <section class="main-content">
      <app-onglets-vie-scolaire />
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (saisie) {
          <form class="carte-arrondie mb-3" (ngSubmit)="preter()">
            <h6>Prêter un manuel</h6>
            <div class="row">
              <div class="col-md-5 mb-3"><label class="form-label" for="titre">Titre *</label><input id="titre" name="titre" class="form-control champ-arrondi" required maxlength="150" placeholder="Ex. Mathématiques 7e année" list="titres" [(ngModel)]="titre"><datalist id="titres">@for (t of titres; track t) { <option [value]="t"></option> }</datalist></div>
              <div class="col-md-3 mb-3"><label class="form-label" for="retour">Retour prévu le</label><input id="retour" name="retour" type="date" class="form-control champ-arrondi" [min]="jour" [(ngModel)]="retour"></div>
              <div class="col-md-4 mb-3"><label class="form-label" for="classe">Classe *</label><select id="classe" name="classe" class="form-select champ-arrondi" required [(ngModel)]="classeId" (ngModelChange)="chargerLaClasse()"><option value="" disabled>Choisir</option>@for (c of classes; track c.id) { <option [value]="c.id">{{ c.nom }}</option> }</select></div>
            </div>
            @if (eleves; as liste) {
              @if (liste.length) {
                <div class="d-flex flex-wrap align-items-center gap-2 mb-2"><span class="text-muted small me-auto">Écrivez le numéro de l'exemplaire remis. Laissez vide pour un élève qui n'en reçoit pas.</span><button type="button" class="btn-pill btn-pill--contour" (click)="numeroter(liste)">Numéroter à la suite</button></div>
                <div class="row">@for (e of liste; track e.eleveId) {
                  <div class="col-md-6 col-lg-4 d-flex align-items-center gap-2 mb-2"><label class="flex-grow-1 mb-0" [for]="'n' + $index">{{ e.nom }}</label><input [id]="'n' + $index" [name]="'n' + $index" class="form-control champ-arrondi" style="width: 90px" maxlength="30" [(ngModel)]="e.numero"></div>
                }</div>
              } @else { <p class="text-muted">Aucun élève dans cette classe.</p> }
            }
            <button type="submit" class="btn-pill btn-pill--plein me-2" [disabled]="!remplis.length || occupe">Prêter {{ remplis.length }} exemplaire(s)</button><button type="button" class="btn-pill btn-pill--contour" (click)="saisie = false">Annuler</button>
          </form>
        }
        @if (prets) {
          <div class="carte-arrondie">
            <div class="d-flex flex-wrap align-items-center gap-2 mb-2">
              <h6 class="me-auto mb-0">Manuels prêtés <span class="pastille-compte">{{ prets.length }}</span></h6>
              <input class="form-control champ-arrondi w-auto" placeholder="Élève, classe ou titre" aria-label="Chercher" [(ngModel)]="q">
              @if (!saisie) { <button type="button" class="btn-pill btn-pill--plein" (click)="saisie = true">Prêter</button> }
            </div>
            @if (choix.size) {
              <form class="d-flex flex-wrap align-items-end gap-2 mb-3" (ngSubmit)="rendre()">
                <div><label class="form-label" for="etat">État des livres rendus</label><input id="etat" name="etat" class="form-control champ-arrondi" maxlength="100" placeholder="Ex. bon état" [(ngModel)]="etat"></div>
                <button type="submit" class="btn-pill btn-pill--plein" [disabled]="occupe">Noter {{ choix.size }} retour(s)</button>
              </form>
            }
            @for (p of visibles; track p.id) {
              <div class="d-flex flex-wrap align-items-center gap-2 border-top py-2">
                <input type="checkbox" class="form-check-input" [attr.aria-label]="'Rendu : ' + p.titre + ' de ' + p.eleve" [checked]="choix.has(p.id)" (change)="basculer(p.id)">
                <div class="me-auto"><strong>{{ p.titre }}</strong>, n° {{ p.numero }}<small class="d-block text-muted">{{ p.eleve }}{{ p.classe ? ', ' + p.classe : '' }}, depuis le {{ p.datePret | date: 'dd/MM/yyyy' }}@if (p.retourPrevu) {, retour le {{ p.retourPrevu | date: 'dd/MM/yyyy' }}}</small></div>
                @if (p.enRetard) { <span class="badge-statut badge-statut--rouge">En retard</span> }
                <button type="button" class="btn-icone btn-icone--rouge" title="Noté par erreur" [attr.aria-label]="'Effacer le prêt de ' + p.eleve" (click)="effacer(p)"><i class="fas fa-trash"></i></button>
              </div>
            } @empty { <p class="text-muted mb-0">{{ q ? 'Aucun prêt ne correspond.' : 'Aucun manuel prêté.' }}</p> }
          </div>
        } @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm"></span></div> }
      </div>
    </section>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class ManuelsComponent implements OnInit {
  readonly jour = aujourdhui();
  prets: PretManuelDto[] | null = null;
  classes: ClasseDto[] = [];
  eleves: LignePret[] | null = null;
  choix = new Set<string>();
  saisie = false;
  titre = '';
  retour = '';
  classeId = '';
  etat = '';
  q = '';
  occupe = false;
  erreur = '';

  constructor(private service: VieScolaireService, private annees: AnneeScolaireService, private classesService: ClasseService) {}

  ngOnInit(): void {
    this.charger();
    this.annees.findActive().pipe(switchMap((a) => this.classesService.findByAnneeScolaire(a.id, { size: 200 }))).subscribe({ next: (p) => (this.classes = p.content), error: (e: Error) => (this.erreur = e.message) });
  }

  charger(): void {
    this.choix.clear();
    this.service.manuels().subscribe({ next: (p) => (this.prets = p.sort((a, b) => a.titre.localeCompare(b.titre) || a.numero.localeCompare(b.numero, 'fr', { numeric: true }))), error: (e: Error) => (this.erreur = e.message) });
  }

  get titres(): string[] {
    return [...new Set((this.prets ?? []).map((p) => p.titre))];
  }

  get visibles(): PretManuelDto[] {
    const q = this.q.trim().toLowerCase();
    return (this.prets ?? []).filter((p) => !q || `${p.eleve} ${p.classe} ${p.titre} ${p.numero}`.toLowerCase().includes(q));
  }

  get remplis(): LignePret[] {
    return (this.eleves ?? []).filter((e) => e.numero.trim());
  }

  chargerLaClasse(): void {
    const demande = this.classeId;
    this.eleves = null;
    executer(this.service.elevesPourManuels(demande), (l) => {
      if (demande === this.classeId) this.eleves = l.map((e) => ({ eleveId: e.id, nom: e.nom, numero: '' }));
    });
  }

  /** À partir du premier numéro écrit, ou de 1. */
  numeroter(liste: LignePret[]): void {
    const premier = +(liste.find((e) => /^\d+$/.test(e.numero.trim()))?.numero ?? 1);
    liste.forEach((e, i) => (e.numero = String(premier + i)));
  }

  preter(): void {
    this.occupe = true;
    executer(this.service.preter({ titre: this.titre, retourPrevu: this.retour || null, exemplaires: this.remplis.map((e) => ({ eleveId: e.eleveId, numero: e.numero.trim() })) }), () => {
      this.occupe = this.saisie = false;
      this.titre = this.classeId = '';
      this.eleves = null;
      this.charger();
    }, () => (this.occupe = false));
  }

  basculer(id: string): void {
    if (!this.choix.delete(id)) this.choix.add(id);
  }

  rendre(): void {
    this.occupe = true;
    executer(this.service.rendre([...this.choix], this.etat.trim() || null), () => {
      this.occupe = false;
      this.etat = '';
      this.charger();
    }, () => (this.occupe = false));
  }

  effacer(p: PretManuelDto): void {
    executer(confirmer('Effacer ce prêt ?', 'Effacer', "Seulement s'il a été noté par erreur. Pour un livre rendu, cochez-le.").pipe(switchMap(() => this.service.effacerPret(p.id))), () => this.charger());
  }
}
