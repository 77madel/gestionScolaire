import { DecimalPipe } from '@angular/common';
import { AfterViewInit, Component, DestroyRef, Input, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ControlContainer, NgForm } from '@angular/forms';
import { catchError, debounceTime, of, switchMap } from 'rxjs';
import { FORMULAIRE } from '../formulaire';
import { ETATS_UE, ReglesEvaluationDto, ResultatDto } from './evaluations.model';
import { EvaluationsService } from './evaluations.service';

/**
 * Champs des règles de calcul, dans le formulaire de la page : celles de l'université ou d'une maquette. L'exemple se
 * recalcule sur le serveur à chaque changement, pour voir l'effet d'une règle avant de l'enregistrer.
 */
@Component({
  selector: 'app-champs-regles',
  imports: [DecimalPipe, FORMULAIRE],
  templateUrl: './champs-regles.component.html',
  styleUrls: ['../universite.scss', './evaluations.scss'],
  viewProviders: [{ provide: ControlContainer, useExisting: NgForm }],
})
export class ChampsReglesComponent implements AfterViewInit {
  @Input({ required: true }) regles!: ReglesEvaluationDto;
  /** Une maquette validée garde ses crédits. */
  @Input() creditsFixes = false;
  exemple: ResultatDto | null = null;
  refus = '';
  readonly etats = ETATS_UE;
  private readonly destruction = inject(DestroyRef);

  constructor(private formulaire: NgForm, private service: EvaluationsService) {}

  ngAfterViewInit(): void {
    this.formulaire.form.valueChanges.pipe(
      debounceTime(300),
      switchMap(() => (this.formulaire.form.invalid ? of(null) : this.service.exemple(this.regles).pipe(catchError((e: Error) => of(e.message))))),
      takeUntilDestroyed(this.destruction)
    ).subscribe((r) => {
      this.refus = typeof r === 'string' ? r : '';
      this.exemple = typeof r === 'string' ? null : r;
    });
  }
}
