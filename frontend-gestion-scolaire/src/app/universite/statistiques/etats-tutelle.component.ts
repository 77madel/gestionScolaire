import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { finalize, switchMap } from 'rxjs';
import { confirmer, executer } from '../confirmation';
import { ScolariteService } from '../scolarite.service';
import { UniteDto } from '../universite.model';
import { UniversiteService } from '../universite.service';
import { AxeDto, ModeleEtatDto } from './statistiques.model';
import { StatistiquesService } from './statistiques.service';

/** Modèles des états demandés par la tutelle : l'université choisit ce qui va en lignes et en colonnes (EF-PIL-08). */
@Component({
  selector: 'app-etats-tutelle',
  imports: [FormsModule, RouterLink],
  templateUrl: './etats-tutelle.component.html',
  styleUrls: ['../universite.scss'],
})
export class EtatsTutelleComponent implements OnInit {
  etats: ModeleEtatDto[] | null = null;
  axes: AxeDto[] = [];
  unites: UniteDto[] = [];
  saisie: ModeleEtatDto | null = null;
  envoi = false;
  erreur = '';

  constructor(private service: StatistiquesService, private universite: UniversiteService, private router: Router, readonly scolarite: ScolariteService) {}

  ngOnInit(): void {
    const error = (e: Error) => (this.erreur = e.message);
    this.service.etats().subscribe({ next: (e) => (this.etats = e), error });
    this.service.axes().subscribe({ next: (a) => (this.axes = a), error });
    this.universite.unites().subscribe({ next: (u) => (this.unites = u), error });
  }

  libelle(axe: string | null): string {
    return this.axes.find((a) => a.code === axe)?.libelle ?? '';
  }

  unite(id: string | null): string {
    return this.unites.find((u) => u.id === id)?.intitule ?? "Toute l'université";
  }

  /** En colonnes, seuls les critères qui ont peu de valeurs tiennent sur la page. */
  get enColonnes(): AxeDto[] {
    return this.axes.filter((a) => a.enColonnes && a.code !== this.saisie?.lignes && a.code !== this.saisie?.sousLignes);
  }

  autres(...pris: (string | null)[]): AxeDto[] {
    return this.axes.filter((a) => !pris.includes(a.code));
  }

  nouveau(): void {
    this.saisie = { id: null, titre: '', entete: null, lignes: 'FORMATION', sousLignes: null, colonnes: 'SEXE', unite: null };
  }

  modifier(e: ModeleEtatDto): void {
    this.saisie = { ...e };
  }

  enregistrer(): void {
    this.envoi = true;
    executer(this.service.enregistrerEtat(this.saisie!).pipe(finalize(() => (this.envoi = false))), (e) => this.router.navigate(['/universite/statistiques/etats', e.id]));
  }

  supprimer(e: ModeleEtatDto): void {
    executer(confirmer(`Supprimer « ${e.titre} » ?`, 'Supprimer', 'Les inscriptions ne changent pas.').pipe(switchMap(() => this.service.supprimerEtat(e.id!))), () => {
      this.etats = this.etats!.filter((x) => x.id !== e.id);
      if (this.saisie?.id === e.id) this.saisie = null;
    });
  }
}
