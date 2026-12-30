import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import Swal from 'sweetalert2';
import { DonneesEcoleService, FORMULAIRE, InfoDonneesDto, ProfilService, executer } from '@core';
import { OngletsDonneesComponent } from './onglets-donnees.component';

/** Ce que l'école ajoute à la page lue par les familles ; le reste de la page s'écrit seul. */
@Component({
  selector: 'app-information-donnees',
  imports: [RouterLink, FORMULAIRE, OngletsDonneesComponent],
  template: `
    <section class="main-content">
      <app-onglets-donnees />
      <div class="section-body">
        @if (info; as i) {
          <form class="carte-arrondie" (ngSubmit)="enregistrer(i)">
            <div class="d-flex flex-wrap align-items-center gap-2 mb-2"><h6 class="mb-0 me-auto">Page lue par les familles</h6>@if (profil.profil()?.etablissementId; as id) { <a class="btn-pill btn-pill--contour" [routerLink]="['/donnees-ecole', id]" target="_blank">Voir la page</a> }</div>
            <p class="text-muted">Elle dit quelles données l'école garde, pourquoi, combien de temps, et comment demander à les voir ou à les corriger. Tout le monde peut la lire. Complétez-la ici.</p>
            <div class="row">
              <div class="col-md-4 mb-3"><label class="form-label" for="responsable">Personne responsable</label><input id="responsable" name="responsable" class="form-control champ-arrondi" maxlength="150" placeholder="Ex. Awa Sidibé, directrice" [(ngModel)]="i.responsable"></div>
              <div class="col-md-4 mb-3"><label class="form-label" for="contact">Où la joindre</label><input id="contact" name="contact" class="form-control champ-arrondi" maxlength="150" placeholder="Vide : le téléphone et l'e-mail de l'école" [(ngModel)]="i.contact"></div>
              <div class="col-md-4 mb-3"><label class="form-label" for="recepisse">Numéro de déclaration à l'APDP</label><input id="recepisse" name="recepisse" class="form-control champ-arrondi" maxlength="100" [(ngModel)]="i.recepisse"></div>
              <div class="col-12 mb-3"><label class="form-label" for="complement">Autre chose à dire</label><textarea id="complement" name="complement" class="form-control champ-arrondi" rows="3" maxlength="2000" [(ngModel)]="i.complement"></textarea></div>
            </div>
            <p class="text-muted small">L'école doit déclarer ses fichiers à l'APDP (Autorité de protection des données à caractère personnel) avant d'y mettre de vraies données.</p>
            <button type="submit" class="btn-pill btn-pill--plein" [disabled]="occupe">Enregistrer</button>
          </form>
        }
      </div>
    </section>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class InformationDonneesComponent implements OnInit {
  info: InfoDonneesDto | null = null;
  occupe = false;

  constructor(private service: DonneesEcoleService, readonly profil: ProfilService) {}

  ngOnInit(): void {
    executer(this.service.information(), (i) => (this.info = i));
  }

  enregistrer(i: InfoDonneesDto): void {
    this.occupe = true;
    executer(this.service.informer(i), () => {
      this.occupe = false;
      Swal.fire({ icon: 'success', title: 'Page mise à jour', timer: 1500, showConfirmButton: false });
    }, () => (this.occupe = false));
  }
}
