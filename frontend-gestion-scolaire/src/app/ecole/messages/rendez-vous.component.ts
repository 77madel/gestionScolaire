import { DatePipe, NgTemplateOutlet } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { switchMap } from 'rxjs';
import {
  AnneeScolaireService, ClasseDto, ClasseService, EleveDto, EleveService, FORMULAIRE, MessagesEcoleService, RendezVousDto, STATUTS_RENDEZ_VOUS, StatutRendezVous, TYPES_RENDEZ_VOUS, TypeRendezVous, aujourdhui, confirmer,
  demanderTexte, executer,
} from '@core';
import Swal from 'sweetalert2';
import { OngletsMessagesComponent } from './onglets-messages.component';

/** Inviter un parent ou toute une classe, répondre aux demandes, et noter qui est venu. */
@Component({
  selector: 'app-rendez-vous-ecole',
  imports: [FORMULAIRE, DatePipe, NgTemplateOutlet, RouterLink, OngletsMessagesComponent],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Messages</h5></li>
        <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
        <li class="breadcrumb-item">Rendez-vous</li>
      </ul>
      <div class="section-body">
        <app-onglets-messages />
        <div class="row">
          <div class="col-lg-5 mb-3">
            <form class="carte-arrondie" (ngSubmit)="inviter()">
              <h6>Inviter les parents</h6>
              <div class="onglet-segmente flex-wrap mb-3">
                <button type="button" class="onglet-segmente__bouton" [class.onglet-segmente__bouton--actif]="!pourClasse" (click)="choisir(false)">D'un élève</button>
                <button type="button" class="onglet-segmente__bouton" [class.onglet-segmente__bouton--actif]="pourClasse" (click)="choisir(true)">D'une classe</button>
              </div>
              @if (pourClasse) {
                <label class="form-label d-block" for="classe">Classe</label>
                <select id="classe" required class="form-select champ-arrondi mb-3" name="classe" [(ngModel)]="classeId">@for (c of classes; track c.id) { <option [value]="c.id">{{ c.nom }}</option> }</select>
              } @else if (eleve) {
                <p class="mb-3"><strong>{{ eleve.prenom }} {{ eleve.nom }}</strong>, {{ eleve.matricule }} <button type="button" class="btn-pill btn-pill--contour ms-2" (click)="eleve = null">Changer</button></p>
              } @else {
                <label class="form-label d-block" for="recherche">Élève</label>
                <div class="d-flex gap-2 mb-2"><input id="recherche" class="form-control champ-arrondi" name="recherche" [(ngModel)]="recherche" placeholder="Nom ou matricule" (keydown.enter)="chercher(); $event.preventDefault()">
                  <button type="button" class="btn-pill btn-pill--contour" [disabled]="recherche.trim().length < 2" (click)="chercher()">Chercher</button></div>
                @if (eleves) {
                  <div class="resultats-eleves mb-3">
                    @for (x of eleves; track x.id) { <button type="button" class="resultat-eleve w-100 text-start" (click)="eleve = x"><span class="resultat-eleve__avatar">{{ x.prenom[0] }}{{ x.nom[0] }}</span> <span>{{ x.prenom }} {{ x.nom }}, {{ x.matricule }}</span></button> }
                    @empty { <p class="text-muted p-3 mb-0">Aucun élève trouvé.</p> }
                  </div>
                }
              }
              <div class="row g-3">
                @if (!pourClasse) {
                  <div class="col-sm-6"><label class="form-label" for="type">Type</label>
                    <select id="type" class="form-select champ-arrondi" name="type" [(ngModel)]="type"><option value="RENDEZ_VOUS">Rendez-vous</option><option value="CONVOCATION">Convocation</option></select></div>
                }
                <div class="col-sm-6"><label class="form-label" for="quand">Date et heure</label>
                  <input id="quand" type="datetime-local" required class="form-control champ-arrondi" name="quand" [min]="maintenant" [(ngModel)]="quand"></div>
                <div class="col-12"><label class="form-label" for="objet">Objet</label>
                  <input id="objet" required maxlength="200" class="form-control champ-arrondi" name="objet" [(ngModel)]="objet" [placeholder]="pourClasse ? 'Résultats du trimestre' : 'Retards répétés'"></div>
              </div>
              <button type="submit" class="btn-pill btn-pill--plein mt-3" [disabled]="occupe || (!pourClasse && !eleve)">Envoyer l'invitation</button>
            </form>
          </div>
          <div class="col-lg-7 mb-3">
            <div class="carte-arrondie">
              <form class="d-flex flex-wrap align-items-end gap-2 mb-3" (ngSubmit)="charger()">
                <div><label class="form-label" for="du">Du</label><input id="du" type="date" required class="form-control champ-arrondi" name="du" [(ngModel)]="du"></div>
                <div><label class="form-label" for="au">Au</label><input id="au" type="date" required class="form-control champ-arrondi" name="au" [min]="du" [(ngModel)]="au"></div>
                <button type="submit" class="btn-pill btn-pill--contour">Afficher</button>
              </form>
              @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
              @if (liste) {
                @if (aRepondre.length) { <h6>À répondre <span class="pastille-compte">{{ aRepondre.length }}</span></h6> }
                @for (r of aRepondre; track r.id) { <ng-container [ngTemplateOutlet]="ligne" [ngTemplateOutletContext]="{ $implicit: r }" /> }
                @for (j of jours; track j.jour) {
                  <h6 class="mt-3">{{ j.jour | date: 'EEEE d MMMM' }}@if (j.liste.length > 3) {<small class="text-muted ms-2">{{ confirmes(j.liste) }} confirmé{{ confirmes(j.liste) > 1 ? 's' : '' }} sur {{ j.liste.length }}</small>}</h6>
                  @for (r of j.liste; track r.id) { <ng-container [ngTemplateOutlet]="ligne" [ngTemplateOutletContext]="{ $implicit: r }" /> }
                }
                @if (!liste.length) { <p class="text-muted mb-0">Aucun rendez-vous entre ces dates.</p> }
              }
            </div>
          </div>
        </div>
      </div>
    </section>
    <ng-template #ligne let-r>
      <div class="py-2 border-bottom d-flex flex-wrap justify-content-between align-items-center gap-2">
        <div class="flex-grow-1" style="flex-basis: 240px">
          <strong>{{ r.dateHeure | date: (enAttente(r) ? 'dd/MM HH:mm' : 'HH:mm') }}</strong> {{ r.parent }}, pour {{ r.eleve }} <span class="badge-statut badge-statut--{{ statut(r).couleur }}">{{ statut(r).libelle }}</span>
          <small class="d-block text-muted">{{ genre(r) }} : {{ r.objet }}. Tél. {{ r.telephone }}</small>
          @if (r.reponse) { <small class="d-block">« {{ r.reponse }} »</small> }
        </div>
        <div class="d-flex flex-wrap gap-2">
          @if (passe(r)) {
            @if (r.statut !== 'ANNULE') {
              <button type="button" class="btn-action btn-action--vert" [disabled]="r.statut === 'HONORE'" (click)="suivre(r, 'HONORE')">Venu</button>
              <button type="button" class="btn-action btn-action--orange" [disabled]="r.statut === 'ABSENT'" (click)="suivre(r, 'ABSENT')">Pas venu</button>
            }
          } @else if (r.statut !== 'ANNULE') {
            @if (r.demandeParParent && r.statut === 'PROPOSE') { <button type="button" class="btn-action btn-action--vert" (click)="suivre(r, 'CONFIRME')">Accepter</button> }
            <button type="button" class="btn-action btn-action--bleu" (click)="deplacer(r)">Autre date</button>
            <button type="button" class="btn-action btn-action--orange" (click)="annuler(r)">Annuler</button>
          }
        </div>
      </div>
    </ng-template>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class RendezVousEcoleComponent implements OnInit {
  readonly maintenant = `${aujourdhui()}T00:00`;
  pourClasse = false;
  classes: ClasseDto[] = [];
  classeId = '';
  recherche = '';
  eleves: EleveDto[] | null = null;
  eleve: EleveDto | null = null;
  type: TypeRendezVous = 'RENDEZ_VOUS';
  quand = '';
  objet = '';
  du = aujourdhui();
  au = plusTard(30);
  liste: RendezVousDto[] | null = null;
  aRepondre: RendezVousDto[] = [];
  jours: { jour: string; liste: RendezVousDto[] }[] = [];
  erreur = '';
  occupe = false;

  constructor(private service: MessagesEcoleService, private elevesService: EleveService, private annees: AnneeScolaireService, private classesService: ClasseService, private route: ActivatedRoute) {}

  ngOnInit(): void {
    this.charger();
    this.annees.findActive().pipe(switchMap((a) => this.classesService.findByAnneeScolaire(a.id, { size: 200 }))).subscribe({
      next: (p) => (this.classes = p.content.sort((a, b) => a.nom.localeCompare(b.nom, 'fr', { numeric: true }))), error: () => undefined,
    });
    const id = this.route.snapshot.queryParamMap.get('eleve');
    if (id) executer(this.elevesService.findById(id), (e) => (this.eleve = e));
  }

  charger(): void {
    this.erreur = '';
    this.service.rendezVous(this.du, this.au).subscribe({
      next: (l) => {
        this.liste = l;
        this.aRepondre = l.filter((r) => this.enAttente(r));
        const autres = l.filter((r) => !this.enAttente(r));
        this.jours = [...new Set(autres.map((r) => r.dateHeure.slice(0, 10)))].map((jour) => ({ jour, liste: autres.filter((r) => r.dateHeure.startsWith(jour)) }));
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  /** L'école doit répondre : demande d'un parent, ou parent qui ne peut pas venir. */
  enAttente(r: RendezVousDto): boolean {
    return !this.passe(r) && (r.statut === 'REPORTE' || (r.statut === 'PROPOSE' && r.demandeParParent));
  }

  statut(r: RendezVousDto): { libelle: string; couleur: string } {
    return r.statut === 'PROPOSE' && r.demandeParParent ? { libelle: 'Demandé par le parent', couleur: 'bleu' } : STATUTS_RENDEZ_VOUS[r.statut];
  }

  genre(r: RendezVousDto): string {
    return TYPES_RENDEZ_VOUS[r.type];
  }

  passe(r: RendezVousDto): boolean {
    return new Date(r.dateHeure) < new Date();
  }

  confirmes(liste: RendezVousDto[]): number {
    return liste.filter((r) => r.statut === 'CONFIRME').length;
  }

  choisir(classe: boolean): void {
    this.pourClasse = classe;
    this.objet = '';
  }

  chercher(): void {
    if (this.recherche.trim().length > 1) executer(this.elevesService.findAll({ q: this.recherche.trim(), size: 10 }), (p) => (this.eleves = p.content));
  }

  inviter(confirme = false): void {
    if (this.pourClasse && !confirme) {
      const classe = this.classes.find((c) => c.id === this.classeId)?.nom ?? '';
      confirmer(`Inviter tous les parents de ${classe} ?`, 'Inviter', 'Chaque famille reçoit un message.').subscribe(() => this.inviter(true));
      return;
    }
    this.occupe = true;
    const saisie = { eleveId: this.pourClasse ? null : this.eleve!.id!, classeId: this.pourClasse ? this.classeId : null, type: this.pourClasse ? ('REUNION' as const) : this.type, dateHeure: this.quand, objet: this.objet.trim(), confirme };
    executer(this.service.proposer(saisie), ({ familles }) => {
      this.occupe = false;
      this.eleve = this.eleves = null;
      this.recherche = this.objet = '';
      if (this.quand.slice(0, 10) > this.au) this.au = this.quand.slice(0, 10);
      this.charger();
      Swal.fire({ icon: 'success', title: familles > 1 ? `${familles} familles invitées` : 'Invitation envoyée', timer: 1800, showConfirmButton: false });
    }, () => (this.occupe = false));
  }

  suivre(r: RendezVousDto, statut: StatutRendezVous, reponse = ''): void {
    executer(this.service.suivre(r.id, { statut, reponse }), () => this.charger());
  }

  annuler(r: RendezVousDto): void {
    demanderTexte(`Annuler le rendez-vous avec ${r.parent}`, "Annuler le rendez-vous", 200, 'Raison, envoyée au parent').subscribe((raison) => this.suivre(r, 'ANNULE', raison));
  }

  deplacer(r: RendezVousDto): void {
    Swal.fire({
      title: `Autre date pour ${r.parent}`, input: 'datetime-local', inputValue: r.dateHeure.slice(0, 16), showCancelButton: true, confirmButtonText: 'Proposer cette date', cancelButtonText: 'Fermer',
      inputValidator: (v: string) => (!v || new Date(v) <= new Date() ? 'Choisissez une date à venir.' : v === r.dateHeure.slice(0, 16) ? 'Choisissez une autre date.' : null),
    }).then((choix) => {
      if (choix.isConfirmed) executer(this.service.suivre(r.id, { dateHeure: choix.value as string }), () => this.charger());
    });
  }
}

function plusTard(jours: number): string {
  const [annee, mois, jour] = aujourdhui().split('-').map(Number);
  return new Date(Date.UTC(annee, mois - 1, jour + jours)).toISOString().slice(0, 10);
}
