import { DecimalPipe } from '@angular/common';
import { Component, EventEmitter, Input, OnChanges, Output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import { AnneeScolaireDto, DroitsEcoleService, FraisService, LigneCompteDto, somme } from '@core';

const PAR_PAGE = 50;

/** Qui doit encore de l'argent, classe par classe, les plus anciens retards d'abord. */
@Component({
  selector: 'app-impayes',
  imports: [FormsModule, DecimalPipe, FeatherModule],
  templateUrl: './impayes.component.html',
  styleUrls: ['../_ui-ecole.scss'],
})
export class ImpayesComponent implements OnChanges {
  @Input({ required: true }) annee!: AnneeScolaireDto;
  @Output() eleve = new EventEmitter<string>();

  readonly retards = [
    { jours: 1, libelle: 'En retard' }, { jours: 30, libelle: 'En retard de 30 jours ou plus' }, { jours: 60, libelle: 'En retard de 60 jours ou plus' }, { jours: 90, libelle: 'En retard de 90 jours ou plus' },
    { jours: 0, libelle: 'Tous ceux qui doivent encore' },
  ];
  readonly peutEncaisser: boolean;
  comptes: LigneCompteDto[] | null = null;
  classeId = '';
  jours = 1;
  montres = PAR_PAGE;
  erreur = '';

  constructor(private service: FraisService, droits: DroitsEcoleService) {
    this.peutEncaisser = droits.peut('PAIEMENTS_ENCAISSER');
  }

  ngOnChanges(): void {
    this.comptes = null;
    this.classeId = '';
    this.service.comptes(this.annee.id).subscribe({ next: (c) => (this.comptes = c), error: (e: Error) => (this.erreur = e.message) });
  }

  get classes(): { id: string; nom: string }[] {
    return [...new Map((this.comptes ?? []).map((c) => [c.classeId, { id: c.classeId, nom: c.classe }])).values()].sort((a, b) => a.nom.localeCompare(b.nom, 'fr', { numeric: true }));
  }

  get lignes(): LigneCompteDto[] {
    return (this.comptes ?? []).filter((c) => c.reste > 0 && c.joursRetard >= this.jours && (!this.classeId || c.classeId === this.classeId)).sort((a, b) => b.joursRetard - a.joursRetard || b.exigible - a.exigible);
  }

  get sansTarif(): string[] {
    return [...new Set((this.comptes ?? []).filter((c) => c.sansTarif).map((c) => c.classe))];
  }

  total(lignes: LigneCompteDto[], champ: 'reste' | 'exigible'): number {
    return somme(lignes.map((l) => l[champ]));
  }

  exporter(): void {
    this.service.exporterImpayes(this.annee.id, this.classeId);
  }
}
