import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { ClasseInscriptionDto, FORMULAIRE, InscriptionsHorsLigneService, PreparationInscriptionDto, executer } from '@core';
import Swal from 'sweetalert2';
import { ChampsEnfantComponent, ChampsResponsableComponent, ficheVide } from '../../partage/champs-fiche.component';
import { FichesGardeesComponent } from './fiches-gardees.component';

/** Un nouvel élève, son responsable et sa classe sur un seul écran : la fiche part quand la connexion revient. */
@Component({
  selector: 'app-inscription-sans-internet',
  imports: [FORMULAIRE, RouterLink, ChampsEnfantComponent, ChampsResponsableComponent, FichesGardeesComponent],
  styleUrls: ['../../_ui-ecole.scss'],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style ">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Inscrire sans internet</h5></li>
        <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
        <li class="breadcrumb-item"><a routerLink="/ecole/inscriptions">Inscriptions</a></li>
      </ul>
      <div class="section-body">
        <app-fiches-gardees></app-fiches-gardees>
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (preparation; as p) {
          @if (p.classes.length) {
            <form (ngSubmit)="enregistrer(p)">
              <div class="carte-arrondie mb-3">
                <h6 class="mb-3">L'enfant</h6>
                <div class="row"><div class="col-md-6 mb-3"><label class="form-label" for="classe">Classe *</label>
                  <select id="classe" name="classe" class="form-select" [(ngModel)]="classeId" required><option value="" disabled>Choisir</option>
                    @for (c of p.classes; track c.id) { <option [value]="c.id">{{ c.nom }}</option> }</select></div></div>
                <app-champs-enfant [d]="fiche"></app-champs-enfant>
              </div>
              <div class="carte-arrondie mb-3">
                <h6 class="mb-3">Le responsable</h6>
                <app-champs-responsable [d]="fiche"></app-champs-responsable>
                <div class="form-check mb-2"><input id="accord" name="accord" type="checkbox" class="form-check-input" [(ngModel)]="fiche.accordDonnees" required>
                  <label class="form-check-label" for="accord">Le responsable accepte que l'école garde ces informations. *</label></div>
                <div class="form-check"><input id="photo" name="photo" type="checkbox" class="form-check-input" [(ngModel)]="fiche.accordPhoto">
                  <label class="form-check-label" for="photo">Il accepte que l'école utilise la photo de l'enfant.</label></div>
              </div>
              <p class="text-muted">La direction validera l'inscription. Les pièces et la photo s'ajoutent ensuite, avec internet.</p>
              <button type="submit" class="btn-pill btn-pill--plein" [disabled]="occupe">Enregistrer l'inscription</button>
            </form>
          } @else { <div class="alert alert-warning">Aucune classe n'est ouverte pour cette année.</div> }
        }
      </div>
    </section>`,
})
export class InscriptionSansInternetComponent implements OnInit {
  preparation: PreparationInscriptionDto | null = null;
  fiche = ficheVide();
  classeId = '';
  occupe = false;
  erreur = '';

  constructor(private service: InscriptionsHorsLigneService) {}

  ngOnInit(): void {
    this.service.preparer().subscribe({ next: (p) => (this.preparation = p), error: (e: Error) => (this.erreur = e.message) });
  }

  enregistrer(p: PreparationInscriptionDto): void {
    const classe = p.classes.find((c) => c.id === this.classeId) as ClasseInscriptionDto;
    this.occupe = true;
    executer(this.service.enregistrer(classe, { ...this.fiche, niveauId: classe.niveauId, tuteurEmail: this.fiche.tuteurEmail?.trim() || null }).pipe(finalize(() => (this.occupe = false))), (r) => {
      const nom = `${this.fiche.prenom} ${this.fiche.nom}`;
      this.fiche = ficheVide();
      window.scrollTo({ top: 0 });
      if (r === 'choix') return;
      Swal.fire({
        icon: 'success', title: r === 'envoye' ? 'Inscription envoyée' : 'Inscription gardée sur cet appareil',
        text: r === 'envoye' ? `La direction peut maintenant valider l’inscription de ${nom}.` : `Il n’y a pas de connexion. L’inscription de ${nom} partira toute seule dès qu’elle revient.`,
      });
    });
  }
}
