import { DatePipe } from '@angular/common';
import { Component, DestroyRef, OnInit, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Observable, finalize, switchMap } from 'rxjs';
import { confirmer, executer } from '../confirmation';
import { Champs, DepotDto, DevoirDetailDto, EspaceCoursDto, poids } from './cours.model';
import { CoursService } from './cours.service';
import { SaisieDevoirComponent } from './saisie-devoir.component';

/** Travaux remis pour un devoir, réponse de l'enseignant et étudiants qui n'ont rien remis. */
@Component({
  selector: 'app-devoir-detail',
  imports: [DatePipe, FormsModule, RouterLink, FeatherModule, SaisieDevoirComponent],
  templateUrl: './devoir-detail.component.html',
  styleUrls: ['../universite.scss'],
})
export class DevoirDetailComponent implements OnInit {
  detail: DevoirDetailDto | null = null;
  /** Chargé quand on modifie : groupes de l'enseignant et taille acceptée. */
  espace: EspaceCoursDto | null = null;
  reponse: DepotDto | null = null;
  retour = '';
  envoi = false;
  erreur = '';
  readonly poids = poids;
  private readonly destroyRef = inject(DestroyRef);

  constructor(readonly service: CoursService, private route: ActivatedRoute, private router: Router) {}

  ngOnInit(): void {
    this.route.paramMap.pipe(switchMap((p) => this.service.devoir(p.get('id')!)), takeUntilDestroyed(this.destroyRef))
      .subscribe({ next: (d) => this.montrer(d), error: (e: Error) => (this.erreur = e.message) });
  }

  private montrer(d: DevoirDetailDto): void {
    this.detail = d;
    this.espace = null;
    this.reponse = null;
  }

  get lienCours(): string[] {
    return ['/universite/cours', this.detail!.cours.anneeId, this.detail!.cours.ecId];
  }

  modifier(): void {
    const c = this.detail!.cours;
    executer(this.service.espace(c.anneeId, c.ecId, false), (e) => (this.espace = e));
  }

  enregistrer(d: { champs: Champs; fichier: File | null }): void {
    this.agir(this.service.modifierDevoir(this.detail!.devoir.id, d.champs, d.fichier));
  }

  repondre(d: DepotDto): void {
    this.reponse = d;
    this.retour = d.retour ?? '';
  }

  envoyer(): void {
    this.agir(this.service.repondre(this.reponse!.id, this.retour.trim()));
  }

  retirer(): void {
    executer(confirmer('Retirer ce devoir ?', 'Retirer').pipe(switchMap(() => this.service.retirerDevoir(this.detail!.devoir.id))), () => this.router.navigate(this.lienCours));
  }

  private agir(action: Observable<DevoirDetailDto>): void {
    this.envoi = true;
    executer(action.pipe(finalize(() => (this.envoi = false))), (d) => this.montrer(d));
  }
}
