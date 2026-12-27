import { DatePipe, DecimalPipe, NgTemplateOutlet } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Observable, finalize } from 'rxjs';
import { confirmer, demanderTexte, executer } from '../confirmation';
import { ScolariteService } from '../scolarite.service';
import { DoublonsDto, FusionDto, FusionSaisieDto, RessemblanceDto, STATUTS_FUSION, ordreConseille } from './dossiers.model';
import { DossiersService } from './dossiers.service';

/** Deux dossiers pour une même personne : la scolarité les signale, un responsable les réunit (EF-DOS-09). */
@Component({
  selector: 'app-doublons',
  imports: [DatePipe, DecimalPipe, FormsModule, NgTemplateOutlet, RouterLink, FeatherModule],
  templateUrl: './doublons.component.html',
  styleUrls: ['../universite.scss'],
})
export class DoublonsComponent implements OnInit {
  donnees: DoublonsDto | null = null;
  saisie: FusionSaisieDto = { gardeMatricule: '', doubleMatricule: '', motif: '' };
  envoi = false;
  erreur = '';
  readonly statuts = STATUTS_FUSION;

  constructor(private service: DossiersService, readonly scolarite: ScolariteService) {}

  get aDecider(): FusionDto[] {
    return (this.donnees?.fusions ?? []).filter((f) => f.statut === 'PROPOSEE');
  }

  get decidees(): FusionDto[] {
    return (this.donnees?.fusions ?? []).filter((f) => f.statut !== 'PROPOSEE');
  }

  ngOnInit(): void {
    this.charger();
  }

  /** Remplit le formulaire : la personne peut encore inverser les deux dossiers. */
  preparer(r: RessemblanceDto, zone: HTMLElement): void {
    const [garde, doublon] = ordreConseille(r);
    this.saisie = { gardeMatricule: garde.matricule, doubleMatricule: doublon.matricule, motif: r.raisons.join(', ') };
    zone.scrollIntoView?.({ behavior: 'smooth' });
  }

  inverser(): void {
    const { gardeMatricule, doubleMatricule } = this.saisie;
    this.saisie = { ...this.saisie, gardeMatricule: doubleMatricule, doubleMatricule: gardeMatricule };
  }

  signaler(): void {
    this.lancer(this.service.signaler(this.saisie), () => (this.saisie = { gardeMatricule: '', doubleMatricule: '', motif: '' }));
  }

  reunir(f: FusionDto): void {
    confirmer('Réunir ces deux dossiers ?', 'Réunir', `Tout ce qui est dans ${f.doubleMatricule} passe dans ${f.gardeMatricule}. Vous pourrez encore les séparer.`).subscribe(() => this.lancer(this.service.reunir(f.id)));
  }

  refuser(f: FusionDto): void {
    demanderTexte('Pourquoi refuser ?', 'Refuser', 500, 'Exemple : deux personnes différentes').subscribe((motif) => this.lancer(this.service.refuser(f.id, motif)));
  }

  separer(f: FusionDto): void {
    demanderTexte('Pourquoi séparer ces dossiers ?', 'Séparer', 500).subscribe((motif) => this.lancer(this.service.separer(f.id, motif)));
  }

  private charger(): void {
    this.service.doublons().subscribe({ next: (d) => (this.donnees = d), error: (e: Error) => (this.erreur = e.message) });
  }

  private lancer(action: Observable<FusionDto>, ensuite: () => void = () => undefined): void {
    this.envoi = true;
    executer(action.pipe(finalize(() => (this.envoi = false))), () => {
      ensuite();
      this.charger();
    });
  }
}
