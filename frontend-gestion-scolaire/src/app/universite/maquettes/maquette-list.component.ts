import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize, forkJoin, switchMap } from 'rxjs';
import Swal from 'sweetalert2';
import { demanderTexte } from '../confirmation';
import { FormationDto, MaquetteResumeDto, STATUTS_MAQUETTE } from '../universite.model';
import { UniversiteService } from '../universite.service';

/** Versions de maquettes, toutes formations ou une seule (?formation=...). */
@Component({
  selector: 'app-maquette-list',
  imports: [FormsModule, RouterLink, FeatherModule],
  templateUrl: './maquette-list.component.html',
  styleUrls: ['../universite.scss'],
})
export class MaquetteListComponent implements OnInit {
  maquettes: MaquetteResumeDto[] = [];
  formations: FormationDto[] = [];
  formationId = '';
  chargement = true;
  erreur = '';
  readonly statuts = STATUTS_MAQUETTE;

  constructor(readonly universite: UniversiteService, private route: ActivatedRoute, private router: Router) {}

  ngOnInit(): void {
    this.formationId = this.route.snapshot.queryParamMap.get('formation') ?? '';
    forkJoin({ maquettes: this.universite.maquettes(), formations: this.universite.formations() })
      .pipe(finalize(() => (this.chargement = false)))
      .subscribe({
        next: ({ maquettes, formations }) => {
          this.maquettes = maquettes;
          this.formations = formations;
        },
        error: (e: Error) => (this.erreur = e.message),
      });
  }

  get lignes(): MaquetteResumeDto[] {
    return this.maquettes
      .filter((m) => !this.formationId || m.formationId === this.formationId)
      .sort((a, b) => a.formationIntitule.localeCompare(b.formationIntitule) || b.version - a.version);
  }

  get formationChoisie(): FormationDto | undefined {
    return this.formations.find((f) => f.id === this.formationId);
  }

  creer(): void {
    demanderTexte('Pour quelle promotion ?', 'Créer', 40, 'Ex. 2026-2027')
      .pipe(switchMap((promotion) => this.universite.creerMaquette(this.formationId, promotion)))
      .subscribe({
        next: (m) => this.router.navigate(['/universite/maquettes', m.id]),
        error: (e: Error) => Swal.fire({ icon: 'warning', title: 'Création impossible', text: e.message }),
      });
  }
}
