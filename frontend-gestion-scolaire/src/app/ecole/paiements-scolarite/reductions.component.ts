import { DecimalPipe } from '@angular/common';
import { Component, EventEmitter, Input, OnChanges, Output } from '@angular/core';
import { forkJoin } from 'rxjs';
import { AnneeScolaireDto, DroitsEcoleService, FRAIS, FraisService, LigneCompteDto, REMISES, RemiseDto, STATUTS_REMISE, estPriseEnCharge, somme } from '@core';

/** Suivi des réductions, et de ce que l'État et les organismes doivent encore à l'école. */
@Component({
  selector: 'app-reductions',
  imports: [DecimalPipe],
  templateUrl: './reductions.component.html',
  styleUrls: ['../_ui-ecole.scss'],
})
export class ReductionsComponent implements OnChanges {
  @Input({ required: true }) annee!: AnneeScolaireDto;
  @Output() eleve = new EventEmitter<string>();

  readonly frais = FRAIS;
  readonly types = REMISES;
  readonly statuts = STATUTS_REMISE;
  readonly peutEncaisser: boolean;
  remises: RemiseDto[] | null = null;
  organismes: { nom: string; eleves: number; accorde: number; verse: number; reste: number }[] = [];
  /** Orientés par l'État, sans prise en charge enregistrée. */
  oublies: LigneCompteDto[] = [];
  erreur = '';

  constructor(private service: FraisService, droits: DroitsEcoleService) {
    this.peutEncaisser = droits.peut('PAIEMENTS_ENCAISSER');
  }

  ngOnChanges(): void {
    this.remises = null;
    forkJoin({ remises: this.service.remisesDeLAnnee(this.annee.id), comptes: this.service.comptes(this.annee.id) }).subscribe({
      next: ({ remises, comptes }) => {
        const aides = remises.filter((r) => r.statut === 'ACCORDEE' && estPriseEnCharge(r.type));
        this.organismes = [...new Set(aides.map((r) => r.organisme as string))].sort((a, b) => a.localeCompare(b, 'fr')).map((nom) => {
          const siennes = aides.filter((r) => r.organisme === nom);
          const accorde = somme(siennes.map((r) => r.montant)), verse = somme(siennes.map((r) => r.paye));
          return { nom, eleves: new Set(siennes.map((r) => r.eleveId)).size, accorde, verse, reste: accorde - verse };
        });
        const parLEtat = new Set(remises.filter((r) => r.type === 'ETAT' && (r.statut === 'ACCORDEE' || r.statut === 'DEMANDEE')).map((r) => r.eleveId));
        this.oublies = comptes.filter((c) => c.orienteEtat && !c.parti && !parLEtat.has(c.eleveId));
        this.remises = remises;
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }
}
